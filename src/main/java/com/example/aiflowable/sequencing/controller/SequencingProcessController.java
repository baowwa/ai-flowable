package com.example.aiflowable.sequencing.controller;

import com.example.aiflowable.sequencing.service.SequencingCaseService;
import com.example.aiflowable.sequencing.service.SequencingConfigService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sequencing")
public class SequencingProcessController {

    private final SequencingConfigService configService;
    private final SequencingCaseService caseService;

    public SequencingProcessController(
        SequencingConfigService configService,
        SequencingCaseService caseService
    ) {
        this.configService = configService;
        this.caseService = caseService;
    }

    @GetMapping("/config/processes")
    public List<ProcessConfigResponse> processes() {
        Map<String, List<SequencingConfigService.SampleTypeTemplate>> sampleTypesByProcess =
            configService.listActiveSampleTypesByProcess();

        return configService.listActiveProcesses()
            .stream()
            .map(process -> new ProcessConfigResponse(
                process.processCode(),
                process.processName(),
                sampleTypesByProcess.getOrDefault(process.processCode(), List.of()).stream()
                    .map(sampleType -> new SampleTypeConfigResponse(
                        sampleType.sampleTypeCode(),
                        sampleType.sampleTypeName()
                    ))
                    .toList()
            ))
            .toList();
    }

    @GetMapping("/config/processes/{processCode}/sample-types/{sampleTypeCode}/nodes")
    public List<NodeDefinitionResponse> nodes(
        @PathVariable String processCode,
        @PathVariable String sampleTypeCode
    ) {
        List<SequencingConfigService.NodeTemplate> nodeTemplates =
            configService.listEnabledNodes(processCode, sampleTypeCode);
        List<NodeDefinitionResponse> responses = new ArrayList<>();
        for (SequencingConfigService.NodeTemplate nodeTemplate : nodeTemplates) {
            List<FieldDefinitionResponse> fields = configService
                .listNodeFieldTemplates(processCode, sampleTypeCode, nodeTemplate.nodeCode())
                .stream()
                .map(field -> new FieldDefinitionResponse(
                    field.fieldCode(),
                    field.fieldLabel(),
                    field.fieldType(),
                    Boolean.TRUE.equals(field.required()),
                    Boolean.TRUE.equals(field.readonly()),
                    field.calcFormulaCode(),
                    field.unit()
                ))
                .toList();
            responses.add(new NodeDefinitionResponse(
                nodeTemplate.nodeCode(),
                nodeTemplate.nodeName(),
                nodeTemplate.nodeOrder(),
                fields
            ));
        }
        return responses;
    }

    @PostMapping("/cases")
    public CreateCaseResponse createCase(@RequestBody CreateCaseRequest request) {
        SequencingCaseService.CreateCaseResult result = caseService.createCase(
            new SequencingCaseService.CreateCaseCommand(
                request.processCode(),
                request.sampleTypeCode(),
                request.operatorId(),
                request.bizRef()
            )
        );
        return new CreateCaseResponse(
            result.caseId(),
            result.caseNo(),
            result.processInstanceId(),
            result.currentNodeCode()
        );
    }

    @GetMapping("/cases/{caseId}")
    public CaseDetailResponse caseDetail(@PathVariable Long caseId) {
        SequencingCaseService.CaseDetail detail = caseService.getCase(caseId);
        return new CaseDetailResponse(
            detail.caseId(),
            detail.caseNo(),
            detail.processCode(),
            detail.sampleTypeCode(),
            detail.processInstanceId(),
            detail.status(),
            detail.outcome(),
            detail.currentNodeCode(),
            detail.createdBy(),
            detail.bizRef(),
            detail.createdAt(),
            detail.updatedAt(),
            detail.completedAt()
        );
    }

    @GetMapping("/cases/{caseId}/timeline")
    public List<CaseTimelineResponse> timeline(@PathVariable Long caseId) {
        return caseService.getTimeline(caseId)
            .stream()
            .map(node -> new CaseTimelineResponse(
                node.nodeInstanceId(),
                node.caseId(),
                node.nodeCode(),
                node.nodeName(),
                node.nodeOrder(),
                node.status(),
                node.taskId(),
                node.operatorId(),
                node.startedAt(),
                node.completedAt()
            ))
            .toList();
    }

