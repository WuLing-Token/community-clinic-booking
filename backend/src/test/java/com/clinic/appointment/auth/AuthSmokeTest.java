package com.clinic.appointment.auth;

import com.clinic.appointment.support.ApiResult;
import com.clinic.appointment.support.ClinicTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 冒烟：H2 能把上下文拉起来，三个演示账号能登录拿到 JWT。
 */
@DisplayName("基础冒烟")
class AuthSmokeTest extends ClinicTestSupport {

    @Autowired
    private Environment environment;

    @Test
    @DisplayName("应用上下文在 H2 下能够启动")
    void 应用上下文在H2下能够启动() {
        assertNotNull(applicationContext);
        assertTrue(Arrays.asList(environment.getActiveProfiles()).contains("h2"),
                "当前 profile：" + Arrays.toString(environment.getActiveProfiles()));
        assertEquals("clinic-appointment", environment.getProperty("spring.application.name"));
    }

    @ParameterizedTest(name = "{0} 以 {2} 登录")
    @MethodSource("演示账号")
    @DisplayName("演示账号登录拿到 JWT")
    void 演示账号登录拿到JWT(String username, String password, String role, String realName) throws Exception {
        ApiResult login = post("/api/auth/login", null, Map.of("username", username, "password", password));
        assertEquals(200, login.httpStatus(), login.message());
        assertEquals(0, login.code(), login.message());
        assertEquals("ok", login.message());
        assertEquals(username, login.data().get("username").asText());
        assertEquals(realName, login.data().get("realName").asText());
        assertEquals(role, login.data().get("role").asText());
        String token = login.data().get("token").asText();
        assertFalse(token.isBlank());

        ApiResult me = get("/api/auth/me", token);
        assertEquals(200, me.httpStatus(), me.message());
        assertEquals(0, me.code(), me.message());
        assertEquals(username, me.data().get("username").asText());
        assertEquals(role, me.data().get("role").asText());
        assertEquals(realName, me.data().get("realName").asText());
        assertEquals("ACTIVE", me.data().get("status").asText());
    }

    @Test
    @DisplayName("错误密码与未登录被拒绝")
    void 错误密码与未登录被拒绝() throws Exception {
        ApiResult bad = post("/api/auth/login", null, Map.of("username", "admin", "password", "wrong-pass"));
        assertEquals(400, bad.httpStatus());
        assertEquals(400, bad.code());
        assertEquals("用户名或密码错误", bad.message());

        ApiResult anonymous = get("/api/auth/me", null);
        assertEquals(401, anonymous.httpStatus());
        assertEquals(401, anonymous.code());
    }

    @Test
    @DisplayName("未登录不能看号源，角色不匹配返回 403")
    void 未登录不能看号源角色不匹配返回403() throws Exception {
        ApiResult anonymous = get("/api/catalog/departments", null);
        assertEquals(401, anonymous.httpStatus());
        assertEquals(401, anonymous.code());

        String patient = login("patient_wang", "patient123");
        String doctor = login("doctor_zhang", "doctor123");
        String admin = login("admin", "admin123");

        assertEquals(403, get("/api/admin/departments", patient).httpStatus());
        assertEquals(403, get("/api/doctor/today", patient).httpStatus());
        assertEquals(403, get("/api/patient/visitors", doctor).httpStatus());
        assertEquals(403, get("/api/admin/stats", doctor).httpStatus());
        assertEquals(403, get("/api/patient/visitors", admin).httpStatus());

        // 目录只要登录即可。未实现时不要在这里卡死状态码：当前骨架会把 404 收成 500，接口落地后应为 200。
        int catalog = get("/api/catalog/departments", patient).httpStatus();
        assertNotEquals(401, catalog, "登录后访问目录不应再是未登录");
        assertNotEquals(403, catalog, "患者登录后应能访问号源目录");
    }

    static Stream<Arguments> 演示账号() {
        return Stream.of(
                Arguments.of("admin", "admin123", "ADMIN", "系统管理员"),
                Arguments.of("doctor_zhang", "doctor123", "DOCTOR", "张伟"),
                Arguments.of("patient_wang", "patient123", "PATIENT", "王小明"));
    }
}
