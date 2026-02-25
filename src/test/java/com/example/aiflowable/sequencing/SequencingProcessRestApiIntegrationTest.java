package com.example.aiflowable.sequencing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class SequencingProcessRestApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanBusinessTables() {
        jdbcTemplate.update("DELETE FROM seq_node_form_data");
        jdbcTemplate.update("DELETE FROM seq_node_instance");
        jdbcTemplate.update("DELETE FROM seq_case_instance");
    }

    @Test
    void shouldRunWholePlasmidFullFlow() throws Exception {
        assertConfigEndpointsReady();

        Map<String, Map<String, Object>> payloadByNode = new LinkedHashMap<>();
        payloadByNode.put("SHAKE_CULTURE", Map.of(
            "plate48_no", "P48-01",
            "plate48_well_no", "A01",
            "shake_start_time", "2026-02-25T00:00:00Z",
            "shake_end_time", "2026-02-25T02:00:00Z"
        ));
        payloadByNode.put("NUCLEIC_ACID_EXTRACTION", Map.of(
            "plate96_no", "P96-01",
            "plate96_well_no", "B02"
        ));
        payloadByNode.put("SAMPLE_PRETREATMENT", Map.of(
            "nucleic_acid_concentration", new BigDecimal("12.6"),
            "supplement_ddh2o", new BigDecimal("4.5")
        ));
        payloadByNode.put("LIBRARY_PREPARATION", Map.of(
            "barcode", "BC01",
            "end_repair_product_concentration", new BigDecimal("8.2"),
            "sequencing_library_concentration", new BigDecimal("6.3"),
            "sequencing_library_volume", new BigDecimal("10.0")
        ));
        payloadByNode.put("ON_MACHINE_SEQUENCING", Map.of());

        long caseId = runCaseToCompletion("WHOLE_PLASMID", "WHOLE_PLASMID_FULL", payloadByNode);
        assertCaseCompleted(caseId);

        assertTimelineNodes(caseId, List.of(
            "SHAKE_CULTURE",
            "NUCLEIC_ACID_EXTRACTION",
            "SAMPLE_PRETREATMENT",
            "LIBRARY_PREPARATION",
            "ON_MACHINE_SEQUENCING"
        ));
    }

    @Test
    void shouldRunWholePlasmidDirectBrothFlow() throws Exception {
        Map<String, Map<String, Object>> payloadByNode = new LinkedHashMap<>();
        payloadByNode.put("NUCLEIC_ACID_EXTRACTION", Map.of(
            "plate96_no", "P96-02",
            "plate96_well_no", "C03"
        ));
        payloadByNode.put("SAMPLE_PRETREATMENT", Map.of(
            "nucleic_acid_concentration", new BigDecimal("10.0"),
            "supplement_ddh2o", new BigDecimal("5.0")
        ));
        payloadByNode.put("LIBRARY_PREPARATION", Map.of(
            "barcode", "BC02",
            "end_repair_product_concentration", new BigDecimal("7.1"),
            "sequencing_library_concentration", new BigDecimal("5.2"),
            "sequencing_library_volume", new BigDecimal("9.0")
        ));
        payloadByNode.put("ON_MACHINE_SEQUENCING", Map.of());

        long caseId = runCaseToCompletion("WHOLE_PLASMID", "WHOLE_PLASMID_DIRECT_BROTH", payloadByNode);
        assertCaseCompleted(caseId);
        assertTimelineNodes(caseId, List.of(
            "NUCLEIC_ACID_EXTRACTION",
            "SAMPLE_PRETREATMENT",
            "LIBRARY_PREPARATION",
            "ON_MACHINE_SEQUENCING"
        ));
    }

    @Test
    void shouldRunWholePlasmidDnaFlow() throws Exception {
        Map<String, Map<String, Object>> payloadByNode = new LinkedHashMap<>();
        payloadByNode.put("SAMPLE_PRETREATMENT", Map.of(
            "nucleic_acid_concentration", new BigDecimal("9.8"),
            "supplement_ddh2o", new BigDecimal("2.0")
        ));
        payloadByNode.put("LIBRARY_PREPARATION", Map.of(
            "barcode", "BC03",
            "end_repair_product_concentration", new BigDecimal("7.8"),
            "sequencing_library_concentration", new BigDecimal("4.8"),
            "sequencing_library_volume", new BigDecimal("8.5")
        ));
        payloadByNode.put("ON_MACHINE_SEQUENCING", Map.of());

        long caseId = runCaseToCompletion("WHOLE_PLASMID", "WHOLE_PLASMID_PLASMID_DNA", payloadByNode);
        assertCaseCompleted(caseId);
        assertTimelineNodes(caseId, List.of(
            "SAMPLE_PRETREATMENT",
            "LIBRARY_PREPARATION",
            "ON_MACHINE_SEQUENCING"
        ));
    }

    @Test
    void shouldRunPcrRawFlowAndCalculateFormula() throws Exception {
        Map<String, Map<String, Object>> payloadByNode = new LinkedHashMap<>();
        payloadByNode.put("SAMPLE_PRETREATMENT", Map.of());
        payloadByNode.put("LIBRARY_PREPARATION", Map.of(
            "pooling_product_concentration", new BigDecimal("21.0"),
            "post_digestion_concentration", new BigDecimal("33.0")
        ));
        payloadByNode.put("SEQUENCING_COMPLEX_PREP_PURIFICATION", Map.of(
            "complex_input_volume", new BigDecimal("3.5")
        ));
        payloadByNode.put("ON_MACHINE_SEQUENCING", Map.of());

        long caseId = runCaseToCompletion("PCR_PRODUCT", "PCR_RAW", payloadByNode);
        assertCaseCompleted(caseId);
        assertTimelineNodes(caseId, List.of(
            "SAMPLE_PRETREATMENT",
            "LIBRARY_PREPARATION",
            "SEQUENCING_COMPLEX_PREP_PURIFICATION",
            "ON_MACHINE_SEQUENCING"
        ));

        JsonNode nodeForm = getNodeForm(caseId, "LIBRARY_PREPARATION");
        JsonNode computed = nodeForm.path("computedData");
        assertTrue(computed.has("library_molar_concentration"));
        assertEquals(50.0, computed.path("library_molar_concentration").asDouble(), 0.0001);
    }

    @Test
    void shouldRunPcrPurifiedFlow() throws Exception {
        Map<String, Map<String, Object>> payloadByNode = new LinkedHashMap<>();
        payloadByNode.put("LIBRARY_PREPARATION", Map.of(
            "pooling_product_concentration", new BigDecimal("18.0"),
            "post_digestion_concentration", new BigDecimal("33.0"),
            "amplicon_length_bp", 1000
        ));
        payloadByNode.put("SEQUENCING_COMPLEX_PREP_PURIFICATION", Map.of(
            "complex_input_volume", new BigDecimal("3.2")
        ));
        payloadByNode.put("ON_MACHINE_SEQUENCING", Map.of());

        long caseId = runCaseToCompletion("PCR_PRODUCT", "PCR_PURIFIED", payloadByNode);
        assertCaseCompleted(caseId);
        assertTimelineNodes(caseId, List.of(
            "LIBRARY_PREPARATION",
            "SEQUENCING_COMPLEX_PREP_PURIFICATION",
            "ON_MACHINE_SEQUENCING"
        ));
    }

    @Test
    void shouldRejectInvalidSubmissionScenarios() throws Exception {
        long caseIdForMissingRequired = createCase("WHOLE_PLASMID", "WHOLE_PLASMID_FULL", "op-01");
        mockMvc.perform(
                post("/api/sequencing/cases/{caseId}/nodes/{nodeCode}/submit", caseIdForMissingRequired, "SHAKE_CULTURE")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(toJson(Map.of(
                        "operatorId", "op-01",
                        "fields", Map.of(
                            "plate48_well_no", "A01",
                            "shake_start_time", "2026-02-25T00:00:00Z",
                            "shake_end_time", "2026-02-25T02:00:00Z"
                        )
                    )))
            )
            .andExpect(status().isBadRequest());

        long caseIdForWrongNode = createCase("WHOLE_PLASMID", "WHOLE_PLASMID_FULL", "op-02");
        mockMvc.perform(
                post("/api/sequencing/cases/{caseId}/nodes/{nodeCode}/submit", caseIdForWrongNode, "NUCLEIC_ACID_EXTRACTION")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(toJson(Map.of(
                        "operatorId", "op-02",
                        "fields", Map.of("plate96_no", "P96-99", "plate96_well_no", "A01")
                    )))
            )
            .andExpect(status().isConflict());

        long caseIdForDuplicate = createCase("PCR_PRODUCT", "PCR_PURIFIED", "op-03");
        mockMvc.perform(
                post("/api/sequencing/cases/{caseId}/nodes/{nodeCode}/submit", caseIdForDuplicate, "LIBRARY_PREPARATION")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(toJson(Map.of(
                        "operatorId", "op-03",
                        "fields", Map.of(
                            "pooling_product_concentration", 15.5,
                            "post_digestion_concentration", 33.0
                        )
                    )))
            )
            .andExpect(status().isOk());
        mockMvc.perform(
                post("/api/sequencing/cases/{caseId}/nodes/{nodeCode}/submit", caseIdForDuplicate, "LIBRARY_PREPARATION")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(toJson(Map.of(
                        "operatorId", "op-03",
                        "fields", Map.of(
                            "pooling_product_concentration", 15.5,
                            "post_digestion_concentration", 33.0
                        )
                    )))
            )
            .andExpect(status().isConflict());
    }

    private void assertConfigEndpointsReady() throws Exception {
        MvcResult processResult = mockMvc.perform(get("/api/sequencing/config/processes"))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode processList = objectMapper.readTree(processResult.getResponse().getContentAsString());
        assertTrue(processList.isArray());
        assertFalse(processList.isEmpty());

        MvcResult nodesResult = mockMvc.perform(
                get("/api/sequencing/config/processes/{processCode}/sample-types/{sampleTypeCode}/nodes",
                    "WHOLE_PLASMID",
                    "WHOLE_PLASMID_FULL")
            )
            .andExpect(status().isOk())
            .andReturn();
        JsonNode nodes = objectMapper.readTree(nodesResult.getResponse().getContentAsString());
        assertTrue(nodes.isArray());
        assertFalse(nodes.isEmpty());
    }

    private long runCaseToCompletion(
        String processCode,
        String sampleTypeCode,
        Map<String, Map<String, Object>> payloadByNode
    ) throws Exception {
        long caseId = createCase(processCode, sampleTypeCode, "operator-01");
        for (int i = 0; i < 20; i++) {
            JsonNode currentTask = getCurrentTask(caseId);
            String nodeCode = currentTask.path("nodeCode").asText();
            assertNotNull(nodeCode);
            Map<String, Object> fields = payloadByNode.get(nodeCode);
            if (fields == null) {
                fields = Map.of();
            }
            JsonNode submitResponse = submitNode(caseId, nodeCode, "operator-01", fields);
            if (submitResponse.path("completed").asBoolean(false)) {
                return caseId;
            }
        }
        throw new AssertionError("Case did not complete within expected node iterations");
    }

    private long createCase(String processCode, String sampleTypeCode, String operatorId) throws Exception {
        MvcResult result = mockMvc.perform(
                post("/api/sequencing/cases")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(toJson(Map.of(
                        "processCode", processCode,
                        "sampleTypeCode", sampleTypeCode,
                        "operatorId", operatorId
                    )))
            )
            .andExpect(status().isOk())
            .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("caseId").asLong();
    }

    private JsonNode getCurrentTask(long caseId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/sequencing/cases/{caseId}/tasks/current", caseId))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode submitNode(
        long caseId,
        String nodeCode,
        String operatorId,
        Map<String, Object> fields
    ) throws Exception {
        MvcResult result = mockMvc.perform(
                post("/api/sequencing/cases/{caseId}/nodes/{nodeCode}/submit", caseId, nodeCode)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(toJson(Map.of(
                        "operatorId", operatorId,
                        "fields", fields
                    )))
            )
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode getCase(long caseId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/sequencing/cases/{caseId}", caseId))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode getNodeForm(long caseId, String nodeCode) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/sequencing/cases/{caseId}/nodes/{nodeCode}/form", caseId, nodeCode))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private void assertCaseCompleted(long caseId) throws Exception {
        JsonNode caseDetail = getCase(caseId);
        assertEquals("COMPLETED", caseDetail.path("status").asText());
        assertEquals("COMPLETED", caseDetail.path("outcome").asText());
    }

    private void assertTimelineNodes(long caseId, List<String> expectedNodeCodes) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/sequencing/cases/{caseId}/timeline", caseId))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode timeline = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(expectedNodeCodes.size(), timeline.size());
        for (int i = 0; i < expectedNodeCodes.size(); i++) {
            assertEquals(expectedNodeCodes.get(i), timeline.get(i).path("nodeCode").asText());
            assertEquals("COMPLETED", timeline.get(i).path("status").asText());
        }
    }

    private String toJson(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}
