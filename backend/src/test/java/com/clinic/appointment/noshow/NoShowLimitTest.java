package com.clinic.appointment.noshow;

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

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 爽约自动标记直接调用 {@code markNoShows()}。次数上限读 clinic.booking.noshow-limit。
 */
@DisplayName("爽约标记与限制")
class NoShowLimitTest extends ClinicTestSupport {

    @Test
    @Disabled("等待后端实现：定时任务 markNoShows() 把超过宽限仍未签到的 BOOKED 标为爽约，不归还号源")
    @DisplayName("时段结束并过宽限后未签到自动标记爽约，宽限内和已签到的不动")
    void 超时未签到自动标记爽约() {
        int grace = fixtures.properties().booking().noshowGraceMinutes();
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("ns"));
        ClinicSchedule schedule = fixtures.schedule(doctor, clock.today(), "AM",
                LocalTime.of(8, 0), LocalTime.of(12, 0), "PUBLISHED");
        ClinicSlot overdue = fixtures.slot(schedule, 1, LocalTime.of(8, 0), LocalTime.of(8, 30), 1, 1);
        ClinicSlot checked = fixtures.slot(schedule, 2, LocalTime.of(8, 0), LocalTime.of(8, 30), 1, 1);
        ClinicSlot future = fixtures.slot(schedule, 3, LocalTime.of(11, 0), LocalTime.of(11, 30), 1, 1);
        PatientAccount late = fixtures.newPatient(ClinicFixtures.uid("late"), "未签到", false);
        PatientAccount arrived = fixtures.newPatient(ClinicFixtures.uid("in"), "已签到", false);
        PatientAccount waiting = fixtures.newPatient(ClinicFixtures.uid("wait"), "未到点", false);
        Appointment lateAppt = fixtures.appointment(late, new SlotBundle(schedule, overdue),
                VisitStatus.BOOKED, PayStatus.PAID, 1, null);
        Appointment arrivedAppt = fixtures.appointment(arrived, new SlotBundle(schedule, checked),
                VisitStatus.CHECKED_IN, PayStatus.PAID, 2, null);
        Appointment futureAppt = fixtures.appointment(waiting, new SlotBundle(schedule, future),
                VisitStatus.BOOKED, PayStatus.PAID, 3, null);

        clock.set(clock.today().atTime(8, 30).plusMinutes(grace + 1L));
        jobs.markNoShows();

        assertEquals(VisitStatus.NO_SHOW, fixtures.reloadAppointment(lateAppt.getId()).getStatus());
        assertTrue(fixtures.hasNoShow(lateAppt.getId()));
        assertEquals(1, fixtures.reloadSlot(overdue.getId()).getBookedCount(), "爽约不归还号源");
        assertTrue(fixtures.messagesOf(late.user().getId()).stream()
                .anyMatch(item -> "NO_SHOW".equals(item.getType()) && lateAppt.getId().equals(item.getAppointmentId())));
        assertEquals(VisitStatus.CHECKED_IN, fixtures.reloadAppointment(arrivedAppt.getId()).getStatus());
        assertFalse(fixtures.hasNoShow(arrivedAppt.getId()));
        assertEquals(VisitStatus.BOOKED, fixtures.reloadAppointment(futureAppt.getId()).getStatus());
        assertFalse(fixtures.hasNoShow(futureAppt.getId()));
        LocalDate from = clock.today().minusDays(fixtures.properties().booking().noshowWindowDays());
        assertEquals(1, fixtures.noShowCountSince(late.visitor().getId(), from));
    }

    @Test
    @Disabled("等待后端实现：窗口内爽约达到 clinic.booking.noshow-limit 次后拒绝新预约")
    @DisplayName("周期内爽约达到 N 次后预约被拒，未达上限和窗口外的记录不拦截")
    void 爽约达到上限后拒绝预约() throws Exception {
        int limit = fixtures.properties().booking().noshowLimit();
        int window = fixtures.properties().booking().noshowWindowDays();
        assertTrue(limit >= 1, "noshow-limit 应为正数，实际 " + limit);
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("lim"));
        PatientAccount blocked = fixtures.newPatient(ClinicFixtures.uid("blk"), "已超限", false);
        PatientAccount allowed = fixtures.newPatient(ClinicFixtures.uid("ok"), "未超限", false);
        PatientAccount expired = fixtures.newPatient(ClinicFixtures.uid("old"), "窗口外", false);
        写入爽约(doctor, blocked, limit, clock.today().minusDays(2));
        写入爽约(doctor, allowed, limit - 1, clock.today().minusDays(3));
        写入爽约(doctor, expired, limit, clock.today().minusDays(window + 5L));

        SlotBundle deniedSlot = fixtures.openSlot(doctor, LocalDate.of(2027, 2, 1), "AM",
                LocalTime.of(8, 0), LocalTime.of(8, 30), 1);
        SlotBundle allowedSlot = fixtures.openSlot(doctor, LocalDate.of(2027, 2, 1), "PM",
                LocalTime.of(14, 0), LocalTime.of(14, 30), 1);
        SlotBundle oldSlot = fixtures.openSlot(doctor, LocalDate.of(2027, 2, 2), "AM",
                LocalTime.of(8, 0), LocalTime.of(8, 30), 1);

        ApiResult denied = 预约(blocked, deniedSlot.slot().getId());
        assertEquals(400, denied.httpStatus());
        assertEquals(400, denied.code());
        assertTrue(denied.message().contains("爽约") && denied.message().contains("暂不能预约"), denied.message());
        assertEquals(0, fixtures.reloadSlot(deniedSlot.slot().getId()).getBookedCount());

        ApiResult ok = 预约(allowed, allowedSlot.slot().getId());
        assertEquals(0, ok.code(), ok.message());
        assertEquals(1, fixtures.reloadSlot(allowedSlot.slot().getId()).getBookedCount());

        ApiResult old = 预约(expired, oldSlot.slot().getId());
        assertEquals(0, old.code(), old.message());
        assertEquals(1, fixtures.reloadSlot(oldSlot.slot().getId()).getBookedCount());
    }

    private void 写入爽约(DoctorAccount doctor, PatientAccount patient, int count, LocalDate workDate) {
        if (count <= 0) {
            return;
        }
        SlotBundle history = fixtures.openSlot(doctor, workDate, "PM",
                LocalTime.of(15, 0), LocalTime.of(15, 30), Math.max(count, 1));
        for (int i = 0; i < count; i++) {
            Appointment appointment = fixtures.appointment(patient, history, VisitStatus.NO_SHOW, PayStatus.PAID, i + 1, null);
            fixtures.noShow(appointment, workDate);
        }
    }

    private ApiResult 预约(PatientAccount patient, long slotId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("slotId", slotId);
        body.put("visitorId", patient.visitor().getId());
        body.put("symptomText", "复诊");
        body.put("tags", List.of());
        return post("/api/patient/appointments", fixtures.token(patient.user()), body);
    }
}
