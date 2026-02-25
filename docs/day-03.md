# Day 03 学习总结（2小时）

日期：2026-02-25  
主题：流程变量 + Exclusive Gateway 分支控制

## 1. 今日目标

1. 在 BPMN 中加入排他网关（Exclusive Gateway）。
2. 通过流程变量 `approved` 控制“通过/驳回”路径。
3. 为两条分支都补自动化测试，确保逻辑可回归验证。

## 2. 今日交付

1. BPMN 分支流程改造：  
[leave-request.bpmn20.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/processes/leave-request.bpmn20.xml)
2. 分支行为测试（通过/驳回两条路径）：  
[LeaveProcessIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessIntegrationTest.java)

## 3. Flowable 关键知识点（Day 03）

1. `Exclusive Gateway` 会根据条件只选择一条可达路径继续执行。
2. 条件表达式写在 `sequenceFlow -> conditionExpression`，本例用 `${approved == true}`。
3. 网关可配置默认流（`default`），当条件都不满足时走默认路径。
4. 流程变量可以在完成任务时传入，影响后续网关路由。
5. 今天的核心是“变量驱动流程走向”，这是后续审批流的基础。

## 4. 代码怎么读

### 4.1 BPMN 分支定义

文件：[leave-request.bpmn20.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/processes/leave-request.bpmn20.xml)

1. `managerApprovalTask` 完成后不再直接结束，而是流向 `approvalGateway`。
2. `flowGatewayToApprovedEnd` 条件：`${approved == true}`。
3. 网关默认流是 `flowGatewayToRejectedEnd`，对应驳回结束节点。
4. 结束节点拆成两个：`approvedEndEvent` 与 `rejectedEndEvent`。

### 4.2 变量如何进入网关

文件：[LeaveProcessController.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/web/LeaveProcessController.java)

1. `POST /api/process/leave/tasks/{taskId}/complete` 支持提交 `variables`。
2. 完成任务时传入 `{"variables":{"approved":true}}` 或 `false`。
3. Flowable 会把变量写入执行上下文，网关据此做分支判断。

### 4.3 测试如何验证两条分支

文件：[LeaveProcessIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessIntegrationTest.java)

1. `shouldEndAtApprovedPathWhenApprovedIsTrue`：断言命中 `approvedEndEvent`。
2. `shouldEndAtRejectedPathWhenApprovedIsFalse`：断言命中 `rejectedEndEvent`。
3. 两个测试都断言流程实例已结束（运行时查询为空、历史结束时间存在）。

## 5. 执行流程（主链路）

1. 启动流程，生成 `Manager Approval` 待办。
2. 完成任务时传入 `approved` 变量。
3. 网关读取变量后进行分支。
4. 命中“通过”或“驳回”结束节点，流程结束。

## 6. 今日自测记录（先测后写文档）

执行命令：

```bash
mvn test
```

结果：通过（`Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`）。

## 7. 手工验证示例（可选）

### 7.1 通过路径（approved=true）

```bash
curl -X POST http://127.0.0.1:8081/api/process/leave/start \
  -H 'Content-Type: application/json' \
  -d '{"employee":"bao","days":2}'

curl 'http://127.0.0.1:8081/api/process/leave/tasks?assignee=manager'

curl -X POST http://127.0.0.1:8081/api/process/leave/tasks/{taskId}/complete \
  -H 'Content-Type: application/json' \
  -d '{"variables":{"approved":true}}'
```

### 7.2 驳回路径（approved=false）

```bash
curl -X POST http://127.0.0.1:8081/api/process/leave/start \
  -H 'Content-Type: application/json' \
  -d '{"employee":"bao","days":1}'

curl 'http://127.0.0.1:8081/api/process/leave/tasks?assignee=manager'

curl -X POST http://127.0.0.1:8081/api/process/leave/tasks/{taskId}/complete \
  -H 'Content-Type: application/json' \
  -d '{"variables":{"approved":false}}'
```

## 8. 你的学习记录模板（Day 03）

```md
## 我今天理解的网关规则
1.
2.

## 我能解释的变量传递过程
1.
2.
3.

## 我还需要二刷的点
1.
2.
```

## 9. 第4天准备项

1. 在现有流程上增加 `Service Task`，实现自动处理节点。
2. 引入 `JavaDelegate`，让流程不仅有人工任务，还能自动执行业务逻辑。
