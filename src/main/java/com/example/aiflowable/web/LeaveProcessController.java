package com.example.aiflowable.web;

import org.flowable.engine.HistoryService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.flowable.variable.api.history.HistoricVariableInstance;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@RestController
@RequestMapping("/api/process/leave")
public class LeaveProcessController {

    // 固定 BPMN 流程 key，用于查询定义与启动实例
    private static final String PROCESS_KEY = "leaveApprovalProcess";

    private final RepositoryService repositoryService;
    private final RuntimeService runtimeService;
    private final TaskService taskService;
    private final HistoryService historyService;

    public LeaveProcessController(
        RepositoryService repositoryService,
        RuntimeService runtimeService,
        TaskService taskService,
        HistoryService historyService
    ) {
        this.repositoryService = repositoryService;
        this.runtimeService = runtimeService;
        this.taskService = taskService;
        this.historyService = historyService;
    }

    @GetMapping("/definitions")
    public List<ProcessDefinitionResponse> definitions() {
        // 返回该流程最新版本的定义信息
        return repositoryService.createProcessDefinitionQuery()
            .processDefinitionKey(PROCESS_KEY)
            .latestVersion()
            .list()
            .stream()
            .map(definition -> new ProcessDefinitionResponse(
                definition.getId(),
                definition.getKey(),
                definition.getName(),
                definition.getVersion(),
                definition.getDeploymentId()
            ))
            .toList();
    }

    @PostMapping("/start")
    public StartProcessResponse start(@RequestBody(required = false) StartProcessRequest request) {
        // 组装流程变量（允许请求体为空）
        Map<String, Object> variables = new HashMap<>();
        if (request != null) {
            if (StringUtils.hasText(request.employee())) {
                variables.put("employee", request.employee().trim());
            }
            if (request.days() != null) {
                variables.put("days", request.days());
            }
        }

        // 启动流程实例并返回实例 ID
        ProcessInstance processInstance = runtimeService.startProcessInstanceByKey(PROCESS_KEY, variables);
        return new StartProcessResponse(processInstance.getId(), processInstance.getProcessDefinitionId());
    }

    @GetMapping("/tasks")
    public List<TaskResponse> tasks(@RequestParam(required = false) String assignee) {
        // 查询待办任务，支持按处理人过滤
        var query = taskService.createTaskQuery()
            .processDefinitionKey(PROCESS_KEY)
            .orderByTaskCreateTime()
            .desc();
        if (StringUtils.hasText(assignee)) {
            query.taskAssignee(assignee);
        }

        return query.list()
            .stream()
            .map(task -> new TaskResponse(
                task.getId(),
                task.getName(),
                task.getAssignee(),
                task.getProcessInstanceId(),
                task.getCreateTime() == null ? null : task.getCreateTime().toInstant().toString()
            ))
            .toList();
    }

    @PostMapping("/tasks/{taskId}/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void completeTask(
        @PathVariable String taskId,
        @RequestBody(required = false) CompleteTaskRequest request
    ) {
        // 只允许完成该流程定义下的任务
        Task task = taskService.createTaskQuery()
            .taskId(taskId)
            .processDefinitionKey(PROCESS_KEY)
            .singleResult();

        if (task == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found: " + taskId);
        }

        // 透传提交的变量（可为空）
        Map<String, Object> variables = request == null || request.variables() == null
            ? Collections.emptyMap()
            : request.variables();

        taskService.complete(taskId, variables);
    }

    @GetMapping("/instances/{processInstanceId}")
    public ProcessInstanceStatusResponse instance(@PathVariable String processInstanceId) {
        // 运行态用 RuntimeService，结束态用 HistoryService
        ProcessInstance runningInstance = runtimeService.createProcessInstanceQuery()
            .processInstanceId(processInstanceId)
            .singleResult();
        HistoricProcessInstance historicInstance = historyService.createHistoricProcessInstanceQuery()
            .processInstanceId(processInstanceId)
            .singleResult();

        if (runningInstance == null && historicInstance == null) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Process instance not found: " + processInstanceId
            );
        }

        boolean isRunning = runningInstance != null;
        // 统一封装实例状态与时间信息
        String status = isRunning ? "RUNNING" : "COMPLETED";
        String processDefinitionId = isRunning
            ? runningInstance.getProcessDefinitionId()
            : historicInstance.getProcessDefinitionId();
        String startTime = null;
        if (isRunning && runningInstance.getStartTime() != null) {
            startTime = runningInstance.getStartTime().toInstant().toString();
        } else if (historicInstance != null && historicInstance.getStartTime() != null) {
            startTime = historicInstance.getStartTime().toInstant().toString();
        }
        String endTime = historicInstance == null || historicInstance.getEndTime() == null
            ? null
            : historicInstance.getEndTime().toInstant().toString();

        return new ProcessInstanceStatusResponse(
            processInstanceId,
            processDefinitionId,
            status,
            determineOutcome(processInstanceId, status),
            startTime,
            endTime
        );
    }

    @GetMapping("/instances/{processInstanceId}/variables")
    public ProcessInstanceVariablesResponse variables(@PathVariable String processInstanceId) {
        // 变量统一从历史表读取，覆盖运行态与已结束实例
        HistoricProcessInstance historicInstance = historyService.createHistoricProcessInstanceQuery()
            .processInstanceId(processInstanceId)
            .singleResult();
        ProcessInstance runningInstance = runtimeService.createProcessInstanceQuery()
            .processInstanceId(processInstanceId)
            .singleResult();

        if (historicInstance == null && runningInstance == null) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Process instance not found: " + processInstanceId
            );
        }

        Map<String, Object> variables = new LinkedHashMap<>();
        // 按变量名排序，保证输出顺序稳定
        List<HistoricVariableInstance> historicVariables = historyService.createHistoricVariableInstanceQuery()
            .processInstanceId(processInstanceId)
            .orderByVariableName()
            .asc()
            .list();
        for (HistoricVariableInstance variable : historicVariables) {
            variables.put(variable.getVariableName(), variable.getValue());
        }

        return new ProcessInstanceVariablesResponse(processInstanceId, variables);
    }

    private String determineOutcome(String processInstanceId, String status) {
        if ("RUNNING".equals(status)) {
            return "PENDING";
        }

        // 通过历史结束节点判断审批结果
        long approvedCount = historyService.createHistoricActivityInstanceQuery()
            .processInstanceId(processInstanceId)
            .activityId("approvedEndEvent")
            .finished()
            .count();
        if (approvedCount > 0) {
            return "APPROVED";
        }

        long rejectedCount = historyService.createHistoricActivityInstanceQuery()
            .processInstanceId(processInstanceId)
            .activityId("rejectedEndEvent")
            .finished()
            .count();
        if (rejectedCount > 0) {
            return "REJECTED";
        }

        return "UNKNOWN";
    }

    public record StartProcessRequest(String employee, Integer days) {
    }

    public record StartProcessResponse(String processInstanceId, String processDefinitionId) {
    }

    public record CompleteTaskRequest(Map<String, Object> variables) {
    }

    public record TaskResponse(
        String id,
        String name,
        String assignee,
        String processInstanceId,
        String createTime
    ) {
    }

    public record ProcessDefinitionResponse(
        String id,
        String key,
        String name,
        Integer version,
        String deploymentId
    ) {
    }

    public record ProcessInstanceStatusResponse(
        String processInstanceId,
        String processDefinitionId,
        String status,
        String outcome,
        String startTime,
        String endTime
    ) {
    }

    public record ProcessInstanceVariablesResponse(
        String processInstanceId,
        Map<String, Object> variables
    ) {
    }
}
