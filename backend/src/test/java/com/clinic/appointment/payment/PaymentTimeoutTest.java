package com.clinic.appointment.payment;

import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.ClinicMessage;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.PayStatus;
import com.clinic.appointment.domain.PaymentOrder;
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

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 支付超时和模拟支付。超时释放直接调用 {@code releaseExpiredUnpaid()}，不睡真实的 10 分钟。
 * 挂号单上的截止时间相对注入的 Clock 设置，任务必须读同一个 Clock。
 */
@DisplayName("支付超时与模拟支付")
class PaymentTimeoutTest extends ClinicTestSupport {

    @Test
    @Disabled("等待后端实现：定时任务 releaseExpiredUnpaid() 取消超时未支付订单、关闭支付单、回补号源并写 PAY_TIMEOUT")
    @DisplayName("超时未支付订单被取消且号源回补，未到点的待支付不受影响")
    void 超时未支付释放号源() {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("pay"));
        SlotBundle bundle = fixtures.openSlot(doctor, LocalDate.of(2027, 1, 6), "AM",
                LocalTime.of(8, 0), LocalTime.of(8, 30), 2);
        PatientAccount expiredPatient = fixtures.newPatient(ClinicFixtures.uid("exp"), "超时患者", false);
        PatientAccount holdingPatient = fixtures.newPatient(ClinicFixtures.uid("hold"), "未超时", false);
        Appointment expired = fixtures.appointment(expiredPatient, bundle, VisitStatus.UNPAID, PayStatus.UNPAID, 1,
                clock.localDateTime().minusMinutes(1));
        Appointment holding = fixtures.appointment(holdingPatient, bundle, VisitStatus.UNPAID, PayStatus.UNPAID, 2,
                clock.localDateTime().plusMinutes(10));
        fixtures.payment(expired, PayStatus.UNPAID);
        fixtures.payment(holding, PayStatus.UNPAID);
        fixtures.fillSeats(bundle.slot().getId(), 2);

        jobs.releaseExpiredUnpaid();

