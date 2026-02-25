# Day 7 POC 实施方案（仅后端，无前端）

## 简要总结
目标是基于你给的测序流程说明，实现一个“可配置（MySQL）+ 可执行（Flowable）+ 可验证（REST + 集成测试）”的后端 POC。  
本方案不改前端，直接通过 API 完成“创建流程实例 -> 按节点提交单据 -> 自动流转 -> 查询状态/轨迹/单据”。

## 已锁定决策（按你的选择）
1. 范围：双主流程都做（全质粒测序 + PCR产物测序）。
2. 配置方式：数据库可配置。
3. 数据落库：独立业务表。
4. 公式处理：先用占位公式（保留替换扩展点）。
5. 身份模型：请求体传 `operatorId`。
6. 验收深度：API + 集成测试全链路。

## 一、整体实现路径

### 1. 模块与文件新增（不改已有 leave 示例）
1. 新增 BPMN：`src/main/resources/processes/sequencing-poc.bpmn20.xml`
2. 新增数据库迁移：  
`src/main/resources/db/migration/V7_1__sequencing_schema.sql`  
`src/main/resources/db/migration/V7_2__sequencing_seed.sql`
3. 新增后端包：`com.example.aiflowable.sequencing`
4. 新增控制器：`SequencingProcessController`
5. 新增服务：`SequencingConfigService`、`SequencingCaseService`、`NodeFormValidationService`、`FormulaEngineService`
6. 新增 Flowable Delegate/Listener：`InitSequencingCaseDelegate`、`AdvanceNodeDelegate`、`NodeTaskCreateListener`
7. 新增测试：`SequencingProcessRestApiIntegrationTest`

### 2. 依赖与配置
1. 增加依赖：`spring-boot-starter-jdbc`、`flyway-core`
2. 继续使用 MySQL 8（现有 `flowable_demo`）
3. 不引入前端认证，API 内显式传 `operatorId`

## 二、数据库设计（决策完成）

### 1. 配置表（可维护流程模板）
1. `seq_process_template`
字段：`process_code`、`process_name`、`active`
2. `seq_sample_type_template`
字段：`process_code`、`sample_type_code`、`sample_type_name`、`active`
3. `seq_node_template`
字段：`process_code`、`sample_type_code`、`node_code`、`node_name`、`node_order`、`enabled`
4. `seq_node_field_template`
字段：`process_code`、`sample_type_code`、`node_code`、`field_code`、`field_label`、`field_type`、`required`、`readonly`、`calc_formula_code`、`unit`
5. `seq_formula_template`
字段：`formula_code`、`formula_name`、`expression_or_strategy`、`active`

### 2. 运行表（独立业务落库）
1. `seq_case_instance`
字段：`case_no`、`process_code`、`sample_type_code`、`flowable_process_instance_id`、`status`、`outcome`、`current_node_code`、`created_by`、`created_at`、`updated_at`、`completed_at`
2. `seq_node_instance`
字段：`case_id`、`node_code`、`node_name`、`node_order`、`status`、`task_id`、`operator_id`、`started_at`、`completed_at`
3. `seq_node_form_data`
字段：`case_id`、`node_instance_id`、`node_code`、`operator_id`、`form_data_json`、`computed_data_json`、`submitted_at`

### 3. 种子数据（按原始需求）
1. 全质粒测序（3 个样本类型）节点顺序按文档配置，含跳过逻辑。
2. PCR产物测序（2 个样本类型）节点顺序按文档配置，含跳过逻辑。
3. 节点字段模板按你文档逐项入库。
4. “文库摩尔浓度”字段配置 `calc_formula_code=PCR_LIBRARY_MOLAR_V1`。

## 三、Flowable 流程建模（单一可配置引擎流程）

### 1. BPMN 结构
1. `startEvent`
2. `serviceTask:initCase`（读取配置，初始化 `seq_node_instance` 与首节点变量）
3. `userTask:nodeFormTask`（动态节点任务）
4. `serviceTask:advanceNode`（推进到下一节点，或结束）
5. `exclusiveGateway:hasNextNode`
6. `endEvent`

