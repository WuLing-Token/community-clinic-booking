package com.clinic.appointment.schedule;

import com.clinic.appointment.support.ApiResult;
import com.clinic.appointment.support.ClinicTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 单独由 surefire 以 {@code -Duser.timezone=UTC} 拉起。
 * 类加载时记下 JVM 时区，随后应用启动应把业务时区改成上海，种子时段仍是 08:00–11:30。
 */
@DisplayName("UTC 宿主机下的种子时段")
class SeedTimeZoneUtcTest extends ClinicTestSupport {

    private static final String JVM_ZONE_AT_LOAD = TimeZone.getDefault().getID();

    /** 测试时钟固定在这一天的 08:00（周三）。张伟当天上午有种子模板。 */
    private static final LocalDate 当天 = LocalDate.of(2026, 12, 16);

    @Test
    @DisplayName("JVM 默认 UTC 时，种子模板和当天号源不提前 8 小时")
    void 种子模板和当天号源不提前() throws Exception {
        assertTrue(TimeZone.getTimeZone(JVM_ZONE_AT_LOAD).getRawOffset() == 0,
                "这个用例必须在零时区 JVM 里跑，实际是 " + JVM_ZONE_AT_LOAD);

        String admin = login("admin", "admin123");
        ApiResult templates = get("/api/admin/templates", admin);
        assertEquals(0, templates.code(), templates.message());
        JsonNode tuesday = null;
        long doctorId = -1;
        for (JsonNode item : templates.data()) {
            if ("张伟".equals(item.path("doctorName").asText())
                    && item.path("weekday").asInt() == 2
                    && "AM".equals(item.path("period").asText())) {
                tuesday = item;
                doctorId = item.path("doctorId").asLong();
            }
        }
        assertNotNull(tuesday, templates.data().toString());
        assertEquals("08:00:00", tuesday.path("startTime").asText());
        assertEquals("11:30:00", tuesday.path("endTime").asText());

        ApiResult generated = post("/api/admin/schedules/generate", admin, java.util.Map.of(
                "doctorIds", java.util.List.of(doctorId),
                "startDate", 当天.toString(),
                "endDate", 当天.toString(),
                "publish", true));
        assertEquals(0, generated.code(), generated.message());

        ApiResult schedules = get("/api/admin/schedules?from=" + 当天 + "&to=" + 当天 + "&doctorId=" + doctorId, admin);
        assertEquals(0, schedules.code(), schedules.message());
        JsonNode morning = null;
        for (JsonNode item : schedules.data()) {
            if ("AM".equals(item.path("period").asText())) {
                morning = item;
                break;
            }
        }
        assertNotNull(morning, schedules.data().toString());
        JsonNode first = morning.path("slots").get(0);
        assertNotNull(first);
        assertEquals(LocalTime.of(8, 0), LocalTime.parse(first.path("startTime").asText()));
        assertEquals(LocalTime.of(8, 30), LocalTime.parse(first.path("endTime").asText()));
        assertFalse(first.path("expired").asBoolean(), "08:00 的号在当天 08:00 不应因时区偏移被判过期");
    }
}
