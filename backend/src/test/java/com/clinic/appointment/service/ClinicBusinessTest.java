package com.clinic.appointment.service;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.ClinicMessage;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.PayStatus;
import com.clinic.appointment.domain.ScheduleTemplate;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.dto.Requests.BookRequest;
import com.clinic.appointment.dto.Requests.CompleteRequest;
import com.clinic.appointment.dto.Requests.GenerateRequest;
import com.clinic.appointment.dto.Views.AppointmentView;
import com.clinic.appointment.dto.Views.StatsView;
import com.clinic.appointment.repo.AppointmentRepository;
import com.clinic.appointment.repo.ClinicMessageRepository;
import com.clinic.appointment.repo.NoShowRecordRepository;
import com.clinic.appointment.repo.PaymentOrderRepository;
import com.clinic.appointment.repo.ScheduleTemplateRepository;
import com.clinic.appointment.support.ClinicSpringTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClinicBusinessTest extends ClinicSpringTest {

    @Autowired
    private BookingService bookingService;
    @Autowired
    private VisitFlowService visitFlowService;
    @Autowired
    private ScheduleAdminService scheduleAdminService;
    @Autowired
    private ClinicMaintenanceService maintenanceService;
    @Autowired
    private StatsService statsService;
    @Autowired
    private AppointmentRepository appointments;
    @Autowired
    private PaymentOrderRepository payments;
    @Autowired
    private ClinicMessageRepository messages;
    @Autowired
    private NoShowRecordRepository noShows;
    @Autowired
    private ScheduleTemplateRepository templates;

    @Test
    void lockByIdCanRunWithoutOuterTransaction() {
        OpenedClinic clinic = openClinic(LocalDate.of(2026, 12, 20), 2, 1);
        assertTrue(slots.lockById(clinic.slots().get(0).getId()).isPresent());
        assertTrue(slots.lockById(-1L).isEmpty());
    }

    @Test
    void generateSchedulesIsIdempotent() {
        OpenedClinic clinic = openClinic(LocalDate.of(2026, 12, 21), 3, 1);
        slots.deleteAll(clinic.slots());
        schedules.delete(clinic.schedule());
        ScheduleTemplate template = new ScheduleTemplate();
        template.setDoctorId(clinic.doctor().getId());
        template.setDepartmentId(clinic.department().getId());
        template.setWeekday(1);
        template.setPeriod("AM");
        template.setStartTime(LocalTime.of(8, 0));
        template.setEndTime(LocalTime.of(9, 0));
        template.setSlotMinutes(30);
        template.setCapacity(3);
        template.setEnabled(true);
        templates.save(template);

        var first = scheduleAdminService.generate(new GenerateRequest(
                List.of(clinic.doctor().getId()), LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 21), true));
        assertEquals(1, first.createdSchedules());
        assertEquals(2, first.createdSlots());
        assertEquals(0, first.skipped());

        var second = scheduleAdminService.generate(new GenerateRequest(
                List.of(clinic.doctor().getId()), LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 21), true));
        assertEquals(0, second.createdSchedules());
        assertEquals(0, second.createdSlots());
        assertEquals(1, second.skipped());

        BusinessException ex = assertThrows(BusinessException.class, () -> scheduleAdminService.generate(new GenerateRequest(
                List.of(clinic.doctor().getId()), LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 5), true)));
        assertTrue(ex.getMessage().contains("31"));
    }

    @Test
    void unpaidTimeoutReleasesSlot() {
        OpenedClinic clinic = openClinic(LocalDate.of(2026, 12, 16), 2, 1);
        login(clinic.patient());
        AppointmentView booked = bookingService.book(new BookRequest(clinic.slots().get(0).getId(), clinic.visitor().getId(), "咳嗽", List.of()));
        assertEquals("UNPAID", booked.status());
        assertEquals(LocalDate.now(clock).atTime(9, 0).plusMinutes(10), booked.holdExpireAt());
        assertEquals(1, slots.findById(clinic.slots().get(0).getId()).orElseThrow().getBookedCount());

        clock.setInstant(Instant.parse("2026-12-15T01:11:00Z"));
        int released = maintenanceService.releaseExpiredUnpaid();
        assertTrue(released >= 1);

        Appointment appointment = appointments.findById(booked.id()).orElseThrow();
        assertEquals(VisitStatus.CANCELLED, appointment.getStatus());
        assertEquals(PayStatus.CLOSED, appointment.getPayStatus());
        assertEquals(PayStatus.CLOSED, payments.findByAppointmentId(appointment.getId()).orElseThrow().getStatus());
        assertEquals(0, slots.findById(clinic.slots().get(0).getId()).orElseThrow().getBookedCount());
        assertTrue(messages.findByUserIdOrderByCreatedAtDesc(clinic.patient().getId()).stream()
                .anyMatch(message -> "PAY_TIMEOUT".equals(message.getType())));
    }

    @Test
    void noShowIsRecordedAndBlocksBooking() {
        OpenedClinic clinic = openClinic(LocalDate.of(2026, 12, 16), 2, 1);
        Appointment missed = booked(clinic, LocalDate.of(2026, 12, 14), LocalTime.of(8, 0), LocalTime.of(8, 30));
        int marked = maintenanceService.markNoShows();
        assertTrue(marked >= 1);
        assertEquals(VisitStatus.NO_SHOW, appointments.findById(missed.getId()).orElseThrow().getStatus());
        assertTrue(noShows.existsByAppointmentId(missed.getId()));
        assertEquals(1, slots.findById(missed.getSlotId()).orElseThrow().getBookedCount());

        for (int i = 0; i < 2; i++) {
            var extra = booked(clinic, LocalDate.of(2026, 12, 10).plusDays(i), LocalTime.of(9, 0), LocalTime.of(9, 30));
            extra.setStatus(VisitStatus.NO_SHOW);
            appointments.save(extra);
            var record = new com.clinic.appointment.domain.NoShowRecord();
            record.setAppointmentId(extra.getId());
            record.setUserId(extra.getUserId());
            record.setVisitorId(extra.getVisitorId());
            record.setDoctorId(extra.getDoctorId());
            record.setDepartmentId(extra.getDepartmentId());
            record.setWorkDate(extra.getWorkDate());
            record.setReason("测试");
            noShows.save(record);
        }
        login(clinic.patient());
        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.book(new BookRequest(clinic.slots().get(0).getId(), clinic.visitor().getId(), null, List.of())));
        assertTrue(ex.getMessage().contains("爽约"));
    }

    @Test
    void remindersAreGeneratedAndSentWhenDue() {
        OpenedClinic clinic = openClinic(LocalDate.of(2026, 12, 18), 2, 1);
        clinic.visitor().setChronicFlag(true);
        clinic.visitor().setChronicTags("高血压");
        visitors.save(clinic.visitor());
        login(clinic.patient());
        AppointmentView created = bookingService.book(new BookRequest(
                clinic.slots().get(0).getId(), clinic.visitor().getId(), "头晕", List.of("高血压")));
        bookingService.pay(created.id());
        List<ClinicMessage> pending = messages.findByAppointmentIdAndStatus(created.id(), "PENDING");
        assertEquals(2, pending.size());
        assertTrue(pending.stream().anyMatch(message -> "DAY_BEFORE".equals(message.getType())));
        assertTrue(pending.stream().anyMatch(message -> "HOUR_BEFORE".equals(message.getType())));

        clock.setInstant(Instant.parse("2026-12-17T02:00:00Z"));
        maintenanceService.generateReminders();
        assertEquals("SENT", findMessage(created.id(), "DAY_BEFORE").getStatus());
        assertEquals("PENDING", findMessage(created.id(), "HOUR_BEFORE").getStatus());

        clock.setInstant(Instant.parse("2026-12-18T00:00:00Z"));
        maintenanceService.generateReminders();
        assertEquals("SENT", findMessage(created.id(), "HOUR_BEFORE").getStatus());

        clock.setInstant(Instant.parse("2026-12-18T02:05:00Z"));
        login(clinic.patient());
        visitFlowService.checkIn(created.id());
        login(clinic.doctorUser());
        visitFlowService.callNext();
        AppointmentView done = visitFlowService.complete(new CompleteRequest(created.id(), "血压控制尚可", null));
        assertEquals(LocalDate.of(2027, 1, 17), done.followUpDate());
        assertTrue(done.chronicRevisit());
        ClinicMessage follow = findMessage(created.id(), "FOLLOW_UP");
        assertEquals("PENDING", follow.getStatus());
        assertEquals(LocalDate.of(2027, 1, 17).atTime(8, 0), follow.getPlanTime());

        clock.setInstant(Instant.parse("2027-01-17T00:00:00Z"));
        maintenanceService.generateReminders();
        assertEquals("SENT", findMessage(created.id(), "FOLLOW_UP").getStatus());
    }

    @Test
    void statsUseSlotAndVisitCounts() {
        OpenedClinic clinic = openClinic(LocalDate.of(2026, 12, 15), 10, 1);
        ClinicSlot slot = slots.findById(clinic.slots().get(0).getId()).orElseThrow();
        slot.setBookedCount(4);
        slots.save(slot);
        saveStatus(clinic, VisitStatus.COMPLETED, PayStatus.PAID);
        saveStatus(clinic, VisitStatus.COMPLETED, PayStatus.PAID);
        saveStatus(clinic, VisitStatus.NO_SHOW, PayStatus.PAID);
        saveStatus(clinic, VisitStatus.BOOKED, PayStatus.PAID);
        saveStatus(clinic, VisitStatus.CANCELLED, PayStatus.REFUNDED);

        StatsView stats = statsService.stats(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 15),
                clinic.department().getId(), clinic.doctor().getId());
        assertEquals(10, stats.slotCapacity());
        assertEquals(4, stats.slotUsed());
        assertEquals(40.0, stats.slotUsageRate());
        assertEquals(2, stats.visitCount());
        assertEquals(4, stats.bookingCount());
        assertEquals(1, stats.noShowCount());
        assertEquals(25.0, stats.noShowRate());
        assertEquals(1, stats.daily().size());
        assertEquals(40.0, stats.byDoctor().get(0).usageRate());
    }

    @Test
    void rescheduleMovesHoldAndDayQuotaRejectsTheFourth() {
        OpenedClinic clinic = openClinic(LocalDate.of(2026, 12, 16), 1, 4);
        login(clinic.patient());
        AppointmentView first = bookingService.book(new BookRequest(clinic.slots().get(0).getId(), clinic.visitor().getId(), null, List.of()));
        BusinessException duplicated = assertThrows(BusinessException.class,
                () -> bookingService.book(new BookRequest(clinic.slots().get(0).getId(), clinic.visitor().getId(), null, List.of())));
        assertTrue(duplicated.getMessage().contains("此时段"));
        AppointmentView moved = bookingService.reschedule(first.id(), clinic.slots().get(1).getId());
        assertEquals(clinic.slots().get(1).getId(), appointments.findById(moved.id()).orElseThrow().getSlotId());
        assertEquals(0, slots.findById(clinic.slots().get(0).getId()).orElseThrow().getBookedCount());
        assertEquals(1, slots.findById(clinic.slots().get(1).getId()).orElseThrow().getBookedCount());

        bookingService.book(new BookRequest(clinic.slots().get(2).getId(), clinic.visitor().getId(), null, List.of()));
        bookingService.book(new BookRequest(clinic.slots().get(3).getId(), clinic.visitor().getId(), null, List.of()));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.book(new BookRequest(clinic.slots().get(0).getId(), clinic.visitor().getId(), null, List.of())));
        assertTrue(ex.getMessage().contains("同一天"));
    }

    @Test
    void illegalCompleteUsesStateMachineMessage() {
        OpenedClinic clinic = openClinic(LocalDate.of(2026, 12, 16), 1, 1);
        login(clinic.patient());
        AppointmentView booked = bookingService.book(new BookRequest(clinic.slots().get(0).getId(), clinic.visitor().getId(), null, List.of()));
        bookingService.pay(booked.id());
        login(clinic.doctorUser());
        BusinessException ex = assertThrows(BusinessException.class,
                () -> visitFlowService.complete(new CompleteRequest(booked.id(), "不该成功", null)));
        assertEquals("不允许的状态变更：已预约 → 已完成", ex.getMessage());
    }

    private ClinicMessage findMessage(Long appointmentId, String type) {
        return messages.findByUserIdOrderByCreatedAtDesc(appointments.findById(appointmentId).orElseThrow().getUserId()).stream()
                .filter(message -> appointmentId.equals(message.getAppointmentId()) && type.equals(message.getType()))
                .findFirst()
                .orElseThrow();
    }

    private Appointment booked(OpenedClinic clinic, LocalDate date, LocalTime start, LocalTime end) {
        var schedule = new com.clinic.appointment.domain.ClinicSchedule();
        schedule.setDoctorId(clinic.doctor().getId());
        schedule.setDepartmentId(clinic.department().getId());
        schedule.setWorkDate(date);
        schedule.setPeriod("PM");
        schedule.setStartTime(start);
        schedule.setEndTime(end);
        schedule.setStatus("PUBLISHED");
        schedules.save(schedule);
        ClinicSlot slot = new ClinicSlot();
        slot.setScheduleId(schedule.getId());
        slot.setSlotIndex(1);
        slot.setStartTime(start);
        slot.setEndTime(end);
        slot.setCapacity(1);
        slot.setBookedCount(1);
        slots.save(slot);
        return saveStatus(clinic, schedule, slot, VisitStatus.BOOKED, PayStatus.PAID);
    }

    private Appointment saveStatus(OpenedClinic clinic, VisitStatus status, PayStatus payStatus) {
        return saveStatus(clinic, clinic.schedule(), clinic.slots().get(0), status, payStatus);
    }

    private Appointment saveStatus(OpenedClinic clinic, com.clinic.appointment.domain.ClinicSchedule schedule, ClinicSlot slot,
                                   VisitStatus status, PayStatus payStatus) {
        Appointment appointment = new Appointment();
        appointment.setAppointmentNo("UT" + System.nanoTime());
        appointment.setUserId(clinic.patient().getId());
        appointment.setVisitorId(clinic.visitor().getId());
        appointment.setVisitorName(clinic.visitor().getName());
        appointment.setDepartmentId(clinic.department().getId());
        appointment.setDoctorId(clinic.doctor().getId());
        appointment.setScheduleId(schedule.getId());
        appointment.setSlotId(slot.getId());
        appointment.setWorkDate(schedule.getWorkDate());
        appointment.setPeriod(schedule.getPeriod());
        appointment.setVisitTime(slot.getStartTime());
        appointment.setVisitEndTime(slot.getEndTime());
        appointment.setStatus(status);
        appointment.setPayStatus(payStatus);
        appointment.setRegFee(new BigDecimal("10.00"));
        appointment.setPassed(false);
        appointment.setChronicRevisit(false);
        return appointments.save(appointment);
    }
}
