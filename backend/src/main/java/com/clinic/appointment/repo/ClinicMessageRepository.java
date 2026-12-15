package com.clinic.appointment.repo;

import com.clinic.appointment.domain.ClinicMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ClinicMessageRepository extends JpaRepository<ClinicMessage, Long> {

    List<ClinicMessage> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndStatusAndReadFlag(Long userId, String status, boolean readFlag);

    List<ClinicMessage> findByStatusAndPlanTimeLessThanEqualOrderByPlanTimeAsc(String status, LocalDateTime time);

    boolean existsByAppointmentIdAndType(Long appointmentId, String type);

    List<ClinicMessage> findByAppointmentIdAndStatus(Long appointmentId, String status);
}
