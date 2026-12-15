package com.clinic.appointment.sse;

import com.clinic.appointment.support.ApiResult;
import com.clinic.appointment.support.ClinicTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * SSE 不能带自定义请求头，鉴权走查询参数 access_token。
 */
@DisplayName("SSE 订阅鉴权")
class SseSubscriptionTest extends ClinicTestSupport {

    @Test
    @DisplayName("无 token 或错误 token 订阅被拒，正确 token 能收到事件")
    void 无token或错误token订阅被拒正确token能收到事件() throws Exception {
        ApiResult noToken = get("/api/patient/stream", null);
        assertEquals(401, noToken.httpStatus());
        assertEquals(401, noToken.code());
        assertEquals("未登录或登录已过期", noToken.message());

        ApiResult badToken = get("/api/patient/stream?access_token=not-a-real-token", null);
        assertEquals(401, badToken.httpStatus());
        assertEquals(401, badToken.code());
        assertEquals("未登录或登录已过期", badToken.message());

        ApiResult blank = get("/api/doctor/stream?access_token=", null);
        assertEquals(401, blank.httpStatus());
        assertEquals("未登录或登录已过期", blank.message());

        String patient = login("patient_wang", "patient123");
        String doctor = login("doctor_zhang", "doctor123");
        ApiResult wrongRole = get("/api/doctor/stream?access_token=" + patient, null);
        assertEquals(403, wrongRole.httpStatus());
        assertEquals(403, wrongRole.code());
        assertEquals("没有权限", wrongRole.message());

        断言能收到Ping("/api/patient/stream", patient);
        断言能收到Ping("/api/doctor/stream", doctor);
    }

    private void 断言能收到Ping(String path, String token) throws Exception {
        MvcResult result = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path)
                        .param("access_token", token)
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(body.contains("ping"), path + " 连上后应收到 ping 事件，实际：" + body);
    }
}
