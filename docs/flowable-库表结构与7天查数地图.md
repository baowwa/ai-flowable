zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz# Flowable 库表结构与 Day1~Day7 查数地图

日期：2026-02-25  
数据库：`flowable_demo`（MySQL 8）

## 1. 先记住 5 个“定位锚点”

1. `processDefinitionId`：流程定义ID，对应 `ACT_RE_PROCDEF.ID_`
2. `processInstanceId`：流程实例ID，对应 `ACT_RU_EXECUTION.PROC_INST_ID_` / `ACT_HI_PROCINST.PROC_INST_ID_`
3. `taskId`：任务ID，对应 `ACT_RU_TASK.ID_` / `ACT_HI_TASKINST.ID_`
4. `caseId`：测序业务单ID，对应 `seq_case_instance.id`
5. 业务与引擎关联键：`seq_case_instance.flowable_process_instance_id = processInstanceId`

## 2. Flowable `ACT_*` 表结构（你项目里真正存在的）

当前库里已有 `ACT_*` 表，建议你先重点掌握下面这些。

### 2.1 部署与定义层（Repository）

1. `ACT_RE_DEPLOYMENT`  
用途：一次部署记录。  
关键字段：`ID_`、`NAME_`、`DEPLOY_TIME_`

2. `ACT_RE_PROCDEF`  
用途：流程定义（BPMN）元数据。  
关键字段：`ID_`、`KEY_`、`NAME_`、`VERSION_`、`DEPLOYMENT_ID_`、`RESOURCE_NAME_`

3. `ACT_GE_BYTEARRAY`  
用途：部署资源二进制（BPMN XML 等）。  
关键字段：`ID_`、`NAME_`、`DEPLOYMENT_ID_`、`BYTES_`

### 2.2 运行态（Runtime）

1. `ACT_RU_EXECUTION`  
用途：流程实例/执行树，流程“正在跑”时一定会用到。  
关键字段：`ID_`、`PROC_INST_ID_`、`PROC_DEF_ID_`、`ACT_ID_`、`IS_ACTIVE_`、`START_TIME_`

2. `ACT_RU_TASK`  
用途：当前待办任务。  
关键字段：`ID_`、`PROC_INST_ID_`、`TASK_DEF_KEY_`、`NAME_`、`ASSIGNEE_`、`CREATE_TIME_`

3. `ACT_RU_VARIABLE`  
用途：运行中变量。  
关键字段：`ID_`、`PROC_INST_ID_`、`TASK_ID_`、`NAME_`、`TYPE_`、`TEXT_`、`LONG_`、`DOUBLE_`

4. `ACT_RU_ACTINST`  
用途：运行中的活动节点实例。  
关键字段：`ID_`、`PROC_INST_ID_`、`ACT_ID_`、`ACT_NAME_`、`ACT_TYPE_`

### 2.3 历史态（History）

1. `ACT_HI_PROCINST`  
用途：流程实例历史（是否结束看 `END_TIME_`）。  
关键字段：`PROC_INST_ID_`、`PROC_DEF_ID_`、`START_TIME_`、`END_TIME_`、`END_ACT_ID_`

2. `ACT_HI_TASKINST`  
用途：任务历史。  
关键字段：`ID_`、`PROC_INST_ID_`、`TASK_DEF_KEY_`、`ASSIGNEE_`、`START_TIME_`、`END_TIME_`

3. `ACT_HI_ACTINST`  
用途：活动节点历史（查经过了哪些节点最有用）。  
关键字段：`ID_`、`PROC_INST_ID_`、`ACT_ID_`、`ACT_NAME_`、`ACT_TYPE_`、`START_TIME_`、`END_TIME_`

4. `ACT_HI_VARINST`  
用途：变量历史快照。  
关键字段：`ID_`、`PROC_INST_ID_`、`TASK_ID_`、`NAME_`、`VAR_TYPE_`、`TEXT_`、`LONG_`、`DOUBLE_`

5. `ACT_HI_TSK_LOG`  
用途：任务事件日志（辅助审计）。  
关键字段：`TASK_ID_`、`TYPE_`、`TIME_STAMP_`、`PROC_INST_ID_`

### 2.4 引擎元数据

1. `ACT_GE_PROPERTY`  
用途：引擎版本与配置属性。  
关键字段：`NAME_`、`VALUE_`  
你库里可见：`schema.version`、`schema.history`、`next.dbid`。

## 3. Day1~Day6（请假流）每一步查哪张表

