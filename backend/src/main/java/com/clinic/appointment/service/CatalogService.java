package com.clinic.appointment.service;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.domain.Department;
import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.dto.Views.DepartmentView;
import com.clinic.appointment.dto.Views.DoctorView;
import com.clinic.appointment.dto.Views.ScheduleView;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 登录后可浏览的已发布号源目录。
 */
@Service
public class CatalogService {

    private final DepartmentRepository departments;
    private final DoctorRepository doctors;
    private final UserAccountRepository users;
    private final ScheduleAdminService schedules;
    private final ViewAssembler assembler;

    public CatalogService(DepartmentRepository departments, DoctorRepository doctors, UserAccountRepository users,
                          ScheduleAdminService schedules, ViewAssembler assembler) {
        this.departments = departments;
        this.doctors = doctors;
        this.users = users;
        this.schedules = schedules;
        this.assembler = assembler;
    }

    public List<DepartmentView> departments() {
        Map<Long, Long> counts = doctors.findByEnabledTrueOrderByIdAsc().stream()
                .collect(Collectors.groupingBy(Doctor::getDepartmentId, Collectors.counting()));
        return departments.findByEnabledTrueOrderBySortOrderAscIdAsc().stream()
                .map(row -> assembler.department(row, counts.getOrDefault(row.getId(), 0L)))
                .toList();
    }

    public List<DoctorView> doctorsOf(Long departmentId) {
        Department department = departments.findById(departmentId).orElseThrow(() -> new BusinessException("科室不存在"));
        if (!Boolean.TRUE.equals(department.getEnabled())) {
            return List.of();
        }
        return doctors.findByDepartmentIdAndEnabledTrueOrderByIdAsc(departmentId).stream()
                .map(row -> assembler.doctor(row, users.findById(row.getUserId()).orElse(null), department))
                .toList();
    }

    public DoctorView doctor(Long id) {
        Doctor doctor = doctors.findById(id).filter(row -> Boolean.TRUE.equals(row.getEnabled()))
                .orElseThrow(() -> new BusinessException("医生不存在"));
        Department department = departments.findById(doctor.getDepartmentId()).orElse(null);
        return assembler.doctor(doctor, users.findById(doctor.getUserId()).orElse(null), department);
    }

    public List<ScheduleView> doctorSchedules(Long doctorId, LocalDate from, LocalDate to) {
        if (doctors.findById(doctorId).filter(row -> Boolean.TRUE.equals(row.getEnabled())).isEmpty()) {
            throw new BusinessException("医生不存在");
        }
        return schedules.list(from, to, null, doctorId, "PUBLISHED");
    }

    public List<ScheduleView> departmentSchedules(Long departmentId, LocalDate from, LocalDate to) {
        if (departments.findById(departmentId).filter(row -> Boolean.TRUE.equals(row.getEnabled())).isEmpty()) {
            throw new BusinessException("科室不存在");
        }
        return schedules.list(from, to, departmentId, null, "PUBLISHED");
    }
}
