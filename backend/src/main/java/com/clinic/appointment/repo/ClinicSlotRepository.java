package com.clinic.appointment.repo;

import com.clinic.appointment.domain.ClinicSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ClinicSlotRepository extends JpaRepository<ClinicSlot, Long> {

    List<ClinicSlot> findByScheduleIdOrderBySlotIndexAsc(Long scheduleId);

    List<ClinicSlot> findByScheduleIdInOrderBySlotIndexAsc(List<Long> scheduleIds);

    /**
     * 号源行锁。并发挂号时同一时段会在这里排队，避免超挂。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ClinicSlot s where s.id = :id")
    Optional<ClinicSlot> lockById(@Param("id") Long id);
}