流程 key：`leaveApprovalProcess`

### 3.1 Day1：引擎是否初始化成功

1. 看引擎属性  
查：`ACT_GE_PROPERTY`  
目标：看到 `schema.version`、`schema.history`

2. 看流程表是否存在  
查：`SHOW TABLES LIKE 'ACT_%'`  
目标：有 `ACT_RE_*`、`ACT_RU_*`、`ACT_HI_*`

### 3.2 Day2：定义部署 -> 启动实例 -> 生成待办 -> 办结

1. 查定义是否部署  
查：`ACT_RE_PROCDEF`、`ACT_RE_DEPLOYMENT`

2. 启动后查运行态实例  
查：`ACT_RU_EXECUTION`

3. 启动后查当前待办  
查：`ACT_RU_TASK`（`TASK_DEF_KEY_='managerApprovalTask'`）

4. 完成任务后查流程是否结束  
查：`ACT_HI_PROCINST`（`END_TIME_` 非空）  
补充：`ACT_RU_TASK` 对应实例应为 0 行（已办结）

### 3.3 Day3：网关分支（approved=true/false）

1. 查变量 `approved`  
查：`ACT_HI_VARINST`（`NAME_='approved'`）

2. 查命中哪个结束节点  
查：`ACT_HI_ACTINST`（`ACT_ID_ in ('approvedEndEvent','rejectedEndEvent')`）

### 3.4 Day4：Service Task 是否执行

1. 查 Service Task 轨迹  
查：`ACT_HI_ACTINST`（`ACT_ID_='notifyApprovedTask'`）

2. 查自动节点写入变量  
查：`ACT_HI_VARINST`（`NAME_='approvalNotification'`，值应为 `SENT`）

### 3.5 Day5：TaskListener 审计变量

1. 查监听器写入变量  
查：`ACT_HI_VARINST`  
变量名：
`managerApprovalTaskCreated`  
`managerApprovalTaskCreatedAt`  
`managerApprovalTaskCompleted`  
`managerApprovalTaskCompletedAt`

2. 可选查任务事件日志  
查：`ACT_HI_TSK_LOG`

### 3.6 Day6：REST 查询状态与变量的落表来源

1. `GET /instances/{processInstanceId}`  
主要对应：`ACT_RU_EXECUTION` + `ACT_HI_PROCINST` + `ACT_HI_ACTINST`

2. `GET /instances/{processInstanceId}/variables`  
主要对应：`ACT_HI_VARINST`

## 4. Day7（测序 POC）每一步查哪张表

流程 key：`sequencingPocProcess`  
业务表前缀：`seq_*`

### 4.1 配置查询接口

1. `GET /api/sequencing/config/processes`  
查：`seq_process_template`、`seq_sample_type_template`

2. `GET /api/sequencing/config/processes/{processCode}/sample-types/{sampleTypeCode}/nodes`  
查：`seq_node_template`、`seq_node_field_template`

### 4.2 创建测序 case（`POST /api/sequencing/cases`）

1. 业务主单创建  
查：`seq_case_instance`（`status` 从 `CREATED` 到 `RUNNING`）

2. Flowable 实例启动  
查：`ACT_RU_EXECUTION`（按 `PROC_INST_ID_`）  
查：`ACT_RU_TASK`（当前 `nodeFormTask`）

3. 节点实例初始化  
查：`seq_node_instance`（按 `case_id`，初始 `PENDING/IN_PROGRESS`）

4. 变量初始化  
查：`ACT_RU_VARIABLE`（`caseId`、`processCode`、`sampleTypeCode`、`currentNodeCode`、`hasNextNode`）

### 4.3 查当前任务（`GET /cases/{caseId}/tasks/current`）

1. 先定位业务单  
查：`seq_case_instance`（取 `flowable_process_instance_id`、`current_node_code`）

2. 再取引擎待办  
查：`ACT_RU_TASK`（按 `PROC_INST_ID_`）

3. 动态字段定义  
查：`seq_node_field_template`

### 4.4 提交节点（`POST /cases/{caseId}/nodes/{nodeCode}/submit`）

1. 表单与计算值落库  
查：`seq_node_form_data`（`form_data_json`、`computed_data_json`）

2. 节点执行人记录  
查：`seq_node_instance.operator_id`

3. 完成当前任务并推进  
查：`ACT_RU_TASK`（当前任务消失、下一任务产生）  
查：`ACT_RU_VARIABLE`（`currentNodeCode` / `hasNextNode` 更新）

