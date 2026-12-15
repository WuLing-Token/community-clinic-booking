package com.clinic.appointment.visit;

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
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 接口上的状态流转。纯状态机见 {@link VisitStateMachineTest}，这里等预约、签到、叫号、完成接口。
 * 就诊日取注入 Clock 的当天，签到必须按这个「今天」判断。
 */
@DisplayName("就诊状态接口")
class VisitStatusApiTest extends ClinicTestSupport {

    @Test
    @Disabled("等待后端实现：待支付→已预约→候诊中→就诊中→已完成，以及已预约后的取消和爽约")
    @DisplayName("合法流转走到就诊完成，已预约可以取消或标记爽约")
    void 合法流转走到就诊完成并覆盖取消和爽约() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("flow"));
        PatientAccount patient = fixtures.newPatient(ClinicFixtures.uid("flow"), "主路径", false);
        ClinicSchedule schedule = fixtures.schedule(doctor, clock.today(), "AM",
                LocalTime.of(9, 0), LocalTime.of(12, 0), "PUBLISHED");
        ClinicSlot finishSlot = fixtures.slot(schedule, 1, LocalTime.of(9, 0), LocalTime.of(9, 30), 1, 0);
        ClinicSlot cancelSlot = fixtures.slot(schedule, 2, LocalTime.of(10, 0), LocalTime.of(10, 30), 1, 0);
        ClinicSlot noShowSlot = fixtures.slot(schedule, 3, LocalTime.of(11, 0), LocalTime.of(11, 30), 1, 0);
        String patientToken = fixtures.token(patient.user());
        String doctorToken = fixtures.token(doctor.user());

        long finishId = 支付(patientToken, patient, finishSlot.getId());
        long cancelId = 支付(patientToken, patient, cancelSlot.getId());
        long noShowId = 支付(patientToken, patient, noShowSlot.getId());

        ApiResult checkedIn = post("/api/patient/appointments/" + finishId + "/check-in", patientToken, null);
        assertEquals(0, checkedIn.code(), checkedIn.message());
        assertEquals("CHECKED_IN", checkedIn.data().get("status").asText());
        assertEquals("候诊中", checkedIn.data().get("statusLabel").asText());

        ApiResult called = post("/api/doctor/call-next", doctorToken, null);
        assertEquals(0, called.code(), called.message());
        assertEquals(VisitStatus.IN_VISIT, fixtures.reloadAppointment(finishId).getStatus());

        Map<String, Object> complete = new LinkedHashMap<>();
        complete.put("appointmentId", finishId);
        complete.put("diagnosis", "上呼吸道感染");
        ApiResult finished = post("/api/doctor/complete", doctorToken, complete);
        assertEquals(0, finished.code(), finished.message());
        assertEquals("COMPLETED", 状态(patientToken, finishId));
        assertEquals("上呼吸道感染", fixtures.reloadAppointment(finishId).getDiagnosis());
        assertFalse(Boolean.TRUE.equals(fixtures.reloadAppointment(finishId).getPassed()));

        Map<String, Object> reason = new LinkedHashMap<>();
        reason.put("reason", "临时有事");
        ApiResult cancelled = post("/api/patient/appointments/" + cancelId + "/cancel", patientToken, reason);
        assertEquals(0, cancelled.code(), cancelled.message());
        assertEquals("CANCELLED", cancelled.data().get("status").asText());
        assertEquals(0, fixtures.reloadSlot(cancelSlot.getId()).getBookedCount());

        ApiResult noShow = post("/api/doctor/no-show", doctorToken, Map.of("appointmentId", noShowId));
        assertEquals(0, noShow.code(), noShow.message());
        assertEquals("NO_SHOW", 状态(patientToken, noShowId));
        assertTrue(fixtures.hasNoShow(noShowId));
        assertEquals(1, fixtures.reloadSlot(noShowSlot.getId()).getBookedCount(), "爽约不归还号源");
    }

    @Test
    @Disabled("等待后端实现：医生完成接口拒绝「待支付 → 已完成」，错误码 400")
    @DisplayName("待支付不能直接完成")
    void 待支付不能直接完成() throws Exception {
        现场 scene = 现场(VisitStatus.UNPAID, PayStatus.UNPAID);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("appointmentId", scene.appointment().getId());
        body.put("diagnosis", "不应写上");
        ApiResult result = post("/api/doctor/complete", scene.doctorToken(), body);
        拒绝(result, "待支付", "已完成");
        assertEquals(VisitStatus.UNPAID, fixtures.reloadAppointment(scene.appointment().getId()).getStatus());
    }

    @Test
    @Disabled("等待后端实现：签到接口拒绝「已完成 → 候诊中」，错误码 400")
    @DisplayName("已完成不能再签到")
    void 已完成不能再签到() throws Exception {
        现场 scene = 现场(VisitStatus.COMPLETED, PayStatus.PAID);
        ApiResult result = post("/api/patient/appointments/" + scene.appointment().getId() + "/check-in",
                scene.patientToken(), null);
        拒绝(result, "已完成", "候诊中");
        assertEquals(VisitStatus.COMPLETED, fixtures.reloadAppointment(scene.appointment().getId()).getStatus());
    }

    @Test
    @Disabled("等待后端实现：GET /api/doctor/today 在无人就诊时 inVisit 为 null")
    @DisplayName("当日无人就诊时 inVisit 为 null")
    void 当日无人就诊时inVisit为null() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("empty"));
        ApiResult today = get("/api/doctor/today", fixtures.token(doctor.user()));
        assertEquals(0, today.code(), today.message());
        assertEquals(clock.today().toString(), today.data().get("date").asText());
        assertTrue(today.data().get("inVisit") == null || today.data().get("inVisit").isNull(),
                today.data().toString());
        assertEquals(0, today.data().get("waitingCount").asInt());
    }

    @Test
    @Disabled("等待后端实现：支付接口拒绝「已取消 → 已预约」，错误码 400")
    @DisplayName("已取消不能再支付")
    void 已取消不能再支付() throws Exception {
        现场 scene = 现场(VisitStatus.CANCELLED, PayStatus.CLOSED);
        ApiResult result = post("/api/patient/appointments/" + scene.appointment().getId() + "/pay",
                scene.patientToken(), null);
        拒绝(result, "已取消", "已预约");
        assertEquals(VisitStatus.CANCELLED, fixtures.reloadAppointment(scene.appointment().getId()).getStatus());
        assertEquals(PayStatus.CLOSED, fixtures.paymentOf(scene.appointment().getId()).getStatus());
    }

    private long 支付(String token, PatientAccount patient, long slotId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("slotId", slotId);
        body.put("visitorId", patient.visitor().getId());
        body.put("symptomText", "咳嗽");
        body.put("tags", List.of());
        ApiResult created = post("/api/patient/appointments", token, body);
        assertEquals(0, created.code(), created.message());
        long id = created.data().get("id").asLong();
        ApiResult paid = post("/api/patient/appointments/" + id + "/pay", token, null);
        assertEquals(0, paid.code(), paid.message());
        assertEquals("BOOKED", paid.data().get("status").asText());
        return id;
    }

    private String 状态(String token, long id) throws Exception {
        ApiResult result = get("/api/patient/appointments/" + id, token);
        assertEquals(0, result.code(), result.message());
        return result.data().get("status").asText();
    }

    private 现场 现场(VisitStatus status, PayStatus payStatus) {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("bad"));
        PatientAccount patient = fixtures.newPatient(ClinicFixtures.uid("bad"), "非法流转", false);
        SlotBundle bundle = fixtures.openSlot(doctor, clock.today(), "AM",
                LocalTime.of(9, 0), LocalTime.of(9, 30), 1);
        Appointment appointment = fixtures.appointment(patient, bundle, status, payStatus, 1, clock.localDateTime().plusMinutes(10));
        fixtures.payment(appointment, payStatus);
        return new 现场(appointment, fixtures.token(patient.user()), fixtures.token(doctor.user()));
    }

    private static void 拒绝(ApiResult result, String from, String to) {
        assertEquals(400, result.httpStatus(), result.message());
        assertEquals(400, result.code(), result.message());
        assertEquals("不允许的状态变更：" + from + " → " + to, result.message());
    }

    private record 现场(Appointment appointment, String patientToken, String doctorToken) {
    }
}