        Appointment expiredNow = fixtures.reloadAppointment(expired.getId());
        PaymentOrder expiredPay = fixtures.paymentOf(expired.getId());
        assertEquals(VisitStatus.CANCELLED, expiredNow.getStatus());
        assertEquals(PayStatus.CLOSED, expiredPay.getStatus());
        assertEquals(VisitStatus.UNPAID, fixtures.reloadAppointment(holding.getId()).getStatus());
        assertEquals(PayStatus.UNPAID, fixtures.paymentOf(holding.getId()).getStatus());
        ClinicSlot slot = fixtures.reloadSlot(bundle.slot().getId());
        assertEquals(1, slot.getBookedCount());
        assertTrue(slot.getBookedCount() >= 0);
        assertTrue(有消息(expiredPatient.user().getId(), expired.getId(), "PAY_TIMEOUT", "SENT"));
        assertFalse(有消息(holdingPatient.user().getId(), holding.getId(), "PAY_TIMEOUT", "SENT"));
    }

    @Test
    @Disabled("等待后端实现：releaseExpiredUnpaid() 只处理 UNPAID，已支付订单保持已预约且号源不回补")
    @DisplayName("已支付订单不受超时任务影响")
    void 已支付订单不受超时任务影响() {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("paid"));
        SlotBundle bundle = fixtures.openSlot(doctor, LocalDate.of(2027, 1, 7), "AM",
                LocalTime.of(8, 0), LocalTime.of(8, 30), 2);
        PatientAccount paidPatient = fixtures.newPatient(ClinicFixtures.uid("pd"), "已支付", false);
        PatientAccount unpaidPatient = fixtures.newPatient(ClinicFixtures.uid("up"), "仍超时", false);
        Appointment paid = fixtures.appointment(paidPatient, bundle, VisitStatus.BOOKED, PayStatus.PAID, 1,
                clock.localDateTime().minusMinutes(30));
        Appointment unpaid = fixtures.appointment(unpaidPatient, bundle, VisitStatus.UNPAID, PayStatus.UNPAID, 2,
                clock.localDateTime().minusMinutes(1));
        fixtures.payment(paid, PayStatus.PAID);
        fixtures.payment(unpaid, PayStatus.UNPAID);
        fixtures.fillSeats(bundle.slot().getId(), 2);

        jobs.releaseExpiredUnpaid();

        assertEquals(VisitStatus.BOOKED, fixtures.reloadAppointment(paid.getId()).getStatus());
        assertEquals(PayStatus.PAID, fixtures.paymentOf(paid.getId()).getStatus());
        assertEquals(VisitStatus.CANCELLED, fixtures.reloadAppointment(unpaid.getId()).getStatus());
        assertEquals(1, fixtures.reloadSlot(bundle.slot().getId()).getBookedCount());
    }

    @Test
    @Disabled("等待后端实现：POST /api/patient/appointments/{id}/pay 把待支付改为已预约")
    @DisplayName("模拟支付成功后状态变为已预约，重复支付不另开一单")
    void 模拟支付成功后变为已预约() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("sim"));
        SlotBundle bundle = fixtures.openSlot(doctor, LocalDate.of(2027, 1, 8), "PM",
                LocalTime.of(14, 0), LocalTime.of(14, 30), 2);
        PatientAccount patient = fixtures.newPatient(ClinicFixtures.uid("sim"), "待支付", false);
        String token = fixtures.token(patient.user());
        ApiResult created = 预约(token, patient.visitor().getId(), bundle.slot().getId());
        assertEquals(0, created.code(), created.message());
        assertEquals("UNPAID", created.data().get("status").asText());
        assertEquals("待支付", created.data().get("statusLabel").asText());
        assertEquals("UNPAID", created.data().get("payStatus").asText());
        assertFalse(created.data().get("holdExpireAt").isNull());
        long id = created.data().get("id").asLong();

        ApiResult paid = post("/api/patient/appointments/" + id + "/pay", token, null);
        assertEquals(0, paid.code(), paid.message());
        assertEquals("BOOKED", paid.data().get("status").asText());
        assertEquals("已预约", paid.data().get("statusLabel").asText());
        assertEquals("PAID", paid.data().get("payStatus").asText());
        assertEquals("已支付", paid.data().get("payStatusLabel").asText());
        assertTrue(paid.data().get("holdExpireAt").isNull() || paid.data().get("holdExpireAt").isMissingNode());

        ApiResult again = post("/api/patient/appointments/" + id + "/pay", token, null);
        assertEquals(0, again.code(), again.message());
        assertEquals(id, again.data().get("id").asLong());
        assertEquals("BOOKED", again.data().get("status").asText());
        assertEquals(1, fixtures.appointmentsOfSchedule(bundle.schedule().getId()).size());
    }

    @Test
    @Disabled("等待后端实现：取消已支付预约时支付单改为 REFUNDED，并回补号源")
    @DisplayName("取消已支付预约会退款并回补号源")
    void 取消已支付预约会退款() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("rf"));
        SlotBundle bundle = fixtures.openSlot(doctor, LocalDate.of(2027, 1, 9), "AM",
                LocalTime.of(8, 0), LocalTime.of(8, 30), 1);
        PatientAccount first = fixtures.newPatient(ClinicFixtures.uid("rf1"), "退款人", false);
        PatientAccount second = fixtures.newPatient(ClinicFixtures.uid("rf2"), "补位", false);
        String token = fixtures.token(first.user());
        ApiResult created = 预约(token, first.visitor().getId(), bundle.slot().getId());
        long id = created.data().get("id").asLong();
        assertEquals(0, post("/api/patient/appointments/" + id + "/pay", token, null).code());
        assertEquals(1, fixtures.reloadSlot(bundle.slot().getId()).getBookedCount());
        ApiResult blocked = 预约(fixtures.token(second.user()), second.visitor().getId(), bundle.slot().getId());
        assertEquals(400, blocked.code(), blocked.message());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("reason", "改期");
        ApiResult cancelled = post("/api/patient/appointments/" + id + "/cancel", token, body);
        assertEquals(0, cancelled.code(), cancelled.message());
        assertEquals("CANCELLED", cancelled.data().get("status").asText());
        assertEquals("已取消", cancelled.data().get("statusLabel").asText());
        assertEquals("REFUNDED", cancelled.data().get("payStatus").asText());
        assertEquals("已退款", cancelled.data().get("payStatusLabel").asText());
        assertEquals(0, fixtures.reloadSlot(bundle.slot().getId()).getBookedCount());
        assertEquals(PayStatus.REFUNDED, fixtures.paymentOf(id).getStatus());
        assertNotNull(fixtures.paymentOf(id).getRefundAt());

        ApiResult filled = 预约(fixtures.token(second.user()), second.visitor().getId(), bundle.slot().getId());
        assertEquals(0, filled.code(), filled.message());
        assertEquals(1, fixtures.reloadSlot(bundle.slot().getId()).getBookedCount());
    }

    private ApiResult 预约(String token, long visitorId, long slotId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("slotId", slotId);
        body.put("visitorId", visitorId);
        body.put("symptomText", "头晕");
        body.put("tags", List.of());
        return post("/api/patient/appointments", token, body);
    }

    private boolean 有消息(Long userId, Long appointmentId, String type, String status) {
        return fixtures.messagesOf(userId).stream()
                .filter(item -> appointmentId.equals(item.getAppointmentId()))
                .filter(item -> type.equals(item.getType()))
                .anyMatch(item -> status.equals(item.getStatus()) && 内容完整(item));
    }

    private static boolean 内容完整(ClinicMessage message) {
        return message.getTitle() != null && !message.getTitle().isBlank()
                && message.getContent() != null && !message.getContent().isBlank();
    }
}
