# Day 7 演示与差距清单

日期：2026-02-25

## 1. 可复制 `curl` 脚本（全质粒 + PCR 各跑一遍）

前置条件：
1. MySQL 容器已启动（`mysql-bao`）
2. 应用已启动（`mvn spring-boot:run`，端口 `8081`）
3. 本机有 `jq`

### 1.1 全质粒链路（`WHOLE_PLASMID + WHOLE_PLASMID_FULL`）

```bash
set -euo pipefail

BASE_URL="http://127.0.0.1:8081"
OP="demo-op-whole"

echo "== 创建全质粒 case =="
CREATE_RESP=$(curl -sS -X POST "$BASE_URL/api/sequencing/cases" \
  -H 'Content-Type: application/json' \
  -d '{
    "processCode":"WHOLE_PLASMID",
    "sampleTypeCode":"WHOLE_PLASMID_FULL",
    "operatorId":"'"$OP"'",
    "bizRef":"POC-WHOLE-001"
  }')
echo "$CREATE_RESP" | jq
CASE_ID=$(echo "$CREATE_RESP" | jq -r '.caseId')

echo "== 当前任务 =="
curl -sS "$BASE_URL/api/sequencing/cases/$CASE_ID/tasks/current" | jq

echo "== 提交 SHAKE_CULTURE =="
curl -sS -X POST "$BASE_URL/api/sequencing/cases/$CASE_ID/nodes/SHAKE_CULTURE/submit" \
  -H 'Content-Type: application/json' \
  -d '{
    "operatorId":"'"$OP"'",
    "fields":{
      "plate48_no":"P48-01",
      "plate48_well_no":"A01",
      "shake_start_time":"2026-02-25T00:00:00Z",
      "shake_end_time":"2026-02-25T02:00:00Z"
    }
  }' | jq

echo "== 提交 NUCLEIC_ACID_EXTRACTION =="
curl -sS -X POST "$BASE_URL/api/sequencing/cases/$CASE_ID/nodes/NUCLEIC_ACID_EXTRACTION/submit" \
  -H 'Content-Type: application/json' \
  -d '{
    "operatorId":"'"$OP"'",
    "fields":{
      "plate96_no":"P96-01",
      "plate96_well_no":"B02"
    }
  }' | jq

echo "== 提交 SAMPLE_PRETREATMENT =="
curl -sS -X POST "$BASE_URL/api/sequencing/cases/$CASE_ID/nodes/SAMPLE_PRETREATMENT/submit" \
  -H 'Content-Type: application/json' \
  -d '{
    "operatorId":"'"$OP"'",
    "fields":{
      "nucleic_acid_concentration":12.6,
      "supplement_ddh2o":4.5
    }
  }' | jq

echo "== 提交 LIBRARY_PREPARATION =="
curl -sS -X POST "$BASE_URL/api/sequencing/cases/$CASE_ID/nodes/LIBRARY_PREPARATION/submit" \
  -H 'Content-Type: application/json' \
  -d '{
    "operatorId":"'"$OP"'",
    "fields":{
      "barcode":"BC01",
      "end_repair_product_concentration":8.2,
      "sequencing_library_concentration":6.3,
      "sequencing_library_volume":10.0
    }
  }' | jq

echo "== 提交 ON_MACHINE_SEQUENCING（完结） =="
curl -sS -X POST "$BASE_URL/api/sequencing/cases/$CASE_ID/nodes/ON_MACHINE_SEQUENCING/submit" \
  -H 'Content-Type: application/json' \
  -d '{
    "operatorId":"'"$OP"'",
    "fields":{}
  }' | jq

echo "== 查看 case 状态（应为 COMPLETED） =="
curl -sS "$BASE_URL/api/sequencing/cases/$CASE_ID" | jq '{caseId, status, outcome, currentNodeCode}'

echo "== 查看 timeline（应有 5 节点，均 COMPLETED） =="
curl -sS "$BASE_URL/api/sequencing/cases/$CASE_ID/timeline" | jq
```

### 1.2 PCR 链路（`PCR_PRODUCT + PCR_RAW`）

