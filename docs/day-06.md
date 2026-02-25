# Day 06 学习总结（2小时）

日期：2026-02-25  
主题：流程 REST 能力完善与接口级端到端验证

## 1. 今日目标

1. 完整化流程 REST 调用链（不仅能发起/办结，还能查实例状态与变量）。
2. 通过接口级集成测试验证“从启动到结束”的真实 HTTP 链路。
3. 输出一份可执行的 API 操作手册，便于后续联调或前端接入。

## 2. 今日交付

1. 控制器新增实例状态与变量查询接口：  
[LeaveProcessController.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/web/LeaveProcessController.java)
2. 新增 REST 集成测试（MockMvc）：  
[LeaveProcessRestApiIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessRestApiIntegrationTest.java)
3. 现有流程逻辑与服务层测试继续保持通过：  
[LeaveProcessIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessIntegrationTest.java)

## 3. Flowable 关键知识点（Day 06）

1. 流程引擎对外通常需要两层查询：
`RuntimeService`（运行态） + `HistoryService`（历史态）。
2. 仅有“办结任务”接口不够，生产里还需要“实例状态可视化”与“变量回放能力”。
3. 通过历史活动节点（`approvedEndEvent` / `rejectedEndEvent`）可推导流程最终结果。
4. REST 集成测试要覆盖真实业务路径，而不是只验证单个 API 状态码。

## 4. 新增 REST 接口说明

文件：[LeaveProcessController.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/web/LeaveProcessController.java)

1. `GET /api/process/leave/instances/{processInstanceId}`
作用：查询实例状态、结果、开始/结束时间。  
关键返回字段：
`status`（`RUNNING`/`COMPLETED`）  
`outcome`（`PENDING`/`APPROVED`/`REJECTED`/`UNKNOWN`）

2. `GET /api/process/leave/instances/{processInstanceId}/variables`
作用：查询该实例历史变量快照（审计变量、审批变量、通知变量）。

3. 已有接口复用：
`GET /definitions`、`POST /start`、`GET /tasks`、`POST /tasks/{taskId}/complete`

## 5. API 调用主流程（建议固定成这条链路）

1. `GET /definitions`：确认流程定义可用。
2. `POST /start`：发起流程，拿到 `processInstanceId`。
3. `GET /tasks?assignee=manager`：定位该实例对应待办任务。
4. `POST /tasks/{taskId}/complete`：传入 `approved=true/false` 完成审批。
5. `GET /instances/{processInstanceId}`：查看流程最终状态与结果。
6. `GET /instances/{processInstanceId}/variables`：核对审计与业务变量。

## 6. 接口级测试说明

文件：[LeaveProcessRestApiIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessRestApiIntegrationTest.java)

1. `shouldCompleteApprovedFlowViaRestApi`
验证通过链路：
启动 -> 查待办 -> 完成（approved=true） -> 状态为 `COMPLETED/APPROVED` -> 变量含 `approvalNotification=SENT`。

2. `shouldCompleteRejectedFlowViaRestApi`
验证驳回链路：
启动 -> 查待办 -> 完成（approved=false） -> 状态为 `COMPLETED/REJECTED` -> 不应有 `approvalNotification`。

## 7. 今日自测记录（先测后写文档）

执行命令：

```bash
mvn test
```

结果：通过（`Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`）。

## 8. 你现在可直接用的 API 示例

```bash
# 1) 发起流程
curl -X POST http://127.0.0.1:8081/api/process/leave/start \
  -H 'Content-Type: application/json' \
  -d '{"employee":"bao","days":2}'

# 2) 查询待办
curl 'http://127.0.0.1:8081/api/process/leave/tasks?assignee=manager'

# 3) 完成审批（通过）
curl -X POST http://127.0.0.1:8081/api/process/leave/tasks/{taskId}/complete \
  -H 'Content-Type: application/json' \
  -d '{"variables":{"approved":true}}'

# 4) 查实例状态
curl 'http://127.0.0.1:8081/api/process/leave/instances/{processInstanceId}'

# 5) 查实例变量
curl 'http://127.0.0.1:8081/api/process/leave/instances/{processInstanceId}/variables'
```

## 9. 常见问题排查

1. `404 Task not found`
多见于任务已被完成或 taskId 不是该流程定义。

2. `404 Process instance not found`
实例ID错误，或该环境数据库没有对应历史/运行数据。

3. `outcome=UNKNOWN`
说明实例结束了，但没有命中当前定义的结束节点标识，优先检查 BPMN 节点 ID 是否被改动。

## 10. 你的学习记录模板（Day 06）

```md
## 我今天能独立跑通的 REST 链路
1.
2.
3.

## 我最容易混淆的接口语义
1.
2.

## 我准备给前端/调用方的接入说明
1.
2.
3.
```
