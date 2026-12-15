package com.clinic.appointment.repo;

import com.clinic.appointment.domain.ScheduleTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ScheduleTemplateRepository extends JpaRepository<ScheduleTemplate, Long> {

    List<ScheduleTemplate> findAllByOrderByDoctorIdAscWeekdayAscPeriodAsc();

    List<ScheduleTemplate> findByEnabledTrue();

    Optional<ScheduleTemplate> findByDoctorIdAndWeekdayAndPeriod(Long doctorId, Integer weekday, String period);

    List<ScheduleTemplate> findByDoctorIdAndEnabledTrue(Long doctorId);

    List<ScheduleTemplate> findByDoctorIdOrderByWeekdayAscPeriodAsc(Long doctorId);
}
