package com.clinic.appointment.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * H2 集成测试基座。每个用例开始前把时钟拨回固定起点。
 */
@SpringBootTest(properties = "clinic.scheduling.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles({"h2", "test"})
@Import(TestClockConfiguration.class)
public class ClinicTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected ApplicationContext applicationContext;

    @Autowired
    protected MutableClock clock;

    protected ClinicFixtures fixtures;
    protected ScheduledJobs jobs;

    @BeforeEach
    void 准备夹具() {
        clock.set(TestClockConfiguration.START);
        fixtures = ClinicFixtures.from(applicationContext);
        jobs = new ScheduledJobs(applicationContext);
    }

    protected String login(String username, String password) throws Exception {
        ApiResult result = post("/api/auth/login", null, Map.of("username", username, "password", password));
        assertEquals(200, result.httpStatus(), result.message());
        assertEquals(0, result.code(), result.message());
        return result.data().get("token").asText();
    }

    protected ApiResult get(String path, String token) throws Exception {
        return exchange(HttpMethod.GET, path, token, null);
    }

    protected ApiResult post(String path, String token, Object body) throws Exception {
        return exchange(HttpMethod.POST, path, token, body);
    }

    protected ApiResult exchange(HttpMethod method, String path, String token, Object body) throws Exception {
        MockHttpServletRequestBuilder builder = switch (method.name()) {
            case "POST" -> org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path);
            case "PUT" -> put(path);
            case "DELETE" -> delete(path);
            default -> org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path);
        };
        builder.accept(MediaType.APPLICATION_JSON);
        if (token != null) {
            builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        MvcResult result = mockMvc.perform(builder).andReturn();
        String text = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ApiResult.parse(result.getResponse().getStatus(), text, objectMapper);
    }
}
