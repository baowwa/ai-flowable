# Day 02 学习总结（2小时）

日期：2026-02-25  
主题：第一个 BPMN 流程端到端（部署 -> 启动 -> 待办 -> 完成）

## 1. 今日目标

1. 新增并部署第一个 BPMN 流程定义。
2. 用代码启动流程实例，并产生用户任务。
3. 提供最小 REST 接口驱动流程执行。
4. 通过自动化测试与接口冒烟验证整个链路。

## 2. 今日交付

1. BPMN 文件：[leave-request.bpmn20.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/processes/leave-request.bpmn20.xml)
2. 流程接口控制器：[LeaveProcessController.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/web/LeaveProcessController.java)
3. 集成测试：[LeaveProcessIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessIntegrationTest.java)

## 3. Flowable 关键知识点（Day 02）

1. `Process Definition` 是流程模板（BPMN），`Process Instance` 是某次运行实例，`Task` 是实例中的待办节点。
2. Flowable Spring Boot 会自动扫描 `src/main/resources/processes` 下的 `.bpmn20.xml` 并部署。
3. `RuntimeService` 负责启动流程实例，`TaskService` 负责查询与完成用户任务，`RepositoryService` 用于查流程定义。
4. 最小可运行流程可以先从 `StartEvent -> UserTask -> EndEvent` 起步，不要一开始引入网关/监听器。

补充说明：
`Process Definition` 就是 BPMN 的流程定义文件（也就是 `.bpmn20.xml`），可视化拖拽工具最终会生成/保存为这类 XML 文件供 Flowable 部署。

### Flowable 基本工作流程时序图

```mermaid
sequenceDiagram
    participant App as Spring Boot 应用
    participant Repo as RepositoryService
    participant Runtime as RuntimeService
    participant Task as TaskService
    participant Flowable as Flowable 引擎
    participant DB as MySQL (ACT_*)

    App->>Flowable: 启动应用（自动部署 BPMN）
    Flowable->>Repo: 部署流程定义
    Repo->>DB: ACT_RE_DEPLOYMENT + ACT_RE_PROCDEF
    DB-->>Repo: 定义已保存

    App->>Runtime: startProcessInstanceByKey
    Runtime->>DB: ACT_RU_EXECUTION + ACT_RU_TASK
    DB-->>Runtime: 实例与待办已创建

    App->>Task: 查询待办任务
    Task->>DB: ACT_RU_TASK
    DB-->>Task: 返回任务列表

    App->>Task: complete(taskId, variables)
    Task->>DB: ACT_RU_TASK 删除 + ACT_HI_* 归档
    DB-->>Task: 任务完成
```


## 4. 代码怎么读

### 4.1 先看 BPMN 定义

文件：[leave-request.bpmn20.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/processes/leave-request.bpmn20.xml)

1. `process id="leaveApprovalProcess"`：这是启动流程时用的 key。
2. 主链路：`startEvent -> managerApprovalTask -> endEvent`。
3. `flowable:assignee="manager"`：任务默认分配给 `manager`。

### 4.2 再看流程接口

文件：[LeaveProcessController.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/web/LeaveProcessController.java)

1. `GET /api/process/leave/definitions`：查看已部署流程定义。
2. `POST /api/process/leave/start`：启动一个请假流程实例。
3. `GET /api/process/leave/tasks?assignee=manager`：查询某人待办。
4. `POST /api/process/leave/tasks/{taskId}/complete`：完成指定任务。

### 4.3 最后看自动化测试

文件：[LeaveProcessIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/flowable/LeaveProcessIntegrationTest.java)

1. 先验证流程定义已自动部署。
2. 启动实例后断言任务生成成功。
3. 完成任务后断言流程实例结束，并可从历史表查询到结束时间。

## 5. 执行流程（你要记住的主链路）

1. 应用启动，Flowable 自动部署 `leaveApprovalProcess`。
2. 调用 `/start` 创建流程实例。
3. Flowable 在用户任务节点生成待办（assignee=`manager`）。
4. 调用 `/tasks` 查到待办后，使用 `/complete` 完成任务。
5. 流程流转到结束节点，实例结束。

## 6. 今日自测记录（先测后写文档）

### 6.1 自动化测试

执行命令：

```bash
mvn test
```

结果：通过（`Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`）。

### 6.2 接口冒烟

执行顺序：

1. `GET /api/process/leave/definitions` 有定义返回。
2. `POST /api/process/leave/start` 返回 `processInstanceId`。
3. `GET /api/process/leave/tasks?assignee=manager` 能查到任务。
4. `POST /api/process/leave/tasks/{taskId}/complete` 返回 `204`。
5. 再查任务列表返回 `[]`。

## 7. 你的学习记录模板（复制给后续每天）

```md
## 今日我真正搞懂了什么
1.
2.

## 我还不清楚的点
1.
2.

## 我能自己复述的流程
1.
2.
3.

## 明天开始前我要先复习的3件事
1.
2.
3.
```

## 8. 第3天准备项

1. 在 BPMN 中加入 `Exclusive Gateway`，根据变量走不同分支。
2. 增加“通过/驳回”两条路径并补测试覆盖。
