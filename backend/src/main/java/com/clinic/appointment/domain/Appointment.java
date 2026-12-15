package com.clinic.appointment.domain;

import com.clinic.appointment.common.AppClock;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Getter
@Setter
@Entity
@Table(name = "appointment")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "appointment_no", nullable = false, length = 32)
    private String appointmentNo;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "visitor_id", nullable = false)
    private Long visitorId;

    @Column(name = "visitor_name", nullable = false, length = 50)
    private String visitorName;

    @Column(name = "visitor_sex")
    private String visitorSex;

    @Column(name = "visitor_age")
    private Integer visitorAge;

    @Column(name = "department_id", nullable = false)
    private Long departmentId;

    @Column(name = "doctor_id", nullable = false)
    private Long doctorId;

    @Column(name = "schedule_id", nullable = false)
    private Long scheduleId;

    @Column(name = "slot_id", nullable = false)
    private Long slotId;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(name = "day_period", nullable = false, length = 10)
    private String period;

    @Column(name = "visit_time", nullable = false)
    private LocalTime visitTime;

    @Column(name = "visit_end_time", nullable = false)
    private LocalTime visitEndTime;

    @Column(name = "queue_no")
    private Integer queueNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VisitStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "pay_status", nullable = false, length = 20)
    private PayStatus payStatus;

    @Column(name = "reg_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal regFee;

    @Column(name = "hold_expire_at")
    private LocalDateTime holdExpireAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "check_in_at")
    private LocalDateTime checkInAt;

    @Column(name = "called_at")
    private LocalDateTime calledAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Column(nullable = false)
    private Boolean passed;

    @Column(name = "chronic_revisit", nullable = false)
    private Boolean chronicRevisit;

    @Column(name = "chronic_tags", length = 200)
    private String chronicTags;

    @Column(name = "symptom_text", length = 1000)
    private String symptomText;

    @Enumerated(EnumType.STRING)
    private Urgency urgency;

    @Column(length = 1000)
    private String diagnosis;

    @Column(name = "follow_up_date")
    private LocalDate followUpDate;

    @Column(name = "cancel_reason", length = 300)
    private String cancelReason;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = AppClock.dateTime();
        }
        if (passed == null) {
            passed = false;
        }
        if (chronicRevisit == null) {
            chronicRevisit = false;
        }
    }
}
