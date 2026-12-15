package com.clinic.appointment.service;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.domain.Department;
import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.UserRole;
import com.clinic.appointment.dto.Requests.DepartmentRequest;
import com.clinic.appointment.dto.Requests.DoctorCreateRequest;
import com.clinic.appointment.dto.Requests.DoctorUpdateRequest;
import com.clinic.appointment.dto.Views.DepartmentView;
import com.clinic.appointment.dto.Views.DoctorView;
import com.clinic.appointment.dto.Views.UserRow;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.NoShowRecordRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import com.clinic.appointment.security.SecurityUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AdminDirectoryService {

    private final DepartmentRepository departments;
    private final DoctorRepository doctors;
    private final UserAccountRepository users;
    private final NoShowRecordRepository noShows;
    private final PasswordEncoder passwordEncoder;
    private final ViewAssembler assembler;

    public AdminDirectoryService(DepartmentRepository departments, DoctorRepository doctors, UserAccountRepository users,
                                 NoShowRecordRepository noShows, PasswordEncoder passwordEncoder, ViewAssembler assembler) {
        this.departments = departments;
        this.doctors = doctors;
        this.users = users;
        this.noShows = noShows;
        this.passwordEncoder = passwordEncoder;
        this.assembler = assembler;
    }

    public List<DepartmentView> departments() {
        Map<Long, Long> counts = doctors.findAllByOrderByIdAsc().stream()
                .collect(Collectors.groupingBy(Doctor::getDepartmentId, Collectors.counting()));
        return departments.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(row -> assembler.department(row, counts.getOrDefault(row.getId(), 0L)))
                .toList();
    }

    @Transactional
    public DepartmentView createDepartment(DepartmentRequest request) {
        if (departments.findByCode(request.code().trim()).isPresent()) {
            throw new BusinessException("科室编码已存在");
        }
        Department department = new Department();
        applyDepartment(department, request);
        return assembler.department(departments.save(department), 0);
    }

    @Transactional
    public DepartmentView updateDepartment(Long id, DepartmentRequest request) {
        Department department = departments.findById(id).orElseThrow(() -> new BusinessException("科室不存在"));
        departments.findByCode(request.code().trim())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BusinessException("科室编码已存在");
                });
        applyDepartment(department, request);
        long count = doctors.findAllByOrderByIdAsc().stream().filter(row -> id.equals(row.getDepartmentId())).count();
        return assembler.department(department, count);
    }

    @Transactional
    public void disableDepartment(Long id) {
        Department department = departments.findById(id).orElseThrow(() -> new BusinessException("科室不存在"));
        department.setEnabled(false);
    }

    public List<DoctorView> doctors() {
        return doctors.findAllByOrderByIdAsc().stream().map(this::doctorView).toList();
    }

    @Transactional
    public DoctorView createDoctor(DoctorCreateRequest request) {
        if (!request.username().matches("^[A-Za-z0-9_]+$")) {
            throw new BusinessException("用户名只能包含字母、数字和下划线");
        }
        if (users.findByUsername(request.username()).isPresent()) {
            throw new BusinessException("用户名已存在");
        }
        Department department = departments.findById(request.departmentId()).orElseThrow(() -> new BusinessException("科室不存在"));
        UserAccount user = new UserAccount();
        user.setUsername(request.username().trim());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(UserRole.DOCTOR);
        user.setRealName(request.realName().trim());
        user.setPhone(blank(request.phone()));
        user.setStatus("ACTIVE");
        users.save(user);
        Doctor doctor = new Doctor();
        doctor.setUserId(user.getId());
        doctor.setDepartmentId(department.getId());
        doctor.setTitle(blank(request.title()));
        doctor.setSpecialty(blank(request.specialty()));
        doctor.setIntroduction(blank(request.introduction()));
        doctor.setEnabled(true);
        doctors.save(doctor);
        return assembler.doctor(doctor, user, department);
    }

    @Transactional
    public DoctorView updateDoctor(Long id, DoctorUpdateRequest request) {
        Doctor doctor = doctors.findById(id).orElseThrow(() -> new BusinessException("医生不存在"));
        Department department = departments.findById(request.departmentId()).orElseThrow(() -> new BusinessException("科室不存在"));
        UserAccount user = users.findById(doctor.getUserId()).orElseThrow(() -> new BusinessException("医生账号不存在"));
        user.setRealName(request.realName().trim());
        user.setPhone(blank(request.phone()));
        doctor.setDepartmentId(department.getId());
        doctor.setTitle(blank(request.title()));
        doctor.setSpecialty(blank(request.specialty()));
        doctor.setIntroduction(blank(request.introduction()));
        doctor.setEnabled(Boolean.TRUE.equals(request.enabled()));
        return assembler.doctor(doctor, user, department);
    }

    @Transactional
    public void disableDoctor(Long id) {
        Doctor doctor = doctors.findById(id).orElseThrow(() -> new BusinessException("医生不存在"));
        doctor.setEnabled(false);
    }

    public List<UserRow> users(String role, String keyword) {
        UserRole parsed = null;
        if (role != null && !role.isBlank()) {
            try {
                parsed = UserRole.valueOf(role.trim());
            } catch (IllegalArgumentException ex) {
                throw new BusinessException("角色不正确");
            }
        }
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        return users.search(parsed, kw).stream().map(user -> new UserRow(user.getId(), user.getUsername(),
                user.getRealName(), user.getRole().name(), user.getPhone(), user.getSex(), user.getAge(),
                user.getStatus(), noShows.countByUserId(user.getId()))).toList();
    }

    @Transactional
    public UserRow updateStatus(Long id, String status) {
        if (!"ACTIVE".equals(status) && !"DISABLED".equals(status)) {
            throw new BusinessException("状态只能是 ACTIVE 或 DISABLED");
        }
        if (id.equals(SecurityUtils.current().userId()) && "DISABLED".equals(status)) {
            throw new BusinessException("不能停用当前登录账号");
        }
        UserAccount user = users.findById(id).orElseThrow(() -> new BusinessException("用户不存在"));
        user.setStatus(status);
        return new UserRow(user.getId(), user.getUsername(), user.getRealName(), user.getRole().name(),
                user.getPhone(), user.getSex(), user.getAge(), user.getStatus(), noShows.countByUserId(user.getId()));
    }

    private DoctorView doctorView(Doctor doctor) {
        Department department = departments.findById(doctor.getDepartmentId()).orElse(null);
        UserAccount user = users.findById(doctor.getUserId()).orElse(null);
        return assembler.doctor(doctor, user, department);
    }

    private void applyDepartment(Department department, DepartmentRequest request) {
        if (request.regFee().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("挂号费不能为负数");
        }
        department.setName(request.name().trim());
        department.setCode(request.code().trim());
        department.setDescription(blank(request.description()));
        department.setLocation(blank(request.location()));
        department.setRegFee(request.regFee().setScale(2, RoundingMode.HALF_UP));
        department.setSortOrder(request.sortOrder());
        department.setEnabled(Boolean.TRUE.equals(request.enabled()));
    }

    private static String blank(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
