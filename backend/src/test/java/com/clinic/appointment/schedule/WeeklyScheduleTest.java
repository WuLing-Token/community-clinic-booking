package com.clinic.appointment.schedule;

import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.ClinicSchedule;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.PayStatus;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.support.ApiResult;
import com.clinic.appointment.support.ClinicFixtures;
import com.clinic.appointment.support.ClinicFixtures.DoctorAccount;
import com.clinic.appointment.support.ClinicFixtures.PatientAccount;
import com.clinic.appointment.support.ClinicFixtures.SlotBundle;
import com.clinic.appointment.support.ClinicTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 周模板批量排班。生成、发布接口尚未实现。
 */
@DisplayName("周模板批量排班")
class WeeklyScheduleTest extends ClinicTestSupport {

    private static final LocalDate 周一 = LocalDate.of(2027, 1, 4);
    private static final LocalDate 周日 = 周一.plusDays(6);

    @Test
    @Disabled("等待后端实现：POST /api/admin/schedules/generate 按周模板切号源")
    @DisplayName("按周模板批量生成：数量、日期与星期对应、容量和时段正确")
    void 按周模板批量生成数量日期和容量正确() throws Exception {
        assertEquals(DayOfWeek.MONDAY, 周一.getDayOfWeek());
        DoctorAccount doctor = 准备医生();
        String admin = login("admin", "admin123");
        ApiResult generated = 生成(admin, doctor, 周一, 周日, true);
        assertEquals(0, generated.code(), generated.message());
        assertEquals(2, generated.data().get("createdSchedules").asInt());
        assertEquals(5, generated.data().get("createdSlots").asInt());
        assertEquals(0, generated.data().get("skipped").asInt());

        JsonNode schedules = 管理端排班(admin, doctor, 周一, 周日);
        assertEquals(2, schedules.size());
        JsonNode monday = 找到(schedules, 周一, "AM");
        JsonNode wednesday = 找到(schedules, 周一.plusDays(2), "PM");
        assertNotNull(monday, schedules.toString());
        assertNotNull(wednesday, schedules.toString());
        assertEquals(周一.toString(), monday.get("workDate").asText());
        assertEquals(周一.plusDays(2).toString(), wednesday.get("workDate").asText());
        assertEquals("上午", monday.get("periodLabel").asText());
        assertEquals("PUBLISHED", monday.get("status").asText());
        assertEquals("下午", wednesday.get("periodLabel").asText());
        断言号源(monday, List.of(
                new 时段(LocalTime.of(8, 0), LocalTime.of(8, 30), 3),
                new 时段(LocalTime.of(8, 30), LocalTime.of(9, 0), 3)));
        断言号源(wednesday, List.of(
                new 时段(LocalTime.of(13, 0), LocalTime.of(13, 30), 5),
                new 时段(LocalTime.of(13, 30), LocalTime.of(14, 0), 5),
                new 时段(LocalTime.of(14, 0), LocalTime.of(14, 30), 5)));
        assertTrue(找到(schedules, 周一, "PM") == null, "停用的周模板不应生成排班");
    }

    @Test
    @Disabled("等待后端实现：同一医生、日期、上下午已存在时再次生成应跳过")
    @DisplayName("重复生成排班幂等，不产生重复号源")
    void 重复生成排班幂等() throws Exception {
        DoctorAccount doctor = 准备医生();
        String admin = login("admin", "admin123");
        ApiResult first = 生成(admin, doctor, 周一, 周日, true);
        assertEquals(2, first.data().get("createdSchedules").asInt());
        ApiResult second = 生成(admin, doctor, 周一, 周日, true);
        assertEquals(0, second.code(), second.message());
        assertEquals(0, second.data().get("createdSchedules").asInt());
        assertEquals(0, second.data().get("createdSlots").asInt());
        assertEquals(2, second.data().get("skipped").asInt());
        assertEquals(2, 管理端排班(admin, doctor, 周一, 周日).size());
    }

