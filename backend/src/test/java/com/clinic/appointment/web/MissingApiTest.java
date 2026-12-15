package com.clinic.appointment.web;

import com.clinic.appointment.support.ClinicSpringTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MissingApiTest extends ClinicSpringTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void unknownPathReturns404AfterLogin() throws Exception {
        String token = token("patient_wang", "patient123");

        JsonNode missing = read(mockMvc.perform(get("/api/catalog/departments/missing")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andReturn());
        assertEquals(404, missing.get("code").asInt());
        assertEquals("接口不存在", missing.get("message").asText());

        JsonNode catalog = read(mockMvc.perform(get("/api/catalog/departments")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(0, catalog.get("code").asInt());
        assertTrue(catalog.get("data").isArray());
    }

    private String token(String username, String password) throws Exception {
        JsonNode body = read(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn());
        return body.get("data").get("token").asText();
    }

    private JsonNode read(org.springframework.test.web.servlet.MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
