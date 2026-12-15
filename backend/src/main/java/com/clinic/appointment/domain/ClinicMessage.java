package com.clinic.appointment.domain;

import com.clinic.appointment.common.AppClock;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "clinic_message")
public class ClinicMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "appointment_id")
    private Long appointmentId;

    @Column(nullable = false, length = 30)
    private String type;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 1000)
    private String content;

    /** PENDING 待发送，SENT 已推送，CANCELLED 作废 */
    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "read_flag", nullable = false)
    private Boolean readFlag;

    @Column(name = "plan_time", nullable = false)
    private LocalDateTime planTime;

    @Column(name = "sent_time")
    private LocalDateTime sentTime;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = AppClock.dateTime();
        }
        if (readFlag == null) {
            readFlag = false;
        }
    }
}
