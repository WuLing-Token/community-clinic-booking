package com.clinic.appointment.repo;

import com.clinic.appointment.domain.ClinicSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ClinicScheduleRepository extends JpaRepository<ClinicSchedule, Long> {

    Optional<ClinicSchedule> findByDoctorIdAndWorkDateAndPeriod(Long doctorId, LocalDate workDate, String period);

    List<ClinicSchedule> findByDoctorIdAndWorkDateBetweenOrderByWorkDateAscPeriodAsc(Long doctorId, LocalDate from, LocalDate to);

    List<ClinicSchedule> findByDepartmentIdAndWorkDateBetweenAndStatusOrderByWorkDateAscPeriodAsc(
            Long departmentId, LocalDate from, LocalDate to, String status);

    List<ClinicSchedule> findByWorkDateBetweenOrderByWorkDateAscIdAsc(LocalDate from, LocalDate to);

    long countByWorkDateBetween(LocalDate from, LocalDate to);
}