### 2. 关键变量
1. `caseId`
2. `currentNodeCode`
3. `currentNodeName`
4. `hasNextNode`
5. `outcome`（完成时写入）

### 3. 运行规则
1. 任务创建时监听器写入 `taskName=currentNodeName` 并回填 `seq_node_instance.task_id`
2. 提交节点单据后完成当前 Task，进入 `advanceNode` 决定下一步
3. 没有下一节点即结束实例，并回写 `seq_case_instance.status=COMPLETED`

## 四、REST 接口设计（POC 对外契约）

### 1. 配置查询
1. `GET /api/sequencing/config/processes`
2. `GET /api/sequencing/config/processes/{processCode}/sample-types/{sampleTypeCode}/nodes`

### 2. 实例生命周期
1. `POST /api/sequencing/cases`
请求：`processCode`、`sampleTypeCode`、`operatorId`、`bizRef(optional)`
返回：`caseId`、`caseNo`、`processInstanceId`、`currentNodeCode`
2. `GET /api/sequencing/cases/{caseId}`
返回：`status`、`outcome`、`currentNodeCode`、时间信息
3. `GET /api/sequencing/cases/{caseId}/timeline`
返回：节点实例列表（顺序、状态、操作人、时间）

### 3. 节点处理
1. `GET /api/sequencing/cases/{caseId}/tasks/current`
返回：当前节点 + 该节点字段模板（动态表单定义）
2. `POST /api/sequencing/cases/{caseId}/nodes/{nodeCode}/submit`
请求：`operatorId`、`fields:{...}`
返回：`nextNodeCode` 或 `completed=true`
3. `GET /api/sequencing/cases/{caseId}/nodes/{nodeCode}/form`
返回：该节点已提交单据（原始字段 + 计算字段）

### 4. 错误码约定
1. `400`：必填字段缺失/类型非法
2. `404`：case 或 node 不存在
3. `409`：提交非当前节点、重复提交已完成节点
4. `422`：配置存在但不可执行（无启用节点/字段模板异常）

## 五、核心业务规则（实现时不再二次决策）

1. 节点可执行顺序完全来自 `seq_node_template.node_order`（按样本类型）
2. 只允许提交“当前节点”
3. 每个节点默认只允许提交一次（POC 不做版本回写）
4. 字段校验规则来自 `seq_node_field_template`
5. 占位公式 `PCR_LIBRARY_MOLAR_V1`：  
`molar_nM = digestion_concentration_ng_ul * 1_000_000 / (660 * amplicon_length_bp)`  
默认 `amplicon_length_bp=1000`（若请求未提供）
6. 计算结果写入 `computed_data_json`，并可同步写流程变量供后续使用
7. `operatorId` 必填，写入 `seq_node_instance.operator_id` 与 `seq_node_form_data.operator_id`

## 六、测试与验收（第7天完成标准）

### 1. 自动化测试
1. `SequencingProcessRestApiIntegrationTest`
2. 场景 A：全质粒 + 平板/沉菌（完整 5 节点）
3. 场景 B：全质粒 + 直抽菌液（跳过摇菌）
4. 场景 C：全质粒 + 质粒核酸（跳过摇菌+核酸提取）
5. 场景 D：PCR原液（完整 4 节点，验证公式计算）
6. 场景 E：PCR已纯化（跳过样本前处理）
7. 负例：缺必填、错节点提交、重复提交

### 2. 验收命令
1. `mvn test` 全通过
2. 用 `curl` 可跑通任一主流程从创建到完成
3. 数据库可查到：
`seq_case_instance`、`seq_node_instance`、`seq_node_form_data` 与 Flowable 历史一致

## 七、实施顺序（建议一天内完成）

1. 先建迁移脚本和种子数据（schema + config）
2. 再建 BPMN 与 delegate/listener（跑通最短流程）
3. 再实现 API 与校验/公式
4. 最后补全测试与 API 文档示例

## 八、明确假设与默认值

1. 本 POC 不接入前端、不接入登录体系
2. `operatorId` 由调用方传入且默认可信
3. 不实现配置导入器（YAML/CSV）
4. 不实现流程回退/撤回/并行节点
5. 单租户、单库、单环境验证
6. 现有 Day1-Day6 示例流程继续保留，不做替换
