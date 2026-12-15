package com.clinic.appointment.repo;

import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.VisitStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.id = :id")
    Optional<Appointment> lockById(@Param("id") Long id);

    List<Appointment> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Appointment> findByDoctorIdAndWorkDateOrderByQueueNoAscIdAsc(Long doctorId, LocalDate workDate);

    List<Appointment> findByStatusAndHoldExpireAtBefore(VisitStatus status, LocalDateTime time);

    List<Appointment> findByStatusInAndWorkDateLessThanEqual(Collection<VisitStatus> statuses, LocalDate date);

    @Query("""
            select count(a) from Appointment a
            where a.userId = :userId and a.workDate = :date and a.status in :statuses
            """)
    long countByUserAndDateAndStatusIn(@Param("userId") Long userId, @Param("date") LocalDate date,
                                       @Param("statuses") Collection<VisitStatus> statuses);

    @Query("""
            select count(a) from Appointment a
            where a.visitorId = :visitorId and a.slotId = :slotId and a.status in :statuses
            """)
    long countByVisitorAndSlotAndStatusIn(@Param("visitorId") Long visitorId, @Param("slotId") Long slotId,
                                          @Param("statuses") Collection<VisitStatus> statuses);

    @Query("""
            select coalesce(max(a.queueNo), 0) from Appointment a
            where a.doctorId = :doctorId and a.workDate = :date and a.period = :period
              and a.status not in :excluded
            """)
    Long maxQueueNo(@Param("doctorId") Long doctorId, @Param("date") LocalDate date, @Param("period") String period,
                    @Param("excluded") Collection<VisitStatus> excluded);

    List<Appointment> findByDoctorIdAndWorkDateAndStatusOrderByPassedAscQueueNoAscIdAsc(
            Long doctorId, LocalDate workDate, VisitStatus status);

    List<Appointment> findByDoctorIdAndWorkDateAndStatus(Long doctorId, LocalDate workDate, VisitStatus status);

    List<Appointment> findByWorkDateBetween(LocalDate from, LocalDate to);

    long countByScheduleIdAndStatusIn(Long scheduleId, Collection<VisitStatus> statuses);

    List<Appointment> findByScheduleId(Long scheduleId);

    List<Appointment> findByStatus(VisitStatus status);

    List<Appointment> findByStatusAndFollowUpDateGreaterThanEqual(VisitStatus status, LocalDate followUpDate);

    List<Appointment> findByStatusIn(Collection<VisitStatus> statuses);

    boolean existsByAppointmentNo(String appointmentNo);

    long countByVisitorIdAndStatusIn(Long visitorId, Collection<VisitStatus> statuses);

    @Query("""
            select a from Appointment a
            where a.status = :status and a.holdExpireAt is not null and a.holdExpireAt <= :time
            """)
    List<Appointment> findUnpaidDue(@Param("status") VisitStatus status, @Param("time") LocalDateTime time);

    @Query("""
            select a from Appointment a
            where (:date is null or a.workDate = :date)
              and (:status is null or a.status = :status)
              and (:departmentId is null or a.departmentId = :departmentId)
              and (:doctorId is null or a.doctorId = :doctorId)
            order by a.createdAt desc
            """)
    List<Appointment> search(@Param("date") LocalDate date, @Param("status") VisitStatus status,
                             @Param("departmentId") Long departmentId, @Param("doctorId") Long doctorId);
}
