package com.clinic.appointment.repo;

import com.clinic.appointment.domain.ClinicSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface ClinicSlotRepository extends JpaRepository<ClinicSlot, Long> {

    List<ClinicSlot> findByScheduleIdOrderBySlotIndexAsc(Long scheduleId);

    List<ClinicSlot> findByScheduleIdInOrderBySlotIndexAsc(List<Long> scheduleIds);

    /**
     * 号源行锁。必须在事务里执行，否则会抛 TransactionRequiredException。
     * 调用方已有事务时加入该事务，锁会保持到外层提交。
     */
    @Transactional
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ClinicSlot s where s.id = :id")
    Optional<ClinicSlot> lockById(@Param("id") Long id);
}