```bash
set -euo pipefail

BASE_URL="http://127.0.0.1:8081"
OP="demo-op-pcr"

echo "== 创建 PCR case =="
CREATE_RESP=$(curl -sS -X POST "$BASE_URL/api/sequencing/cases" \
  -H 'Content-Type: application/json' \
  -d '{
    "processCode":"PCR_PRODUCT",
    "sampleTypeCode":"PCR_RAW",
    "operatorId":"'"$OP"'",
    "bizRef":"POC-PCR-001"
  }')
echo "$CREATE_RESP" | jq
CASE_ID=$(echo "$CREATE_RESP" | jq -r '.caseId')

echo "== 提交 SAMPLE_PRETREATMENT（无额外字段） =="
curl -sS -X POST "$BASE_URL/api/sequencing/cases/$CASE_ID/nodes/SAMPLE_PRETREATMENT/submit" \
  -H 'Content-Type: application/json' \
  -d '{
    "operatorId":"'"$OP"'",
    "fields":{}
  }' | jq

echo "== 提交 LIBRARY_PREPARATION（触发公式计算） =="
curl -sS -X POST "$BASE_URL/api/sequencing/cases/$CASE_ID/nodes/LIBRARY_PREPARATION/submit" \
  -H 'Content-Type: application/json' \
  -d '{
    "operatorId":"'"$OP"'",
    "fields":{
      "pooling_product_concentration":21.0,
      "post_digestion_concentration":33.0
    }
  }' | jq

echo "== 提交 SEQUENCING_COMPLEX_PREP_PURIFICATION =="
curl -sS -X POST "$BASE_URL/api/sequencing/cases/$CASE_ID/nodes/SEQUENCING_COMPLEX_PREP_PURIFICATION/submit" \
  -H 'Content-Type: application/json' \
  -d '{
    "operatorId":"'"$OP"'",
    "fields":{
      "complex_input_volume":3.5
    }
  }' | jq

echo "== 提交 ON_MACHINE_SEQUENCING（完结） =="
curl -sS -X POST "$BASE_URL/api/sequencing/cases/$CASE_ID/nodes/ON_MACHINE_SEQUENCING/submit" \
  -H 'Content-Type: application/json' \
  -d '{
    "operatorId":"'"$OP"'",
    "fields":{}
  }' | jq

echo "== 查看 LIBRARY_PREPARATION 表单（computedData 应含 library_molar_concentration） =="
curl -sS "$BASE_URL/api/sequencing/cases/$CASE_ID/nodes/LIBRARY_PREPARATION/form" | jq

echo "== 查看 case 状态（应为 COMPLETED） =="
curl -sS "$BASE_URL/api/sequencing/cases/$CASE_ID" | jq '{caseId, status, outcome, currentNodeCode}'

echo "== 查看 timeline（应有 4 节点，均 COMPLETED） =="
curl -sS "$BASE_URL/api/sequencing/cases/$CASE_ID/timeline" | jq
```

## 2. 对照 `原始需求描述.md` 的“已实现/未实现”差距清单

对照基准：`docs/原始需求描述.md`

### 2.1 已实现

1. 双主流程已落地：`WHOLE_PLASMID`、`PCR_PRODUCT`。
2. 全质粒三条分支已覆盖：
   - `WHOLE_PLASMID_FULL`（5 节点）
   - `WHOLE_PLASMID_DIRECT_BROTH`（跳过摇菌）
   - `WHOLE_PLASMID_PLASMID_DNA`（跳过摇菌、核酸提取）
3. PCR 两条分支已覆盖：
   - `PCR_RAW`（4 节点）
   - `PCR_PURIFIED`（跳过样本前处理）
4. 各节点字段模板已按文档入库并按节点动态校验。
5. “文库摩尔浓度”已支持公式计算并写入 `computed_data_json`。
6. 上机测序节点、PCR 样本前处理节点均支持“无额外字段”提交。

### 2.2 未实现（严格按文档功能项）

1. 无硬缺失项（原始文档中的流程分支与字段需求均已覆盖到 POC）。

### 2.3 当前实现与文档的非阻塞偏差

1. 命名层偏差：文档使用中文流程名/节点名，POC 用英文 `code + name`（语义一致）。
2. 文档“平板样本/沉菌、菌液样本”在 POC 合并为一个样本类型编码 `WHOLE_PLASMID_FULL`（业务路径一致，配置粒度更粗）。
3. PCR 公式实现中新增可选字段 `amplicon_length_bp`（默认 `1000`），属于 POC 扩展参数。

## 3. 第 7 天 POC 演示流程（从创建到完结）

### 3.1 演示目标

1. 证明配置驱动流程可运行（无需前端）。
2. 证明节点字段校验生效。
3. 证明 PCR 公式字段可计算并落库。

### 3.2 演示步骤（建议 15-20 分钟）

1. 启动依赖：
   - `docker ps --filter name=^mysql-bao$`
   - `mvn spring-boot:run`
2. 运行“全质粒链路脚本”。
3. 观察输出要点：
   - `status=COMPLETED`
   - timeline 共 5 个节点且状态完成
4. 运行“PCR 链路脚本”。
5. 观察输出要点：
   - `status=COMPLETED`
   - timeline 共 4 个节点且状态完成
   - `/nodes/LIBRARY_PREPARATION/form` 的 `computedData.library_molar_concentration` 有值（示例为 `50`）
6. 验证数据库（可选）：
   - `seq_case_instance` 有两条新 case
   - `seq_node_instance` 节点状态已完成
   - `seq_node_form_data` 有节点提交记录，PCR 文库构建记录包含计算字段

### 3.3 演示讲解主线

1. 先讲“配置在库里”（process/sampleType/node/field/formula 五类模板）。
2. 再讲“执行在 Flowable”（单 BPMN，循环 user task + advance）。
3. 最后讲“业务留痕可审计”（case/node/form 三张运行表 + timeline/form 查询接口）。
