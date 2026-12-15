package com.clinic.appointment.service;

import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.repo.AppointmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 扫描待发送提醒。支付和完成就诊时也会先写入，这里负责到点推送，并补上遗漏的提醒。
 */
@Service
public class ReminderService {

    private final AppointmentRepository appointments;
    private final MessageService messages;
    private final Clock clock;

    public ReminderService(AppointmentRepository appointments, MessageService messages, Clock clock) {
        this.appointments = appointments;
        this.messages = messages;
        this.clock = clock;
    }

    @Transactional
    public int generateReminders() {
        LocalDateTime now = LocalDateTime.now(clock);
        int created = 0;
        List<Appointment> active = appointments.findByStatusIn(List.of(
                VisitStatus.BOOKED, VisitStatus.CHECKED_IN, VisitStatus.IN_VISIT));
        for (Appointment appointment : active) {
            created += messages.ensureVisitReminders(appointment, now);
        }
        LocalDate earliest = LocalDate.now(clock).minusDays(1);
        List<Appointment> followUps = appointments.findByStatusAndFollowUpDateGreaterThanEqual(
                VisitStatus.COMPLETED, earliest);
        for (Appointment appointment : followUps) {
            if (messages.ensureFollowUp(appointment)) {
                created++;
            }
        }
        return created + messages.dispatchDue();
    }
}
