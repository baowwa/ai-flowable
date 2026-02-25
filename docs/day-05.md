# Day 05 学习总结（2小时）

日期：2026-02-25  
主题：用户任务 TaskListener 与最小审计链路

## 1. 今日目标

1. 给用户任务增加 `TaskListener`（`create` + `complete`）。
2. 在监听器中记录任务行为日志，并落审计变量。
3. 用测试验证监听器行为在两条流程分支都生效。

## 2. 今日交付

1. BPMN 用户任务监听配置：  
[leave-request.bpmn20.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/processes/leave-request.bpmn20.xml)
2. TaskListener 实现类：  
[ManagerApprovalTaskAuditListener.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/flowable/listener/ManagerApprovalTaskAuditListener.java)
3. 测试补充审计变量断言：  
[LeaveProcessIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessIntegrationTest.java)

## 3. Flowable 关键知识点（Day 05）

1. `TaskListener` 用于监听用户任务生命周期事件，如 `create`、`assignment`、`complete`。
2. 监听器可在任务事件发生时写流程变量，构建轻量审计信息。
3. 监听器配置在 BPMN 的 `userTask -> extensionElements` 中。
4. 审计变量可通过 `HistoryService` 查询，适合做“流程发生过什么”的回放依据。

## 4. 代码怎么读

### 4.1 BPMN 监听配置

文件：[leave-request.bpmn20.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/processes/leave-request.bpmn20.xml)

1. 在 `managerApprovalTask` 下新增 `extensionElements`。
2. 注册两个监听事件：`event="create"` 和 `event="complete"`。
3. 两个事件都指向同一个监听器类 `ManagerApprovalTaskAuditListener`。

### 4.2 监听器逻辑

文件：[ManagerApprovalTaskAuditListener.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/flowable/listener/ManagerApprovalTaskAuditListener.java)

1. `notify` 中根据 `eventName` 区分创建与完成事件。
2. 日志字段包含：事件名、任务ID、处理人、流程实例ID。
3. `create` 事件写入：
`managerApprovalTaskCreated=true`
`managerApprovalTaskCreatedAt=<时间戳>`
4. `complete` 事件写入：
`managerApprovalTaskCompleted=true`
`managerApprovalTaskCompletedAt=<时间戳>`

### 4.3 测试如何验证审计链路

文件：[LeaveProcessIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessIntegrationTest.java)

1. 新增 `assertTaskAuditVariables`，统一校验审计变量。
2. 在“通过分支”和“驳回分支”两个测试中都调用该校验。
3. 断言包括：创建/完成标记都为 `true`，两个时间戳变量都存在。

## 5. 执行流程（主链路）

1. 流程到达 `managerApprovalTask` 时触发 `create` 监听。
2. 用户完成任务时触发 `complete` 监听。
3. 监听器写入审计变量，流程继续走网关与后续节点。
4. 流程结束后可从历史表读取完整审计变量。

## 6. 今日自测记录（先测后写文档）

执行命令：

```bash
mvn test
```

结果：通过（`Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`）。

日志中确认监听器触发：

1. `ManagerApprovalTask event=create ...`
2. `ManagerApprovalTask event=complete ...`

## 7. 你的学习记录模板（Day 05）

```md
## 我今天理解的 TaskListener 触发时机
1.
2.

## 我能解释的审计变量设计
1.
2.
3.

## 我后续想补充的审计字段
1.
2.
```

## 8. 第6天准备项

1. 把现有流程能力整理成更清晰的 API 调用路径。
2. 做一轮面向“流程驱动”的 REST 验证和文档沉淀，形成可复用操作手册。
