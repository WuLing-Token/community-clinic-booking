package com.clinic.appointment.booking;

import com.clinic.appointment.domain.ClinicSchedule;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.support.ApiResult;
import com.clinic.appointment.support.ClinicFixtures;
import com.clinic.appointment.support.ClinicFixtures.DoctorAccount;
import com.clinic.appointment.support.ClinicFixtures.PatientAccount;
import com.clinic.appointment.support.ClinicTestSupport;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 改约。预约成功后仍是待支付并已占号，改约接口尚未在 main 上。
 */
@DisplayName("改约")
class RescheduleTest extends ClinicTestSupport {

    private static final LocalDate 出诊日 = LocalDate.of(2027, 1, 12);

    @Test
    @Disabled("等待后端实现：POST /api/patient/appointments/{id}/reschedule 释放旧号源并占用新号源")
    @DisplayName("改约后旧号源回补、新号源扣减")
    void 改约后旧号源回补新号源扣减() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("mv"));
        ClinicSchedule schedule = fixtures.schedule(doctor, 出诊日, "AM",
                LocalTime.of(8, 0), LocalTime.of(9, 0), "PUBLISHED");
        ClinicSlot oldSlot = fixtures.slot(schedule, 1, LocalTime.of(8, 0), LocalTime.of(8, 30), 1, 0);
        ClinicSlot newSlot = fixtures.slot(schedule, 2, LocalTime.of(8, 30), LocalTime.of(9, 0), 1, 0);
        PatientAccount patient = fixtures.newPatient(ClinicFixtures.uid("mv"), "改约人", false);
        String token = fixtures.token(patient.user());
        long id = 预约(token, patient.visitor().getId(), oldSlot.getId());
        assertEquals("UNPAID", 详情(token, id).get("status").asText());
        assertEquals(1, fixtures.reloadSlot(oldSlot.getId()).getBookedCount());

        ApiResult moved = post("/api/patient/appointments/" + id + "/reschedule", token, Map.of("slotId", newSlot.getId()));
        assertEquals(0, moved.code(), moved.message());
        assertEquals(newSlot.getId().longValue(), moved.data().get("slotId").asLong());
        assertEquals("UNPAID", moved.data().get("status").asText());
        assertEquals("08:30:00", moved.data().get("visitTime").asText());
        assertEquals(0, fixtures.reloadSlot(oldSlot.getId()).getBookedCount());
        assertEquals(1, fixtures.reloadSlot(newSlot.getId()).getBookedCount());
        assertEquals(1, fixtures.appointmentsOfSchedule(schedule.getId()).size());
    }

    @Test
    @Disabled("等待后端实现：目标号源已满时改约失败，原号源和原挂号单保持不变")
    @DisplayName("号源已满时改约失败，旧号不丢")
    void 号源已满时改约失败且旧号不丢() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("full"));
        ClinicSchedule schedule = fixtures.schedule(doctor, 出诊日, "PM",
                LocalTime.of(14, 0), LocalTime.of(15, 0), "PUBLISHED");
        ClinicSlot oldSlot = fixtures.slot(schedule, 1, LocalTime.of(14, 0), LocalTime.of(14, 30), 1, 0);
        ClinicSlot fullSlot = fixtures.slot(schedule, 2, LocalTime.of(14, 30), LocalTime.of(15, 0), 1, 0);
        PatientAccount mover = fixtures.newPatient(ClinicFixtures.uid("mv2"), "想改约", false);
        PatientAccount holder = fixtures.newPatient(ClinicFixtures.uid("hd"), "已占满", false);
        String moverToken = fixtures.token(mover.user());
        long staying = 预约(moverToken, mover.visitor().getId(), oldSlot.getId());
        long taken = 预约(fixtures.token(holder.user()), holder.visitor().getId(), fullSlot.getId());
        assertEquals(1, fixtures.reloadSlot(fullSlot.getId()).getBookedCount());

        ApiResult denied = post("/api/patient/appointments/" + staying + "/reschedule", moverToken,
                Map.of("slotId", fullSlot.getId()));
        assertEquals(400, denied.httpStatus());
        assertEquals(400, denied.code());
        assertEquals("号源已满", denied.message());
        assertEquals(oldSlot.getId().longValue(), 详情(moverToken, staying).get("slotId").asLong());
        assertEquals("UNPAID", 详情(moverToken, staying).get("status").asText());
        assertEquals(1, fixtures.reloadSlot(oldSlot.getId()).getBookedCount());
        assertEquals(1, fixtures.reloadSlot(fullSlot.getId()).getBookedCount());
        assertEquals(taken, 详情(fixtures.token(holder.user()), taken).get("id").asLong());
    }

    private long 预约(String token, long visitorId, long slotId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("slotId", slotId);
        body.put("visitorId", visitorId);
        body.put("symptomText", "改约");
        body.put("tags", List.of());
        ApiResult created = post("/api/patient/appointments", token, body);
        assertEquals(0, created.code(), created.message());
        assertEquals("UNPAID", created.data().get("status").asText());
        return created.data().get("id").asLong();
    }

    private com.fasterxml.jackson.databind.JsonNode 详情(String token, long id) throws Exception {
        ApiResult result = get("/api/patient/appointments/" + id, token);
        assertEquals(0, result.code(), result.message());
        return result.data();
    }
}
