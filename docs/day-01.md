# Day 01 学习总结（2小时）

日期：2026-02-25  
主题：Flowable 入门环境跑通（Spring Boot + MySQL 8）

## 1. 今日目标

1. 搭建一个可运行的 Flowable 最小项目。
2. 使用 MySQL 8 作为流程引擎存储。
3. 启动应用并验证 Flowable 自动建表成功。
4. 看懂当前代码每一部分在做什么。

## 2. 今日完成内容

1. 创建 Maven 工程骨架，JDK 固定为 21。
2. 引入 Spring Boot 与 Flowable Process Starter。
3. 配置 MySQL 数据源（`root/root123`，库 `flowable_demo`）。
4. 启动 Docker 容器 `mysql-bao`（MySQL 8）。
5. 启动应用并确认 Flowable 引擎初始化成功。
6. 提供探活接口 `GET /api/ping`，返回 `pong`。

## 3. Flowable 核心知识点（今天先掌握这几个）

1. Flowable 是工作流/BPMN 引擎，负责流程定义、流程实例、任务、历史数据等。
2. `flowable-spring-boot-starter-process` 会把流程引擎自动装配进 Spring Boot。
3. `flowable.database-schema-update: true` 会在启动时自动创建/更新 Flowable 需要的数据库表。
4. 第一天不需要先学复杂 BPMN，只要先让引擎稳定启动并连通数据库。
5. 日志里看到 `ProcessEngine default created`，说明流程引擎已经就绪。

## 4. 代码怎么读（按这个顺序看）

### 4.1 依赖层：`pom.xml`

文件：[pom.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/pom.xml)

1. `spring-boot-starter-parent`：管理 Spring 生态依赖版本。
2. `<java.version>21</java.version>`：统一编译与运行目标为 JDK 21。
3. `flowable-spring-boot-starter-process`：引入流程引擎核心能力。
4. `mysql-connector-j`：让应用可以连接 MySQL 8。
5. `spring-boot-starter-web`：提供 HTTP 接口能力（用于后续流程 REST 化）。

### 4.2 配置层：`application.yml`

文件：[application.yml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/application.yml)

1. `spring.datasource.url`：连接 `localhost:3306/flowable_demo`。
2. 用户名密码：`root/root123`。
3. `flowable.database-schema-update: true`：启动时自动建表。
4. 端口：`8081`（避免和你机器上已有 `8080` 冲突）。

### 4.3 启动层：`AiFlowableApplication`

文件：[AiFlowableApplication.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/AiFlowableApplication.java)

1. `@SpringBootApplication`：Spring Boot 自动配置入口。
2. `SpringApplication.run(...)`：启动容器，触发 DataSource、Flowable 引擎初始化。
3. 第一遍看不需要关心全部自动配置细节，只要知道它会触发引擎启动即可。

### 4.4 接口层：`PingController`

文件：[PingController.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/web/PingController.java)

1. `@RestController` + `@RequestMapping("/api")`：定义接口前缀。
2. `GET /api/ping` 返回 `pong`：用于验证服务活着、Web 层可达。
3. 这是最小探活接口，后续第 2 天会替换为流程相关接口。

## 5. 系统执行流程（你要理解的主链路）

1. 运行 `mvn spring-boot:run`。
2. Spring Boot 启动，读取 `application.yml`。
3. 创建 `DataSource`，连接 MySQL（`flowable_demo`）。
4. Flowable 自动配置生效，创建 `ProcessEngine`。
5. 若数据库中无表，按 MySQL 脚本创建 `ACT_*` 等表。
6. Tomcat 监听 `8081`，接口 `GET /api/ping` 可访问。

### 系统执行流程图

```mermaid
flowchart TD
    A[运行 mvn spring-boot:run] --> B[Spring Boot 启动]
    B --> C[读取 application.yml]
    C --> D[创建 DataSource 连接 MySQL]
    D --> E[Flowable 自动配置生效]
    E --> F[创建 ProcessEngine]
    F --> G{ACT_* 表是否存在?}
    G -- 否 --> H[自动建表/更新表结构]
    G -- 是 --> I[继续启动]
    H --> I
    I --> J[Tomcat 监听 8081]
    J --> K[GET /api/ping 返回 pong]
```
![img.png](img.png)

## 6. 今天你应该能独立做的检查

1. 检查 MySQL 容器是否启动：`docker ps | grep mysql-bao`
2. 启动应用：`mvn spring-boot:run`
3. 调用探活：`curl http://127.0.0.1:8081/api/ping`
4. 登录 MySQL 看表是否存在（至少有一批 `ACT_*` 表）。

## 7. 常见问题与定位

1. 启动报端口占用：修改 `server.port`。
2. 启动报数据库连接失败：先确认 `mysql-bao` 是否运行、账号密码是否一致。
3. 启动慢或第一次下载依赖慢：Maven 首次拉包是正常现象。
4. 看不懂 Flowable 日志：先抓关键词 `ProcessEngine default created` 和 `ACT_*` 建表日志。

## 8. 今日结论

1. 你已经完成了 Flowable 学习里最关键的第零门槛：可运行、可连库、可初始化。
2. 现在的工程已经具备进入第 2 天任务的基础（部署第一个 BPMN 并启动流程实例）。
