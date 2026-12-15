package com.clinic.appointment.reminder;

import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.ClinicMessage;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 消息中心。到期提醒直接调用 {@code generateReminders()}，计划时间相对注入的 Clock。
 */
@DisplayName("提醒生成")
class ReminderGenerationTest extends ClinicTestSupport {

    @Test
    @Disabled("等待后端实现：支付成功写 BOOKED，并在就诊前生成 DAY_BEFORE、HOUR_BEFORE；取消时把未发送提醒改为 CANCELLED")
    @DisplayName("预约成功和取消写入消息中心，并生成就诊前一天、前两小时提醒")
    void 预约成功和取消写入消息中心() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("msg"));
        LocalDate visitDate = LocalDate.of(2027, 1, 20);
        SlotBundle bundle = fixtures.openSlot(doctor, visitDate, "AM", LocalTime.of(8, 0), LocalTime.of(8, 30), 2);
        PatientAccount patient = fixtures.newPatient(ClinicFixtures.uid("msg"), "提醒患者", false);
        String token = fixtures.token(patient.user());
        long id = 预约并支付(token, patient.visitor().getId(), bundle.slot().getId());
        LocalDateTime visitStart = LocalDateTime.of(visitDate, LocalTime.of(8, 0));

        ClinicMessage booked = 唯一消息(patient.user().getId(), id, "BOOKED");
        assertEquals("SENT", booked.getStatus());
        assertNotNull(booked.getSentTime());
        ClinicMessage dayBefore = 唯一消息(patient.user().getId(), id, "DAY_BEFORE");
        ClinicMessage hourBefore = 唯一消息(patient.user().getId(), id, "HOUR_BEFORE");
        assertEquals("PENDING", dayBefore.getStatus());
        assertEquals("PENDING", hourBefore.getStatus());
        assertTrue(dayBefore.getPlanTime().isAfter(clock.localDateTime()) && dayBefore.getPlanTime().isBefore(visitStart));
        assertTrue(hourBefore.getPlanTime().isAfter(clock.localDateTime()) && hourBefore.getPlanTime().isBefore(visitStart));
        assertTrue(消息中心含(token, "BOOKED"));

        ApiResult cancelled = post("/api/patient/appointments/" + id + "/cancel", token, Map.of("reason", "改期"));
        assertEquals(0, cancelled.code(), cancelled.message());
        assertEquals("CANCELLED", 重新加载(patient.user().getId(), id, "DAY_BEFORE").getStatus());
        assertEquals("CANCELLED", 重新加载(patient.user().getId(), id, "HOUR_BEFORE").getStatus());
        boolean notified = fixtures.messagesOf(patient.user().getId()).stream()
                .filter(item -> item.getAppointmentId() != null && item.getAppointmentId() == id)
                .filter(item -> "SENT".equals(item.getStatus()))
                .anyMatch(item -> "CANCELLED".equals(item.getType()) || "REFUND".equals(item.getType()));
        assertTrue(notified, "取消后应有一条已发送的取消或退款消息");
    }

    @Test
    @Disabled("等待后端实现：定时任务 generateReminders() 把 planTime 已到的 PENDING 改为 SENT，未到期的保持 PENDING")
    @DisplayName("到期的就诊前提醒被发送，未到期的仍待发送")
    void 到期提醒被发送() throws Exception {
        PatientAccount patient = fixtures.newPatient(ClinicFixtures.uid("due"), "到点", false);
        ClinicMessage due = fixtures.message(patient.user().getId(), null, "DAY_BEFORE", "PENDING",
                clock.localDateTime().minusMinutes(5));
        ClinicMessage future = fixtures.message(patient.user().getId(), null, "HOUR_BEFORE", "PENDING",
                clock.localDateTime().plusHours(3));
        String token = fixtures.token(patient.user());

        jobs.generateReminders();

        ClinicMessage sent = 按编号(patient.user().getId(), due.getId());
        ClinicMessage waiting = 按编号(patient.user().getId(), future.getId());
        assertEquals("SENT", sent.getStatus());
        assertNotNull(sent.getSentTime());
        assertEquals("PENDING", waiting.getStatus());
        assertTrue(消息中心含(token, "DAY_BEFORE"));
    }

    @Test
    @Disabled("等待后端实现：叫号写入 QUEUE_CALL，下一位写入 QUEUE_SOON")
    @DisplayName("叫号和即将轮到写入消息中心")
    void 叫号和即将轮到写入消息中心() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("q"));
        PatientAccount first = fixtures.newPatient(ClinicFixtures.uid("q1"), "一位", false);
        PatientAccount second = fixtures.newPatient(ClinicFixtures.uid("q2"), "二位", false);
        ClinicSchedule schedule = fixtures.schedule(doctor, clock.today(), "AM",
                LocalTime.of(9, 0), LocalTime.of(10, 0), "PUBLISHED");
        ClinicSlot firstSlot = fixtures.slot(schedule, 1, LocalTime.of(9, 0), LocalTime.of(9, 30), 1, 1);
        ClinicSlot secondSlot = fixtures.slot(schedule, 2, LocalTime.of(9, 30), LocalTime.of(10, 0), 1, 1);
        Appointment firstAppt = fixtures.appointment(first, new SlotBundle(schedule, firstSlot),
                VisitStatus.CHECKED_IN, PayStatus.PAID, 1, null);
        Appointment secondAppt = fixtures.appointment(second, new SlotBundle(schedule, secondSlot),
                VisitStatus.CHECKED_IN, PayStatus.PAID, 2, null);

        ApiResult called = post("/api/doctor/call-next", fixtures.token(doctor.user()), null);
        assertEquals(0, called.code(), called.message());
        assertEquals(VisitStatus.IN_VISIT, fixtures.reloadAppointment(firstAppt.getId()).getStatus());
        assertEquals(VisitStatus.CHECKED_IN, fixtures.reloadAppointment(secondAppt.getId()).getStatus());
        assertEquals("SENT", 唯一消息(first.user().getId(), firstAppt.getId(), "QUEUE_CALL").getStatus());
        assertEquals("SENT", 唯一消息(second.user().getId(), secondAppt.getId(), "QUEUE_SOON").getStatus());
        assertTrue(fixtures.messagesOf(second.user().getId()).stream()
                .noneMatch(item -> "QUEUE_CALL".equals(item.getType())));
        assertTrue(消息中心含(fixtures.token(first.user()), "QUEUE_CALL"));
        assertTrue(消息中心含(fixtures.token(second.user()), "QUEUE_SOON"));
    }

    @Test
    @Disabled("等待后端实现：GET /api/patient/messages/unread-count 只统计已发送且未读的消息")
    @DisplayName("未读数只计算已发送且未读的消息")
    void 未读数只算已发送消息() throws Exception {
        PatientAccount patient = fixtures.newPatient(ClinicFixtures.uid("ur"), "未读", false);
        fixtures.message(patient.user().getId(), null, "BOOKED", "SENT", clock.localDateTime());
        fixtures.message(patient.user().getId(), null, "DAY_BEFORE", "PENDING", clock.localDateTime().plusHours(1));
        fixtures.markRead(fixtures.message(patient.user().getId(), null, "CANCELLED", "SENT", clock.localDateTime()));

        ApiResult count = get("/api/patient/messages/unread-count", fixtures.token(patient.user()));
        assertEquals(0, count.code(), count.message());
        assertEquals(1, count.data().get("count").asInt(), count.body().toString());
    }

    @Test
    @Disabled("等待后端实现：慢病患者完成就诊且未传复诊日时，按 clinic.follow-up.default-days 生成 FOLLOW_UP 待发送消息")
    @DisplayName("慢病患者生成复诊提醒")
    void 慢病患者生成复诊提醒() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("chr"));
        PatientAccount patient = fixtures.newPatient(ClinicFixtures.uid("chr"), "慢病患者", true);
        SlotBundle bundle = fixtures.openSlot(doctor, clock.today(), "AM",
                LocalTime.of(9, 0), LocalTime.of(9, 30), 1);
        Appointment appointment = fixtures.appointment(patient, bundle, VisitStatus.IN_VISIT, PayStatus.PAID, 1, null);
        fixtures.fillSeats(bundle.slot().getId(), 1);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("appointmentId", appointment.getId());
        body.put("diagnosis", "血压控制尚可");

        ApiResult completed = post("/api/doctor/complete", fixtures.token(doctor.user()), body);
        assertEquals(0, completed.code(), completed.message());
        LocalDate followUp = clock.today().plusDays(fixtures.properties().followUp().defaultDays());
        Appointment saved = fixtures.reloadAppointment(appointment.getId());
        assertEquals(VisitStatus.COMPLETED, saved.getStatus());
        assertTrue(Boolean.TRUE.equals(saved.getChronicRevisit()));
        assertEquals(followUp, saved.getFollowUpDate());
        assertEquals(followUp.toString(), completed.data().path("followUpDate").asText());
        ClinicMessage reminder = 唯一消息(patient.user().getId(), appointment.getId(), "FOLLOW_UP");
        assertEquals("PENDING", reminder.getStatus());
        assertEquals("SENT", 唯一消息(patient.user().getId(), appointment.getId(), "COMPLETED").getStatus());
    }

    private long 预约并支付(String token, long visitorId, long slotId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("slotId", slotId);
        body.put("visitorId", visitorId);
        body.put("symptomText", "头晕");
        body.put("tags", List.of());
        ApiResult created = post("/api/patient/appointments", token, body);
        assertEquals(0, created.code(), created.message());
        long id = created.data().get("id").asLong();
        ApiResult paid = post("/api/patient/appointments/" + id + "/pay", token, null);
        assertEquals(0, paid.code(), paid.message());
        return id;
    }

    private ClinicMessage 唯一消息(Long userId, Long appointmentId, String type) {
        List<ClinicMessage> found = fixtures.messagesOf(userId).stream()
                .filter(item -> appointmentId == null ? item.getAppointmentId() == null : appointmentId.equals(item.getAppointmentId()))
                .filter(item -> type.equals(item.getType()))
                .toList();
        assertEquals(1, found.size(), type + " 消息数量不对：" + found);
        return found.get(0);
    }

    private ClinicMessage 重新加载(Long userId, Long appointmentId, String type) {
        return 唯一消息(userId, appointmentId, type);
    }

    private ClinicMessage 按编号(Long userId, Long messageId) {
        return fixtures.messagesOf(userId).stream()
                .filter(item -> messageId.equals(item.getId()))
                .findFirst()
                .orElseThrow();
    }

    private boolean 消息中心含(String token, String type) throws Exception {
        ApiResult result = get("/api/patient/messages", token);
        assertEquals(0, result.code(), result.message());
        for (JsonNode item : result.data()) {
            if (type.equals(item.path("type").asText()) && !item.path("title").asText().isBlank()) {
                return true;
            }
        }
        return false;
    }
}
