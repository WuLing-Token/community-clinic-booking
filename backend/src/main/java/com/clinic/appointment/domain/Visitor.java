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
@Table(name = "visitor")
public class Visitor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, length = 20)
    private String relationship;

    private String sex;
    private Integer age;
    private String phone;

    @Column(name = "id_card")
    private String idCard;

    /** 慢病复诊标识。为真时医生工作站展示徽章，并生成复诊提醒。 */
    @Column(name = "chronic_flag", nullable = false)
    private Boolean chronicFlag;

    @Column(name = "chronic_tags", length = 200)
    private String chronicTags;

    @Column(name = "chronic_note", length = 300)
    private String chronicNote;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = AppClock.dateTime();
        }
        if (chronicFlag == null) {
            chronicFlag = false;
        }
    }
}
