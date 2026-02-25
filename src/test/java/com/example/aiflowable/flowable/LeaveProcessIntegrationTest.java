package com.example.aiflowable.flowable;

import org.flowable.engine.HistoryService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.variable.api.history.HistoricVariableInstance;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class LeaveProcessIntegrationTest {

    private static final String PROCESS_KEY = "leaveApprovalProcess";

    @Autowired
    private RepositoryService repositoryService;

    @Autowired
    private RuntimeService runtimeService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private HistoryService historyService;

    @Test
    void shouldEndAtApprovedPathWhenApprovedIsTrue() {
        ProcessDefinition processDefinition = repositoryService.createProcessDefinitionQuery()
            .processDefinitionKey(PROCESS_KEY)
            .latestVersion()
            .singleResult();
        assertNotNull(processDefinition, "Process definition should be auto-deployed");

        ProcessInstance processInstance = runtimeService.startProcessInstanceByKey(
            PROCESS_KEY,
            Map.of("employee", "bao", "days", 2)
        );
        assertNotNull(processInstance);

        Task task = taskService.createTaskQuery()
            .processInstanceId(processInstance.getId())
            .singleResult();
        assertNotNull(task, "User task should be created");
        assertEquals("Manager Approval", task.getName());
        assertEquals("manager", task.getAssignee());

        taskService.complete(task.getId(), Map.of("approved", true));

        ProcessInstance runningInstance = runtimeService.createProcessInstanceQuery()
            .processInstanceId(processInstance.getId())
            .singleResult();
        assertNull(runningInstance, "Process instance should be finished");

        HistoricProcessInstance historicInstance = historyService.createHistoricProcessInstanceQuery()
            .processInstanceId(processInstance.getId())
            .singleResult();
        assertNotNull(historicInstance);
        assertNotNull(historicInstance.getEndTime(), "Historic end time should be set after completion");

        long approvedPathCount = historyService.createHistoricActivityInstanceQuery()
            .processInstanceId(processInstance.getId())
            .activityId("approvedEndEvent")
            .finished()
            .count();
        long notifyApprovedTaskCount = historyService.createHistoricActivityInstanceQuery()
            .processInstanceId(processInstance.getId())
            .activityId("notifyApprovedTask")
            .finished()
            .count();
        long rejectedPathCount = historyService.createHistoricActivityInstanceQuery()
            .processInstanceId(processInstance.getId())
            .activityId("rejectedEndEvent")
            .finished()
            .count();
        assertTrue(approvedPathCount > 0, "Approved path end event should be reached");
        assertTrue(notifyApprovedTaskCount > 0, "Approved notification service task should be executed");
        assertEquals(0, rejectedPathCount, "Rejected path end event should not be reached");

        HistoricVariableInstance notificationVariable = historyService.createHistoricVariableInstanceQuery()
            .processInstanceId(processInstance.getId())
            .variableName("approvalNotification")
            .singleResult();
        assertNotNull(notificationVariable, "Approval notification variable should exist");
        assertEquals("SENT", notificationVariable.getValue());

        assertTaskAuditVariables(processInstance.getId());
    }

    @Test
    void shouldEndAtRejectedPathWhenApprovedIsFalse() {
        ProcessInstance processInstance = runtimeService.startProcessInstanceByKey(
            PROCESS_KEY,
            Map.of("employee", "bao", "days", 1)
        );
        assertNotNull(processInstance);

        Task task = taskService.createTaskQuery()
            .processInstanceId(processInstance.getId())
            .singleResult();
        assertNotNull(task, "User task should be created");

        taskService.complete(task.getId(), Map.of("approved", false));

        ProcessInstance runningInstance = runtimeService.createProcessInstanceQuery()
            .processInstanceId(processInstance.getId())
            .singleResult();
        assertNull(runningInstance, "Process instance should be finished");

        HistoricProcessInstance historicInstance = historyService.createHistoricProcessInstanceQuery()
            .processInstanceId(processInstance.getId())
            .singleResult();
        assertNotNull(historicInstance);
        assertNotNull(historicInstance.getEndTime(), "Historic end time should be set after completion");

        long approvedPathCount = historyService.createHistoricActivityInstanceQuery()
            .processInstanceId(processInstance.getId())
            .activityId("approvedEndEvent")
            .finished()
            .count();
        long notifyApprovedTaskCount = historyService.createHistoricActivityInstanceQuery()
            .processInstanceId(processInstance.getId())
            .activityId("notifyApprovedTask")
            .finished()
            .count();
        long rejectedPathCount = historyService.createHistoricActivityInstanceQuery()
            .processInstanceId(processInstance.getId())
            .activityId("rejectedEndEvent")
            .finished()
            .count();
        assertEquals(0, approvedPathCount, "Approved path end event should not be reached");
        assertEquals(0, notifyApprovedTaskCount, "Approved notification service task should not be executed");
        assertTrue(rejectedPathCount > 0, "Rejected path end event should be reached");

        HistoricVariableInstance notificationVariable = historyService.createHistoricVariableInstanceQuery()
            .processInstanceId(processInstance.getId())
            .variableName("approvalNotification")
            .singleResult();
        assertNull(notificationVariable, "Approval notification variable should not exist on rejected path");

        assertTaskAuditVariables(processInstance.getId());
    }

    private void assertTaskAuditVariables(String processInstanceId) {
        HistoricVariableInstance createdFlag = historyService.createHistoricVariableInstanceQuery()
            .processInstanceId(processInstanceId)
            .variableName("managerApprovalTaskCreated")
            .singleResult();
        HistoricVariableInstance createdAt = historyService.createHistoricVariableInstanceQuery()
            .processInstanceId(processInstanceId)
            .variableName("managerApprovalTaskCreatedAt")
            .singleResult();
        HistoricVariableInstance completedFlag = historyService.createHistoricVariableInstanceQuery()
            .processInstanceId(processInstanceId)
            .variableName("managerApprovalTaskCompleted")
            .singleResult();
        HistoricVariableInstance completedAt = historyService.createHistoricVariableInstanceQuery()
            .processInstanceId(processInstanceId)
            .variableName("managerApprovalTaskCompletedAt")
            .singleResult();

        assertNotNull(createdFlag, "Task create audit flag should exist");
        assertEquals(Boolean.TRUE, createdFlag.getValue(), "Task create audit flag should be true");
        assertNotNull(createdAt, "Task create audit timestamp should exist");
        assertNotNull(createdAt.getValue(), "Task create audit timestamp value should exist");

        assertNotNull(completedFlag, "Task complete audit flag should exist");
        assertEquals(Boolean.TRUE, completedFlag.getValue(), "Task complete audit flag should be true");
        assertNotNull(completedAt, "Task complete audit timestamp should exist");
        assertNotNull(completedAt.getValue(), "Task complete audit timestamp value should exist");
    }
}
