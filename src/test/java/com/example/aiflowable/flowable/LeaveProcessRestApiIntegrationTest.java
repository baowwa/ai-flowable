package com.example.aiflowable.flowable;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Iterator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class LeaveProcessRestApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldCompleteApprovedFlowViaRestApi() throws Exception {
        MvcResult definitionsResult = mockMvc.perform(get("/api/process/leave/definitions"))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode definitions = objectMapper.readTree(definitionsResult.getResponse().getContentAsString());
        assertTrue(definitions.isArray(), "Definitions should be an array");
        assertFalse(definitions.isEmpty(), "Definitions should not be empty");
        assertEquals("leaveApprovalProcess", definitions.get(0).get("key").asText());

        MvcResult startResult = mockMvc.perform(
                post("/api/process/leave/start")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"employee":"bao","days":2}
                        """)
            )
            .andExpect(status().isOk())
            .andReturn();
        JsonNode startResponse = objectMapper.readTree(startResult.getResponse().getContentAsString());
        String processInstanceId = startResponse.get("processInstanceId").asText();
        assertNotNull(processInstanceId);
        assertFalse(processInstanceId.isBlank());

        MvcResult tasksResult = mockMvc.perform(get("/api/process/leave/tasks").param("assignee", "manager"))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode tasks = objectMapper.readTree(tasksResult.getResponse().getContentAsString());
        assertTrue(tasks.isArray(), "Tasks should be an array");
        String taskId = findTaskIdByProcessInstanceId(tasks, processInstanceId);
        assertNotNull(taskId, "Task should be found for process instance");

        mockMvc.perform(
                post("/api/process/leave/tasks/{taskId}/complete", taskId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"variables":{"approved":true}}
                        """)
            )
            .andExpect(status().isNoContent());

        MvcResult instanceResult = mockMvc.perform(get("/api/process/leave/instances/{id}", processInstanceId))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode instance = objectMapper.readTree(instanceResult.getResponse().getContentAsString());
        assertEquals("COMPLETED", instance.get("status").asText());
        assertEquals("APPROVED", instance.get("outcome").asText());

        MvcResult variablesResult = mockMvc.perform(get("/api/process/leave/instances/{id}/variables", processInstanceId))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode variables = objectMapper.readTree(variablesResult.getResponse().getContentAsString()).get("variables");
        assertEquals("SENT", variables.get("approvalNotification").asText());
        assertTrue(variables.get("managerApprovalTaskCreated").asBoolean());
        assertTrue(variables.get("managerApprovalTaskCompleted").asBoolean());
    }

    @Test
    void shouldCompleteRejectedFlowViaRestApi() throws Exception {
        MvcResult startResult = mockMvc.perform(
                post("/api/process/leave/start")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"employee":"bao","days":1}
                        """)
            )
            .andExpect(status().isOk())
            .andReturn();
        JsonNode startResponse = objectMapper.readTree(startResult.getResponse().getContentAsString());
        String processInstanceId = startResponse.get("processInstanceId").asText();

        MvcResult tasksResult = mockMvc.perform(get("/api/process/leave/tasks").param("assignee", "manager"))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode tasks = objectMapper.readTree(tasksResult.getResponse().getContentAsString());
        String taskId = findTaskIdByProcessInstanceId(tasks, processInstanceId);
        assertNotNull(taskId, "Task should be found for process instance");

        mockMvc.perform(
                post("/api/process/leave/tasks/{taskId}/complete", taskId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"variables":{"approved":false}}
                        """)
            )
            .andExpect(status().isNoContent());

        MvcResult instanceResult = mockMvc.perform(get("/api/process/leave/instances/{id}", processInstanceId))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode instance = objectMapper.readTree(instanceResult.getResponse().getContentAsString());
        assertEquals("COMPLETED", instance.get("status").asText());
        assertEquals("REJECTED", instance.get("outcome").asText());

        MvcResult variablesResult = mockMvc.perform(get("/api/process/leave/instances/{id}/variables", processInstanceId))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode variables = objectMapper.readTree(variablesResult.getResponse().getContentAsString()).get("variables");
        assertTrue(variables.get("managerApprovalTaskCreated").asBoolean());
        assertTrue(variables.get("managerApprovalTaskCompleted").asBoolean());
        assertTrue(variables.get("approvalNotification") == null || variables.get("approvalNotification").isNull());
    }

    private String findTaskIdByProcessInstanceId(JsonNode tasks, String processInstanceId) {
        Iterator<JsonNode> iterator = tasks.elements();
        while (iterator.hasNext()) {
            JsonNode task = iterator.next();
            if (processInstanceId.equals(task.path("processInstanceId").asText())) {
                return task.path("id").asText();
            }
        }
        return null;
    }
}
