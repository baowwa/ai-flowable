# Flowable 接口调用路径与数据库表关系图

本文包含：
- API 调用路径（时序图），展示 Flowable 驱动流程的端到端调用链路。
- 测序 POC 业务表关系图，并标注与 Flowable 引擎表的关联。

## 接口调用路径

### 请假审批流程（REST -> Flowable）

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant API as LeaveProcessController
    participant Flowable as Flowable 引擎
    participant DB as MySQL（ACT_*）

    Client->>API: GET /api/process/leave/definitions
    API->>Flowable: RepositoryService 查询定义
    Flowable->>DB: ACT_RE_PROCDEF
    DB-->>Flowable: definitions
    Flowable-->>API: definitions
    API-->>Client: 200 OK

    Client->>API: POST /api/process/leave/start
    API->>Flowable: RuntimeService.startProcessInstanceByKey
    Flowable->>DB: ACT_RU_EXECUTION + ACT_RU_TASK
    Flowable-->>API: processInstanceId
    API-->>Client: 200 OK

    Client->>API: GET /api/process/leave/tasks?assignee=manager
    API->>Flowable: TaskService 查询待办
    Flowable->>DB: ACT_RU_TASK
    Flowable-->>API: task list
    API-->>Client: 200 OK

    Client->>API: POST /api/process/leave/tasks/{taskId}/complete (approved=true/false)
    API->>Flowable: TaskService.complete
    Flowable->>DB: ACT_RU_TASK -> ACT_HI_*（完成归档）
    Flowable-->>API: 204 No Content
    API-->>Client: 204 No Content

    Client->>API: GET /api/process/leave/instances/{processInstanceId}
    API->>Flowable: RuntimeService + HistoryService
    Flowable->>DB: ACT_RU_EXECUTION + ACT_HI_PROCINST + ACT_HI_ACTINST
    Flowable-->>API: status/outcome
    API-->>Client: 200 OK

    Client->>API: GET /api/process/leave/instances/{processInstanceId}/variables
    API->>Flowable: HistoryService
    Flowable->>DB: ACT_HI_VARINST
    Flowable-->>API: variables
    API-->>Client: 200 OK
```

### 测序 POC 流程（REST -> Flowable -> 业务表）

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant API as SequencingProcessController
    participant Service as SequencingCaseService
    participant Flowable as Flowable 引擎
    participant DB as MySQL（seq_* + ACT_*）

    Client->>API: GET /api/sequencing/config/processes
    API->>Service: listActiveProcesses
    Service->>DB: seq_process_template + seq_sample_type_template
    DB-->>Service: config
    Service-->>API: config list
    API-->>Client: 200 OK

    Client->>API: POST /api/sequencing/cases
    API->>Service: createCase(command)
    Service->>DB: INSERT seq_case_instance
    Service->>Flowable: startProcessInstanceByKey
    Flowable->>DB: ACT_RU_EXECUTION + ACT_RU_TASK
    Flowable-->>Service: processInstanceId
    Service->>DB: UPDATE seq_case_instance（status/current_node_code）
    Service-->>API: caseId + processInstanceId
    API-->>Client: 200 OK

    Client->>API: GET /api/sequencing/cases/{caseId}/tasks/current
    API->>Service: getCurrentTask
    Service->>DB: seq_case_instance + seq_node_field_template
    Service->>Flowable: TaskService 查询
    Flowable->>DB: ACT_RU_TASK
    Flowable-->>Service: task
    Service-->>API: current node + fields
    API-->>Client: 200 OK

    Client->>API: POST /api/sequencing/cases/{caseId}/nodes/{nodeCode}/submit
    API->>Service: submitNodeForm
    Service->>DB: 校验配置 + INSERT seq_node_form_data
    Service->>Flowable: TaskService.complete（variables）
    Flowable->>DB: ACT_RU_TASK -> ACT_HI_*（完成归档）
    Flowable->>Service: AdvanceNodeDelegate -> advanceCase
    Service->>DB: UPDATE seq_node_instance + seq_case_instance
    Service-->>API: nextNodeCode/completed
    API-->>Client: 200 OK

    Client->>API: GET /api/sequencing/cases/{caseId}/timeline
    API->>Service: getTimeline
    Service->>DB: seq_node_instance
    Service-->>API: timeline
    API-->>Client: 200 OK
```