    @Test
    @Disabled("等待后端实现：排班发布后患者可见，撤销发布后患者不可见，医生仍能看到未发布排班")
    @DisplayName("发布后患者可见，撤销发布后患者不可见")
    void 发布与撤销发布决定患者是否可见() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("pub"));
        fixtures.template(doctor, 周一.getDayOfWeek().getValue(), "AM",
                LocalTime.of(8, 0), LocalTime.of(9, 0), 30, 2, true);
        String admin = login("admin", "admin123");
        String patient = login("patient_wang", "patient123");
        String doctorToken = fixtures.token(doctor.user());

        ApiResult generated = 生成(admin, doctor, 周一, 周一, false);
        assertEquals(1, generated.data().get("createdSchedules").asInt());
        assertEquals(0, 患者排班(patient, doctor, 周一, 周一).size());

        JsonNode adminView = 管理端排班(admin, doctor, 周一, 周一);
        long scheduleId = adminView.get(0).get("id").asLong();
        assertEquals("UNPUBLISHED", adminView.get(0).get("status").asText());

        ApiResult published = post("/api/admin/schedules/" + scheduleId + "/publish", admin, null);
        assertEquals(0, published.code(), published.message());
        JsonNode visible = 患者排班(patient, doctor, 周一, 周一);
        assertEquals(1, visible.size());
        assertEquals("PUBLISHED", visible.get(0).get("status").asText());
        assertFalse(visible.get(0).get("slots").isEmpty());

        ApiResult unpublished = post("/api/admin/schedules/" + scheduleId + "/unpublish", admin, null);
        assertEquals(0, unpublished.code(), unpublished.message());
        assertEquals(0, 患者排班(patient, doctor, 周一, 周一).size());
        JsonNode doctorView = 医生排班(doctorToken, 周一, 周一);
        assertEquals(1, doctorView.size());
        assertEquals("UNPUBLISHED", doctorView.get(0).get("status").asText());
    }

    @Test
    @Disabled("等待后端实现：排班上仍有待支付、已预约、候诊中或就诊中的号时不能撤销发布")
    @DisplayName("有未完成挂号时不能撤销发布，患者仍能看到该排班")
    void 有未完成挂号时不能撤销发布() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("hold"));
        fixtures.template(doctor, 周一.getDayOfWeek().getValue(), "AM",
                LocalTime.of(8, 0), LocalTime.of(8, 30), 30, 1, true);
        String admin = login("admin", "admin123");
        String patientToken = login("patient_wang", "patient123");
        生成(admin, doctor, 周一, 周一, true);
        JsonNode visible = 患者排班(patientToken, doctor, 周一, 周一);
        assertEquals(1, visible.size());
        long scheduleId = visible.get(0).get("id").asLong();
        long slotId = visible.get(0).get("slots").get(0).get("id").asLong();

        PatientAccount patient = fixtures.newPatient(ClinicFixtures.uid("holdp"), "占号", false);
        ClinicSchedule schedule = fixtures.reloadSchedule(scheduleId);
        ClinicSlot slot = fixtures.reloadSlot(slotId);
        Appointment appointment = fixtures.appointment(patient, new SlotBundle(schedule, slot),
                VisitStatus.UNPAID, PayStatus.UNPAID, 1, clock.localDateTime().plusMinutes(10));
        fixtures.payment(appointment, PayStatus.UNPAID);
        fixtures.fillSeats(slotId, 1);

        ApiResult denied = post("/api/admin/schedules/" + scheduleId + "/unpublish", admin, null);
        assertEquals(400, denied.httpStatus());
        assertEquals(400, denied.code());
        assertFalse(denied.message().isBlank());
        assertEquals("PUBLISHED", fixtures.reloadSchedule(scheduleId).getStatus());
        assertEquals(1, 患者排班(patientToken, doctor, 周一, 周一).size());
    }

    private DoctorAccount 准备医生() {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("tpl"));
        fixtures.template(doctor, DayOfWeek.MONDAY.getValue(), "AM",
                LocalTime.of(8, 0), LocalTime.of(9, 0), 30, 3, true);
        fixtures.template(doctor, DayOfWeek.MONDAY.getValue(), "PM",
                LocalTime.of(14, 0), LocalTime.of(15, 0), 30, 4, false);
        fixtures.template(doctor, DayOfWeek.WEDNESDAY.getValue(), "PM",
                LocalTime.of(13, 0), LocalTime.of(14, 30), 30, 5, true);
        return doctor;
    }

    private ApiResult 生成(String admin, DoctorAccount doctor, LocalDate from, LocalDate to, boolean publish) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("doctorIds", List.of(doctor.doctor().getId()));
        body.put("startDate", from.toString());
        body.put("endDate", to.toString());
        body.put("publish", publish);
        return post("/api/admin/schedules/generate", admin, body);
    }

    private JsonNode 管理端排班(String admin, DoctorAccount doctor, LocalDate from, LocalDate to) throws Exception {
        ApiResult result = get("/api/admin/schedules?from=" + from + "&to=" + to + "&doctorId=" + doctor.doctor().getId(), admin);
        assertEquals(0, result.code(), result.message());
        return result.data();
    }

    private JsonNode 患者排班(String patient, DoctorAccount doctor, LocalDate from, LocalDate to) throws Exception {
        ApiResult result = get("/api/catalog/doctors/" + doctor.doctor().getId() + "/schedules?from=" + from + "&to=" + to, patient);
        assertEquals(0, result.code(), result.message());
        return result.data();
    }

    private JsonNode 医生排班(String doctorToken, LocalDate from, LocalDate to) throws Exception {
        ApiResult result = get("/api/doctor/schedules?from=" + from + "&to=" + to, doctorToken);
        assertEquals(0, result.code(), result.message());
        return result.data();
    }

    private static JsonNode 找到(JsonNode schedules, LocalDate date, String period) {
        for (JsonNode item : schedules) {
            if (date.toString().equals(item.path("workDate").asText()) && period.equals(item.path("period").asText())) {
                return item;
            }
        }
        return null;
    }

    private static void 断言号源(JsonNode schedule, List<时段> expected) {
        DayOfWeek expectedDay = "AM".equals(schedule.get("period").asText()) ? DayOfWeek.MONDAY : DayOfWeek.WEDNESDAY;
        assertEquals(expectedDay, LocalDate.parse(schedule.get("workDate").asText()).getDayOfWeek());
        List<JsonNode> slots = new ArrayList<>();
        schedule.get("slots").forEach(slots::add);
        slots.sort(Comparator.comparing(item -> LocalTime.parse(item.get("startTime").asText())));
        assertEquals(expected.size(), slots.size());
        for (int i = 0; i < expected.size(); i++) {
            时段 want = expected.get(i);
            JsonNode got = slots.get(i);
            assertEquals(want.start(), LocalTime.parse(got.get("startTime").asText()));
            assertEquals(want.end(), LocalTime.parse(got.get("endTime").asText()));
            assertEquals(want.capacity(), got.get("capacity").asInt());
            assertEquals(0, got.get("bookedCount").asInt());
            assertEquals(want.capacity(), got.get("remaining").asInt());
            assertFalse(got.get("expired").asBoolean());
        }
    }

    private record 时段(LocalTime start, LocalTime end, int capacity) {
    }
}
