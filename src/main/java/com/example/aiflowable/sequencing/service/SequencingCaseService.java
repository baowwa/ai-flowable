package com.example.aiflowable.sequencing.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.flowable.task.service.delegate.DelegateTask;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class SequencingCaseService {

    public static final String SEQUENCING_PROCESS_KEY = "sequencingPocProcess";

    private static final String CASE_STATUS_CREATED = "CREATED";
    private static final String CASE_STATUS_RUNNING = "RUNNING";
    private static final String CASE_STATUS_COMPLETED = "COMPLETED";
    private static final String OUTCOME_PENDING = "PENDING";
    private static final String OUTCOME_COMPLETED = "COMPLETED";
    private static final String NODE_STATUS_PENDING = "PENDING";
    private static final String NODE_STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String NODE_STATUS_COMPLETED = "COMPLETED";

    private final JdbcTemplate jdbcTemplate;
    private final RuntimeService runtimeService;
    private final TaskService taskService;
    private final SequencingConfigService configService;
    private final NodeFormValidationService validationService;
    private final FormulaEngineService formulaEngineService;
    private final ObjectMapper objectMapper;

    public SequencingCaseService(
        JdbcTemplate jdbcTemplate,
        RuntimeService runtimeService,
        TaskService taskService,
        SequencingConfigService configService,
        NodeFormValidationService validationService,
        FormulaEngineService formulaEngineService,
        ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.runtimeService = runtimeService;
        this.taskService = taskService;
        this.configService = configService;
        this.validationService = validationService;
        this.formulaEngineService = formulaEngineService;
        this.objectMapper = objectMapper;
    }

    public CreateCaseResult createCase(CreateCaseCommand command) {
        validateCreateCaseRequest(command);
        assertConfigurationAvailable(command.processCode(), command.sampleTypeCode());

        String caseNo = generateCaseNo();
        long caseId = insertCase(command, caseNo);

        Map<String, Object> variables = new HashMap<>();
        variables.put("caseId", caseId);
        variables.put("processCode", command.processCode());
        variables.put("sampleTypeCode", command.sampleTypeCode());
        variables.put("operatorId", command.operatorId());

        ProcessInstance processInstance = runtimeService.startProcessInstanceByKey(SEQUENCING_PROCESS_KEY, variables);
        String currentNodeCode = asText(runtimeService.getVariable(processInstance.getId(), "currentNodeCode"));

        jdbcTemplate.update(
            """
            UPDATE seq_case_instance
            SET flowable_process_instance_id = ?,
                status = ?,
                outcome = ?,
                current_node_code = ?,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """,
            processInstance.getId(),
            CASE_STATUS_RUNNING,
            OUTCOME_PENDING,
            currentNodeCode,
            caseId
        );

        return new CreateCaseResult(caseId, caseNo, processInstance.getId(), currentNodeCode);
    }

    public CaseDetail getCase(long caseId) {
        CaseEntity entity = getCaseEntity(caseId);
        return new CaseDetail(
            entity.id(),
            entity.caseNo(),
            entity.processCode(),
            entity.sampleTypeCode(),
            entity.flowableProcessInstanceId(),
            entity.status(),
            entity.outcome(),
            entity.currentNodeCode(),
            entity.createdBy(),
            entity.bizRef(),
            toIso(entity.createdAt()),
            toIso(entity.updatedAt()),
            toIso(entity.completedAt())
        );
    }

    public List<CaseTimelineNode> getTimeline(long caseId) {
        getCaseEntity(caseId);
        return jdbcTemplate.query(
            """
            SELECT id, case_id, node_code, node_name, node_order, status, task_id, operator_id, started_at, completed_at
            FROM seq_node_instance
            WHERE case_id = ?
            ORDER BY node_order
            """,
            (rs, rowNum) -> new CaseTimelineNode(
                rs.getLong("id"),
                rs.getLong("case_id"),
                rs.getString("node_code"),
                rs.getString("node_name"),
                rs.getInt("node_order"),
                rs.getString("status"),
                rs.getString("task_id"),
                rs.getString("operator_id"),
                toIso(rs.getTimestamp("started_at")),
                toIso(rs.getTimestamp("completed_at"))
            ),
            caseId
        );
    }

    public CurrentTaskDetail getCurrentTask(long caseId) {
        CaseEntity entity = getCaseEntity(caseId);
        if (CASE_STATUS_COMPLETED.equals(entity.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Case is already completed");
        }

        Task task = taskService.createTaskQuery()
            .processInstanceId(entity.flowableProcessInstanceId())
            .taskDefinitionKey("nodeFormTask")
            .singleResult();
        if (task == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No active task found for case");
        }

        String nodeCode = entity.currentNodeCode();
        String nodeName = configService.findNodeName(entity.processCode(), entity.sampleTypeCode(), nodeCode);
        List<SequencingConfigService.NodeFieldTemplate> fieldTemplates = configService.listNodeFieldTemplates(
            entity.processCode(),
            entity.sampleTypeCode(),
            nodeCode
        );

        List<FieldDefinition> fields = fieldTemplates.stream()
            .map(template -> new FieldDefinition(
                template.fieldCode(),
                template.fieldLabel(),
                template.fieldType(),
                Boolean.TRUE.equals(template.required()),
                Boolean.TRUE.equals(template.readonly()),
                template.calcFormulaCode(),
                template.unit()
            ))
            .toList();

        return new CurrentTaskDetail(
            entity.id(),
            task.getId(),
            nodeCode,
            nodeName == null ? task.getName() : nodeName,
            fields
        );
    }

    public SubmitNodeResult submitNodeForm(long caseId, String nodeCode, SubmitNodeCommand command) {
        if (!StringUtils.hasText(command.operatorId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "operatorId is required");
        }

        CaseEntity caseEntity = getCaseEntity(caseId);
        if (CASE_STATUS_COMPLETED.equals(caseEntity.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Case is already completed");
        }
        if (!Objects.equals(caseEntity.currentNodeCode(), nodeCode)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Node is not current active node for this case");
        }

        NodeInstanceEntity nodeInstance = getNodeInstance(caseId, nodeCode);
        if (NODE_STATUS_COMPLETED.equals(nodeInstance.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Node has already been submitted");
        }

        int existingFormCount = countNodeFormData(caseId, nodeCode);
        if (existingFormCount > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Node has already been submitted");
        }

        Task task = taskService.createTaskQuery()
            .processInstanceId(caseEntity.flowableProcessInstanceId())
            .taskDefinitionKey("nodeFormTask")
            .singleResult();
        if (task == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No active task found for node submission");
        }

        List<SequencingConfigService.NodeFieldTemplate> templates = configService.listNodeFieldTemplates(
            caseEntity.processCode(),
            caseEntity.sampleTypeCode(),
            nodeCode
        );
        Map<String, Object> normalizedFields = validationService.validateAndNormalize(templates, command.fields());
        Map<String, Object> computedFields = formulaEngineService.compute(templates, normalizedFields);

        insertNodeFormData(caseId, nodeInstance.id(), nodeCode, command.operatorId(), normalizedFields, computedFields);
        jdbcTemplate.update(
            """
            UPDATE seq_node_instance
            SET operator_id = ?,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """,
            command.operatorId(),
            nodeInstance.id()
        );

        Map<String, Object> completionVariables = new HashMap<>();
        completionVariables.put("operatorId", command.operatorId());
        completionVariables.put("submittedNodeCode", nodeCode);
        completionVariables.put("submittedFields", normalizedFields);
        completionVariables.put("computedFields", computedFields);
        completionVariables.put("outcome", OUTCOME_PENDING);
        taskService.complete(task.getId(), completionVariables);

        CaseEntity updated = getCaseEntity(caseId);
        boolean completed = CASE_STATUS_COMPLETED.equals(updated.status());
        return new SubmitNodeResult(
            updated.id(),
            updated.status(),
            updated.currentNodeCode(),
            completed
        );
    }

    public NodeFormDataResult getNodeForm(long caseId, String nodeCode) {
        getCaseEntity(caseId);
        List<NodeFormDataEntity> rows = jdbcTemplate.query(
            """
            SELECT id, case_id, node_instance_id, node_code, operator_id, form_data_json, computed_data_json, submitted_at
            FROM seq_node_form_data
            WHERE case_id = ?
              AND node_code = ?
            ORDER BY submitted_at DESC, id DESC
            LIMIT 1
            """,
            (rs, rowNum) -> new NodeFormDataEntity(
                rs.getLong("id"),
                rs.getLong("case_id"),
                rs.getLong("node_instance_id"),
                rs.getString("node_code"),
                rs.getString("operator_id"),
                rs.getString("form_data_json"),
                rs.getString("computed_data_json"),
                rs.getTimestamp("submitted_at")
            ),
            caseId,
            nodeCode
        );

        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Form data not found for node: " + nodeCode);
        }
        NodeFormDataEntity row = rows.get(0);
        return new NodeFormDataResult(
            row.caseId(),
            row.nodeCode(),
            row.operatorId(),
            parseJsonMap(row.formDataJson()),
            parseJsonMap(row.computedDataJson()),
            toIso(row.submittedAt())
        );
    }

    public void initializeCase(DelegateExecution execution) {
        long caseId = toLong(execution.getVariable("caseId"), "caseId");
        String processCode = requiredText(execution.getVariable("processCode"), "processCode");
        String sampleTypeCode = requiredText(execution.getVariable("sampleTypeCode"), "sampleTypeCode");

        List<SequencingConfigService.NodeTemplate> nodes = configService.listEnabledNodes(processCode, sampleTypeCode);
        if (nodes.isEmpty()) {
            throw new IllegalStateException(
                "No enabled nodes for processCode=" + processCode + ", sampleTypeCode=" + sampleTypeCode
            );
        }

        Integer existingCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(1) FROM seq_node_instance WHERE case_id = ?",
            Integer.class,
            caseId
        );
        if (existingCount == null || existingCount == 0) {
            for (SequencingConfigService.NodeTemplate node : nodes) {
                jdbcTemplate.update(
                    """
                    INSERT INTO seq_node_instance (
                        case_id,
                        node_code,
                        node_name,
                        node_order,
                        status
                    )
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    caseId,
                    node.nodeCode(),
                    node.nodeName(),
                    node.nodeOrder(),
                    NODE_STATUS_PENDING
                );
            }
        }

        SequencingConfigService.NodeTemplate firstNode = nodes.get(0);
        execution.setVariable("currentNodeCode", firstNode.nodeCode());
        execution.setVariable("currentNodeName", firstNode.nodeName());
        execution.setVariable("hasNextNode", true);
        execution.setVariable("outcome", OUTCOME_PENDING);

        jdbcTemplate.update(
            """
            UPDATE seq_case_instance
            SET status = ?,
                outcome = ?,
                current_node_code = ?,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """,
            CASE_STATUS_RUNNING,
            OUTCOME_PENDING,
            firstNode.nodeCode(),
            caseId
        );
    }

    public void advanceCase(DelegateExecution execution) {
        long caseId = toLong(execution.getVariable("caseId"), "caseId");
        String currentNodeCode = asText(execution.getVariable("currentNodeCode"));
        if (!StringUtils.hasText(currentNodeCode)) {
            currentNodeCode = getCaseEntity(caseId).currentNodeCode();
        }

        if (StringUtils.hasText(currentNodeCode)) {
            jdbcTemplate.update(
                """
                UPDATE seq_node_instance
                SET status = ?,
                    completed_at = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP
                WHERE case_id = ?
                  AND node_code = ?
                  AND status <> ?
                """,
                NODE_STATUS_COMPLETED,
                caseId,
                currentNodeCode,
                NODE_STATUS_COMPLETED
            );
        }

        NodeInstanceEntity nextNode = findNextPendingNode(caseId);
        if (nextNode != null) {
            execution.setVariable("hasNextNode", true);
            execution.setVariable("currentNodeCode", nextNode.nodeCode());
            execution.setVariable("currentNodeName", nextNode.nodeName());
            execution.setVariable("outcome", OUTCOME_PENDING);
            jdbcTemplate.update(
                """
                UPDATE seq_case_instance
                SET status = ?,
                    outcome = ?,
                    current_node_code = ?,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                CASE_STATUS_RUNNING,
                OUTCOME_PENDING,
                nextNode.nodeCode(),
                caseId
            );
            return;
        }

        execution.setVariable("hasNextNode", false);
        execution.setVariable("currentNodeCode", null);
        execution.setVariable("currentNodeName", null);
        execution.setVariable("outcome", OUTCOME_COMPLETED);
        jdbcTemplate.update(
            """
            UPDATE seq_case_instance
            SET status = ?,
                outcome = ?,
                current_node_code = NULL,
                completed_at = CURRENT_TIMESTAMP,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """,
            CASE_STATUS_COMPLETED,
            OUTCOME_COMPLETED,
            caseId
        );
    }

    public void onNodeTaskCreated(DelegateTask task) {
        long caseId = toLong(task.getVariable("caseId"), "caseId");
        String nodeCode = requiredText(task.getVariable("currentNodeCode"), "currentNodeCode");
        String nodeName = asText(task.getVariable("currentNodeName"));

        if (StringUtils.hasText(nodeName)) {
            task.setName(nodeName);
        }

        jdbcTemplate.update(
            """
            UPDATE seq_node_instance
            SET task_id = ?,
                status = ?,
                started_at = COALESCE(started_at, CURRENT_TIMESTAMP),
                updated_at = CURRENT_TIMESTAMP
            WHERE case_id = ?
              AND node_code = ?
              AND status <> ?
            """,
            task.getId(),
            NODE_STATUS_IN_PROGRESS,
            caseId,
            nodeCode,
            NODE_STATUS_COMPLETED
        );

        jdbcTemplate.update(
            """
            UPDATE seq_case_instance
            SET current_node_code = ?,
                status = ?,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """,
            nodeCode,
            CASE_STATUS_RUNNING,
            caseId
        );
    }

    private void validateCreateCaseRequest(CreateCaseCommand command) {
        if (!StringUtils.hasText(command.processCode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "processCode is required");
        }
        if (!StringUtils.hasText(command.sampleTypeCode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "sampleTypeCode is required");
        }
        if (!StringUtils.hasText(command.operatorId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "operatorId is required");
        }
    }

    private void assertConfigurationAvailable(String processCode, String sampleTypeCode) {
        if (!configService.isProcessActive(processCode)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Process is not active: " + processCode);
        }
        if (!configService.isSampleTypeActive(processCode, sampleTypeCode)) {
            throw new ResponseStatusException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Sample type is not active for process: " + sampleTypeCode
            );
        }
        List<SequencingConfigService.NodeTemplate> nodes = configService.listEnabledNodes(processCode, sampleTypeCode);
        if (nodes.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "No enabled node configuration found for selected process and sample type"
            );
        }
    }

    private long insertCase(CreateCaseCommand command, String caseNo) {
        String sql = """
            INSERT INTO seq_case_instance (
                case_no,
                process_code,
                sample_type_code,
                status,
                outcome,
                current_node_code,
                created_by,
                biz_ref
            )
            VALUES (?, ?, ?, ?, ?, NULL, ?, ?)
            """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, caseNo);
            statement.setString(2, command.processCode().trim());
            statement.setString(3, command.sampleTypeCode().trim());
            statement.setString(4, CASE_STATUS_CREATED);
            statement.setString(5, OUTCOME_PENDING);
            statement.setString(6, command.operatorId().trim());
            statement.setString(7, emptyToNull(command.bizRef()));
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to create sequencing case");
        }
        return key.longValue();
    }

    private CaseEntity getCaseEntity(long caseId) {
        try {
            return jdbcTemplate.queryForObject(
                """
                SELECT
                    id,
                    case_no,
                    process_code,
                    sample_type_code,
                    flowable_process_instance_id,
                    status,
                    outcome,
                    current_node_code,
                    created_by,
                    biz_ref,
                    created_at,
                    updated_at,
                    completed_at
                FROM seq_case_instance
                WHERE id = ?
                """,
                (rs, rowNum) -> new CaseEntity(
                    rs.getLong("id"),
                    rs.getString("case_no"),
                    rs.getString("process_code"),
                    rs.getString("sample_type_code"),
                    rs.getString("flowable_process_instance_id"),
                    rs.getString("status"),
                    rs.getString("outcome"),
                    rs.getString("current_node_code"),
                    rs.getString("created_by"),
                    rs.getString("biz_ref"),
                    rs.getTimestamp("created_at"),
                    rs.getTimestamp("updated_at"),
                    rs.getTimestamp("completed_at")
                ),
                caseId
            );
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Case not found: " + caseId);
        }
    }

    private NodeInstanceEntity getNodeInstance(long caseId, String nodeCode) {
        List<NodeInstanceEntity> list = jdbcTemplate.query(
            """
            SELECT id, case_id, node_code, node_name, node_order, status, task_id, operator_id, started_at, completed_at
            FROM seq_node_instance
            WHERE case_id = ?
              AND node_code = ?
            """,
            (rs, rowNum) -> new NodeInstanceEntity(
                rs.getLong("id"),
                rs.getLong("case_id"),
                rs.getString("node_code"),
                rs.getString("node_name"),
                rs.getInt("node_order"),
                rs.getString("status"),
                rs.getString("task_id"),
                rs.getString("operator_id"),
                rs.getTimestamp("started_at"),
                rs.getTimestamp("completed_at")
            ),
            caseId,
            nodeCode
        );
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Node not found for case: " + nodeCode);
        }
        return list.get(0);
    }

    private NodeInstanceEntity findNextPendingNode(long caseId) {
        List<NodeInstanceEntity> list = jdbcTemplate.query(
            """
            SELECT id, case_id, node_code, node_name, node_order, status, task_id, operator_id, started_at, completed_at
            FROM seq_node_instance
            WHERE case_id = ?
              AND status = ?
            ORDER BY node_order
            LIMIT 1
            """,
            (rs, rowNum) -> new NodeInstanceEntity(
                rs.getLong("id"),
                rs.getLong("case_id"),
                rs.getString("node_code"),
                rs.getString("node_name"),
                rs.getInt("node_order"),
                rs.getString("status"),
                rs.getString("task_id"),
                rs.getString("operator_id"),
                rs.getTimestamp("started_at"),
                rs.getTimestamp("completed_at")
            ),
            caseId,
            NODE_STATUS_PENDING
        );
        return list.isEmpty() ? null : list.get(0);
    }

    private int countNodeFormData(long caseId, String nodeCode) {
        Integer count = jdbcTemplate.queryForObject(
            """
            SELECT COUNT(1)
            FROM seq_node_form_data
            WHERE case_id = ?
              AND node_code = ?
            """,
            Integer.class,
            caseId,
            nodeCode
        );
        return count == null ? 0 : count;
    }

    private void insertNodeFormData(
        long caseId,
        long nodeInstanceId,
        String nodeCode,
        String operatorId,
        Map<String, Object> normalizedFields,
        Map<String, Object> computedFields
    ) {
        String sql = """
            INSERT INTO seq_node_form_data (
                case_id,
                node_instance_id,
                node_code,
                operator_id,
                form_data_json,
                computed_data_json
            )
            VALUES (?, ?, ?, ?, ?, ?)
            """;
        jdbcTemplate.update(
            sql,
            caseId,
            nodeInstanceId,
            nodeCode,
            operatorId,
            toJson(normalizedFields),
            toJson(computedFields)
        );
    }

    private String toJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JsonProcessingException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to serialize form data");
        }
    }

    private Map<String, Object> parseJsonMap(String value) {
        if (!StringUtils.hasText(value)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(value, new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to parse form data");
        }
    }

    private long toLong(Object value, String variableName) {
        if (value == null) {
            throw new IllegalStateException("Missing required variable: " + variableName);
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("Variable " + variableName + " must be numeric");
        }
    }

    private String requiredText(Object value, String variableName) {
        String text = asText(value);
        if (!StringUtils.hasText(text)) {
            throw new IllegalStateException("Missing required variable: " + variableName);
        }
        return text;
    }

    private String asText(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String generateCaseNo() {
        return "SEQ-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String emptyToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private String toIso(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant().toString();
    }

    public record CreateCaseCommand(
        String processCode,
        String sampleTypeCode,
        String operatorId,
        String bizRef
    ) {
    }

    public record SubmitNodeCommand(
        String operatorId,
        Map<String, Object> fields
    ) {
    }

    public record CreateCaseResult(
        Long caseId,
        String caseNo,
        String processInstanceId,
        String currentNodeCode
    ) {
    }

    public record CaseDetail(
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

    public record CaseTimelineNode(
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

    public record FieldDefinition(
        String fieldCode,
        String fieldLabel,
        String fieldType,
        Boolean required,
        Boolean readonly,
        String calcFormulaCode,
        String unit
    ) {
    }

    public record CurrentTaskDetail(
        Long caseId,
        String taskId,
        String nodeCode,
        String nodeName,
        List<FieldDefinition> fields
    ) {
    }

    public record SubmitNodeResult(
        Long caseId,
        String caseStatus,
        String nextNodeCode,
        Boolean completed
    ) {
    }

    public record NodeFormDataResult(
        Long caseId,
        String nodeCode,
        String operatorId,
        Map<String, Object> formData,
        Map<String, Object> computedData,
        String submittedAt
    ) {
    }

    private record CaseEntity(
        Long id,
        String caseNo,
        String processCode,
        String sampleTypeCode,
        String flowableProcessInstanceId,
        String status,
        String outcome,
        String currentNodeCode,
        String createdBy,
        String bizRef,
        Timestamp createdAt,
        Timestamp updatedAt,
        Timestamp completedAt
    ) {
    }

    private record NodeInstanceEntity(
        Long id,
        Long caseId,
        String nodeCode,
        String nodeName,
        Integer nodeOrder,
        String status,
        String taskId,
        String operatorId,
        Timestamp startedAt,
        Timestamp completedAt
    ) {
    }

    private record NodeFormDataEntity(
        Long id,
        Long caseId,
        Long nodeInstanceId,
        String nodeCode,
        String operatorId,
        String formDataJson,
        String computedDataJson,
        Timestamp submittedAt
    ) {
    }
}
