# Day 07 学习总结（2小时+）

日期：2026-02-25  
主题：测序流程后端 POC 落地（可配置 + 可执行 + 可验证）

## 1. 今日目标

1. 实现双主流程（全质粒测序、PCR产物测序）后端 POC。
2. 流程配置与字段模板全部落库，可按项目+样本类型动态驱动流程。
3. 不依赖前端，通过 REST 接口完成端到端流转与验证。

## 2. 今日交付（代码）

1. 新增通用流程 BPMN：  
[sequencing-poc.bpmn20.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/processes/sequencing-poc.bpmn20.xml)
2. 新增迁移脚本（schema + seed）：  
[V7_1__sequencing_schema.sql](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/db/migration/V7_1__sequencing_schema.sql)  
[V7_2__sequencing_seed.sql](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/db/migration/V7_2__sequencing_seed.sql)
3. 新增配置服务：  
[SequencingConfigService.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/sequencing/service/SequencingConfigService.java)
4. 新增校验与公式服务：  
[NodeFormValidationService.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/sequencing/service/NodeFormValidationService.java)  
[FormulaEngineService.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/sequencing/service/FormulaEngineService.java)
5. 新增流程业务服务：  
[SequencingCaseService.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/sequencing/service/SequencingCaseService.java)
6. 新增流程委托与监听：  
[InitSequencingCaseDelegate.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/sequencing/flowable/InitSequencingCaseDelegate.java)  
[AdvanceNodeDelegate.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/sequencing/flowable/AdvanceNodeDelegate.java)  
[NodeTaskCreateListener.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/sequencing/flowable/NodeTaskCreateListener.java)
7. 新增 REST 控制器：  
[SequencingProcessController.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/java/com/example/aiflowable/sequencing/controller/SequencingProcessController.java)
8. 新增接口级集成测试：  
[SequencingProcessRestApiIntegrationTest.java](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/test/java/com/example/aiflowable/sequencing/SequencingProcessRestApiIntegrationTest.java)
9. 依赖与配置更新：  
[pom.xml](/Users/bao/Documents/project/personal/arkone/ai-flowable/pom.xml)  
[application.yml](/Users/bao/Documents/project/personal/arkone/ai-flowable/src/main/resources/application.yml)

## 3. 今日关键知识点

1. 一个通用 BPMN + 数据库模板就能覆盖多主流程、多分支样本类型。
2. 业务节点顺序不写死在代码里，由 `seq_node_template.node_order` 驱动。
3. 节点字段动态定义与校验来自 `seq_node_field_template`。
4. 计算字段（如 `library_molar_concentration`）可通过公式服务统一计算，不要求调用方输入。
5. 流程节点数据独立落库（`seq_node_form_data`）更利于审计和报表。

## 4. 现有 API 清单（POC）

1. `GET /api/sequencing/config/processes`
2. `GET /api/sequencing/config/processes/{processCode}/sample-types/{sampleTypeCode}/nodes`
3. `POST /api/sequencing/cases`
4. `GET /api/sequencing/cases/{caseId}`
5. `GET /api/sequencing/cases/{caseId}/timeline`
6. `GET /api/sequencing/cases/{caseId}/tasks/current`
7. `POST /api/sequencing/cases/{caseId}/nodes/{nodeCode}/submit`
8. `GET /api/sequencing/cases/{caseId}/nodes/{nodeCode}/form`

## 5. 今日自测结果（先测后文档）

执行命令：

```bash
mvn test
```

结果：通过（`Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`）。

包含：
1. Day7 场景 A-E 正向流程
2. 必填缺失 / 错节点提交 / 重复提交 负例
3. Day2-Day6 历史测试全通过（无回归）

## 6. POC 当前边界

1. 无前端，仅 REST 驱动。
2. `operatorId` 由请求传入，不接登录鉴权。
3. 不支持回退/撤回/并行节点。
4. 公式为占位版 `PCR_LIBRARY_MOLAR_V1`，可后续替换。

## 7. 补充材料

1. 可复制 `curl` 脚本（全质粒 + PCR）、
2. 原始需求对照差距清单、
3. 第7天 POC 演示流程、
4. Flowable 库表结构与 Day1~Day7 查数地图：

[day-07-演示与差距清单.md](/Users/bao/Documents/project/personal/arkone/ai-flowable/docs/day-07-演示与差距清单.md)
[flowable-库表结构与7天查数地图.md](/Users/bao/Documents/project/personal/arkone/ai-flowable/docs/flowable-库表结构与7天查数地图.md)