## BPMN 流程图

### 请假审批流程（leave-request.bpmn20.xml）

```mermaid
flowchart TD
    Start((Start)) --> ManagerTask[Manager Approval]
    ManagerTask --> Gateway{{Approval Decision}}
    Gateway -- approved == true --> NotifyTask[Notify Approved Result]
    NotifyTask --> ApprovedEnd((Approved End))
    Gateway -- default --> RejectedEnd((Rejected End))
```

### 测序 POC 流程（sequencing-poc.bpmn20.xml）

```mermaid
flowchart TD
    Start((Start)) --> InitCase[Init Sequencing Case]
    InitCase --> NodeTask[Node Form Task]
    NodeTask --> AdvanceNode[Advance Node]
    AdvanceNode --> HasNext{{Has Next Node?}}
    HasNext -- true --> NodeTask
    HasNext -- false --> End((End))
```

## 数据库表关系图（测序 POC）

```mermaid
erDiagram
    SEQ_PROCESS_TEMPLATE {
        bigint id PK
        varchar process_code
        varchar process_name
        tinyint active
    }
    SEQ_SAMPLE_TYPE_TEMPLATE {
        bigint id PK
        varchar process_code FK
        varchar sample_type_code
        varchar sample_type_name
        tinyint active
    }
    SEQ_NODE_TEMPLATE {
        bigint id PK
        varchar process_code FK
        varchar sample_type_code FK
        varchar node_code
        varchar node_name
        int node_order
        tinyint enabled
    }
    SEQ_NODE_FIELD_TEMPLATE {
        bigint id PK
        varchar process_code FK
        varchar sample_type_code FK
        varchar node_code FK
        varchar field_code
        varchar field_type
        tinyint required
        tinyint readonly
        varchar calc_formula_code FK
    }
    SEQ_FORMULA_TEMPLATE {
        bigint id PK
        varchar formula_code
        varchar formula_name
        tinyint active
    }
    SEQ_CASE_INSTANCE {
        bigint id PK
        varchar case_no
        varchar process_code
        varchar sample_type_code
        varchar flowable_process_instance_id
        varchar status
        varchar outcome
        varchar current_node_code
    }
    SEQ_NODE_INSTANCE {
        bigint id PK
        bigint case_id FK
        varchar node_code
        varchar node_name
        int node_order
        varchar status
        varchar task_id
        varchar operator_id
    }
    SEQ_NODE_FORM_DATA {
        bigint id PK
        bigint case_id FK
        bigint node_instance_id FK
        varchar node_code
        varchar operator_id
    }

    SEQ_PROCESS_TEMPLATE ||--o{ SEQ_SAMPLE_TYPE_TEMPLATE : "process_code"
    SEQ_PROCESS_TEMPLATE ||--o{ SEQ_NODE_TEMPLATE : "process_code"
    SEQ_SAMPLE_TYPE_TEMPLATE ||--o{ SEQ_NODE_TEMPLATE : "sample_type_code"
    SEQ_NODE_TEMPLATE ||--o{ SEQ_NODE_FIELD_TEMPLATE : "node_code"
    SEQ_FORMULA_TEMPLATE ||--o{ SEQ_NODE_FIELD_TEMPLATE : "calc_formula_code"
    SEQ_CASE_INSTANCE ||--o{ SEQ_NODE_INSTANCE : "case_id"
    SEQ_NODE_INSTANCE ||--o{ SEQ_NODE_FORM_DATA : "node_instance_id"
    SEQ_CASE_INSTANCE ||--o{ SEQ_NODE_FORM_DATA : "case_id"
```

说明：
- `seq_case_instance.flowable_process_instance_id` 对应 Flowable 引擎实例（`ACT_RU_EXECUTION` / `ACT_HI_PROCINST`）。
- `seq_node_instance.task_id` 对应 Flowable 任务（`ACT_RU_TASK` / `ACT_HI_TASKINST`）。