4. 节点状态变化  
查：`seq_node_instance.status`（当前节点 -> `COMPLETED`，下一节点 -> `IN_PROGRESS`）

### 4.5 结束实例（最后节点提交后）

1. 业务结束态  
查：`seq_case_instance`（`status=COMPLETED`、`outcome=COMPLETED`、`completed_at` 非空）

2. 运行态清空  
查：`ACT_RU_EXECUTION`、`ACT_RU_TASK`（该实例通常为 0 行）

3. 历史态留存  
查：`ACT_HI_PROCINST`（`END_TIME_` 非空）  
查：`ACT_HI_ACTINST`（完整节点轨迹）  
查：`ACT_HI_VARINST`（变量历史）

### 4.6 时间线与单据接口

1. `GET /cases/{caseId}/timeline`  
查：`seq_node_instance`

2. `GET /cases/{caseId}/nodes/{nodeCode}/form`  
查：`seq_node_form_data`（最近一次提交记录）

## 5. 一套可直接复用的 SQL 模板

把下面变量先替换：
`{procInstId}`、`{caseId}`、`{taskId}`

```sql
-- A. 查流程定义（请假流 / 测序流）
SELECT ID_, KEY_, NAME_, VERSION_, DEPLOYMENT_ID_
FROM ACT_RE_PROCDEF
WHERE KEY_ IN ('leaveApprovalProcess', 'sequencingPocProcess')
ORDER BY KEY_, VERSION_ DESC;

-- B. 查实例运行态
SELECT ID_, PROC_INST_ID_, PROC_DEF_ID_, ACT_ID_, IS_ACTIVE_, START_TIME_
FROM ACT_RU_EXECUTION
WHERE PROC_INST_ID_ = '{procInstId}';

-- C. 查当前待办
SELECT ID_, PROC_INST_ID_, TASK_DEF_KEY_, NAME_, ASSIGNEE_, CREATE_TIME_
FROM ACT_RU_TASK
WHERE PROC_INST_ID_ = '{procInstId}'
ORDER BY CREATE_TIME_ DESC;

-- D. 查变量（运行态 + 历史态）
SELECT NAME_, TYPE_, TEXT_, LONG_, DOUBLE_
FROM ACT_RU_VARIABLE
WHERE PROC_INST_ID_ = '{procInstId}'
ORDER BY NAME_;

SELECT NAME_, VAR_TYPE_, TEXT_, LONG_, DOUBLE_, LAST_UPDATED_TIME_
FROM ACT_HI_VARINST
WHERE PROC_INST_ID_ = '{procInstId}'
ORDER BY NAME_;

-- E. 查活动轨迹
SELECT ACT_ID_, ACT_NAME_, ACT_TYPE_, START_TIME_, END_TIME_
FROM ACT_HI_ACTINST
WHERE PROC_INST_ID_ = '{procInstId}'
ORDER BY START_TIME_, ID_;

-- F. 查流程结束状态
SELECT PROC_INST_ID_, START_TIME_, END_TIME_, END_ACT_ID_
FROM ACT_HI_PROCINST
WHERE PROC_INST_ID_ = '{procInstId}';

-- G. 查 Day7 业务主单 + 节点 + 表单
SELECT id, case_no, flowable_process_instance_id, status, outcome, current_node_code, completed_at
FROM seq_case_instance
WHERE id = {caseId};

SELECT id, case_id, node_code, node_name, node_order, status, task_id, operator_id, started_at, completed_at
FROM seq_node_instance
WHERE case_id = {caseId}
ORDER BY node_order;

SELECT id, case_id, node_code, operator_id, form_data_json, computed_data_json, submitted_at
FROM seq_node_form_data
WHERE case_id = {caseId}
ORDER BY submitted_at, id;
```

## 6. 熟悉 Flowable 的最短实践路径（按你当前项目）

1. 固定只追一条实例：先跑请假流，再拿同一个 `processInstanceId` 在 `ACT_RU_*` / `ACT_HI_*` 来回对照。
2. 再追一条 Day7 case：拿 `caseId` + `flowable_process_instance_id` 做“业务表和引擎表双向映射”。
3. 每做一次接口调用，都立刻执行本页 SQL 模板，观察哪些表新增、哪些表清空、哪些字段变化。
4. 重点记三件事：  
运行态看 `ACT_RU_*`，结束态看 `ACT_HI_*`，业务语义看 `seq_*`。
