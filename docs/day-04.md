# Day 04 学习总结（2小时）

日期：2026-02-25  
主题：在审批流中引入 Service Task + JavaDelegate

## 1. 今日目标

1. 在“审批通过”分支增加自动化处理节点（Service Task）。
2. 使用 `JavaDelegate` 承载自动处理逻辑。
3. 用测试验证“通过分支会执行自动节点，驳回分支不会执行”。

## 2. 今日交付

1. BPMN 增加 Service Task：  
[leave-request.bpmn20.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/processes/leave-request.bpmn20.xml)
2. JavaDelegate 实现自动节点逻辑：  
[LeaveApprovedNotificationDelegate.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/flowable/delegate/LeaveApprovedNotificationDelegate.java)
3. 测试补充分支断言与变量断言：  
[LeaveProcessIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessIntegrationTest.java)

## 3. Flowable 关键知识点（Day 04）

1. `Service Task` 是流程中的自动执行节点，不需要人工操作。
2. `flowable:class` 可直接绑定一个 `JavaDelegate` 实现类。
3. `JavaDelegate#execute` 会在流程走到该节点时被调用。
4. 自动节点适合做通知、调用外部系统、写审计字段等“机器工作”。
5. 人工节点（User Task）和自动节点（Service Task）组合是典型业务流程模式。

## 4. 代码怎么读

### 4.1 BPMN 结构变化

文件：[leave-request.bpmn20.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/processes/leave-request.bpmn20.xml)

1. `approved == true` 不再直接到结束节点，而是先流向 `notifyApprovedTask`。
2. `notifyApprovedTask` 绑定 `flowable:class="com.example.aiflowable.flowable.delegate.LeaveApprovedNotificationDelegate"`。
3. Service Task 执行后再到 `approvedEndEvent`。
4. 驳回路径仍然直接到 `rejectedEndEvent`。

### 4.2 Delegate 执行逻辑

文件：[LeaveApprovedNotificationDelegate.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/flowable/delegate/LeaveApprovedNotificationDelegate.java)

1. 从流程变量读取 `employee` 与 `days`。
2. 写日志模拟“通知已发送”。
3. 设置流程变量 `approvalNotification=SENT`，用于后续审计和测试验证。

### 4.3 测试如何证明逻辑正确

文件：[LeaveProcessIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessIntegrationTest.java)

1. 通过分支：断言 `notifyApprovedTask` 被执行，且历史变量 `approvalNotification` 存在并为 `SENT`。
2. 驳回分支：断言 `notifyApprovedTask` 未执行，且 `approvalNotification` 不存在。
3. 两条分支都断言流程实例最终结束。

## 5. 执行流程（主链路）

1. 发起流程 -> 生成 `Manager Approval` 任务。
2. 完成任务并传入 `approved=true/false`。
3. 网关判断：  
`true` -> Service Task（自动通知）-> 通过结束。  
`false` -> 驳回结束。

## 6. 今日自测记录（先测后写文档）

执行命令：

```bash
mvn test
```

结果：通过（`Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`）。

同时在测试日志中已看到 Delegate 执行日志：

`Leave approved notification executed. employee=bao, days=2`

## 7. 你的学习记录模板（Day 04）

```md
## 我今天理解的“人工节点 + 自动节点”协作关系
1.
2.

## 我能解释的 Service Task 执行时机
1.
2.

## 我想在后续项目中复用的点
1.
2.
```

## 8. 第5天准备项

1. 为用户任务增加 `TaskListener`（监听任务创建/完成）。
2. 把任务行为日志化，形成最小审计链路。
