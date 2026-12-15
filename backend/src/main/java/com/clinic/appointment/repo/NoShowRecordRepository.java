package com.clinic.appointment.repo;

import com.clinic.appointment.domain.NoShowRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface NoShowRecordRepository extends JpaRepository<NoShowRecord, Long> {

    long countByVisitorIdAndWorkDateGreaterThanEqual(Long visitorId, LocalDate from);

    List<NoShowRecord> findByWorkDateBetweenOrderByRecordedAtDesc(LocalDate from, LocalDate to);

    boolean existsByAppointmentId(Long appointmentId);

    long countByUserId(Long userId);

    long countByVisitorId(Long visitorId);

    List<NoShowRecord> findByDepartmentIdAndWorkDateBetweenOrderByRecordedAtDesc(
            Long departmentId, LocalDate from, LocalDate to);
}