    @GetMapping("/cases/{caseId}/tasks/current")
    public CurrentTaskResponse currentTask(@PathVariable Long caseId) {
        SequencingCaseService.CurrentTaskDetail detail = caseService.getCurrentTask(caseId);
        List<FieldDefinitionResponse> fields = detail.fields().stream()
            .map(field -> new FieldDefinitionResponse(
                field.fieldCode(),
                field.fieldLabel(),
                field.fieldType(),
                field.required(),
                field.readonly(),
                field.calcFormulaCode(),
                field.unit()
            ))
            .toList();
        return new CurrentTaskResponse(
            detail.caseId(),
            detail.taskId(),
            detail.nodeCode(),
            detail.nodeName(),
            fields
        );
    }

    @PostMapping("/cases/{caseId}/nodes/{nodeCode}/submit")
    @ResponseStatus(HttpStatus.OK)
    public SubmitNodeResponse submitNode(
        @PathVariable Long caseId,
        @PathVariable String nodeCode,
        @RequestBody SubmitNodeRequest request
    ) {
        SequencingCaseService.SubmitNodeResult result = caseService.submitNodeForm(
            caseId,
            nodeCode,
            new SequencingCaseService.SubmitNodeCommand(
                request.operatorId(),
                request.fields() == null ? Collections.emptyMap() : request.fields()
            )
        );
        return new SubmitNodeResponse(
            result.caseId(),
            result.caseStatus(),
            result.nextNodeCode(),
            result.completed()
        );
    }

    @GetMapping("/cases/{caseId}/nodes/{nodeCode}/form")
    public NodeFormResponse nodeForm(
        @PathVariable Long caseId,
        @PathVariable String nodeCode
    ) {
        SequencingCaseService.NodeFormDataResult result = caseService.getNodeForm(caseId, nodeCode);
        return new NodeFormResponse(
            result.caseId(),
            result.nodeCode(),
            result.operatorId(),
            result.formData(),
            result.computedData(),
            result.submittedAt()
        );
    }

    public record ProcessConfigResponse(
        String processCode,
        String processName,
        List<SampleTypeConfigResponse> sampleTypes
    ) {
    }

    public record SampleTypeConfigResponse(
        String sampleTypeCode,
        String sampleTypeName
    ) {
    }

    public record NodeDefinitionResponse(
        String nodeCode,
        String nodeName,
        Integer nodeOrder,
        List<FieldDefinitionResponse> fields
    ) {
    }

    public record FieldDefinitionResponse(
        String fieldCode,
        String fieldLabel,
        String fieldType,
        Boolean required,
        Boolean readonly,
        String calcFormulaCode,
        String unit
    ) {
    }

    public record CreateCaseRequest(
        String processCode,
        String sampleTypeCode,
        String operatorId,
        String bizRef
    ) {
    }

    public record CreateCaseResponse(
        Long caseId,
        String caseNo,
        String processInstanceId,
        String currentNodeCode
    ) {
    }

    public record CaseDetailResponse(
        Long caseId,
        String caseNo,
        String processCode,
        String sampleTypeCode,
        String processInstanceId,
        String status,
        String outcome,
        String currentNodeCode,
        String createdBy,
        String bizRef,
        String createdAt,
        String updatedAt,
        String completedAt
    ) {
    }

    public record CaseTimelineResponse(
        Long nodeInstanceId,
        Long caseId,
        String nodeCode,
        String nodeName,
        Integer nodeOrder,
        String status,
        String taskId,
        String operatorId,
        String startedAt,
        String completedAt
    ) {
    }

    public record CurrentTaskResponse(
        Long caseId,
        String taskId,
        String nodeCode,
        String nodeName,
        List<FieldDefinitionResponse> fields
    ) {
    }

    public record SubmitNodeRequest(
        String operatorId,
        Map<String, Object> fields
    ) {
    }

    public record SubmitNodeResponse(
        Long caseId,
        String caseStatus,
        String nextNodeCode,
        Boolean completed
    ) {
    }

    public record NodeFormResponse(
        Long caseId,
        String nodeCode,
        String operatorId,
        Map<String, Object> formData,
        Map<String, Object> computedData,
        String submittedAt
    ) {
    }
}
