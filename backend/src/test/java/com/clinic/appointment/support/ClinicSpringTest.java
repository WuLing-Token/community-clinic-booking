package com.clinic.appointment.support;

import com.clinic.appointment.domain.ClinicSchedule;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.Department;
import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.UserRole;
import com.clinic.appointment.domain.Visitor;
import com.clinic.appointment.repo.ClinicScheduleRepository;
import com.clinic.appointment.repo.ClinicSlotRepository;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import com.clinic.appointment.repo.VisitorRepository;
import com.clinic.appointment.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@SpringBootTest(properties = {
        "clinic.scheduling.enabled=false",
        "logging.level.root=WARN"
})
@Import(TestClockConfig.class)
@AutoConfigureMockMvc
public abstract class ClinicSpringTest {

    @Autowired
    protected AdjustableClock clock;
    @Autowired
    protected DepartmentRepository departments;
    @Autowired
    protected DoctorRepository doctors;
    @Autowired
    protected UserAccountRepository users;
    @Autowired
    protected VisitorRepository visitors;
    @Autowired
    protected ClinicScheduleRepository schedules;
    @Autowired
    protected ClinicSlotRepository slots;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    @BeforeEach
    void resetClockAndSecurity() {
        clock.setInstant(Instant.parse("2026-12-15T01:00:00Z"));
        SecurityContextHolder.clearContext();
    }

    protected void login(UserAccount user) {
        AuthUser authUser = new AuthUser(user.getId(), user.getUsername(), user.getRole().name(), user.getRealName());
        var authentication = new UsernamePasswordAuthenticationToken(authUser, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    protected OpenedClinic openClinic(LocalDate date, int capacity, int slotCount) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Department department = new Department();
        department.setName("测试科" + suffix);
        department.setCode("T" + suffix);
        department.setLocation("测试楼");
        department.setDescription("");
        department.setRegFee(new BigDecimal("10.00"));
        department.setSortOrder(9);
        department.setEnabled(true);
        departments.save(department);

        UserAccount doctorUser = account("d" + suffix, "医生" + suffix, UserRole.DOCTOR);
        Doctor doctor = new Doctor();
        doctor.setUserId(doctorUser.getId());
        doctor.setDepartmentId(department.getId());
        doctor.setTitle("主治医师");
        doctor.setSpecialty("测试");
        doctor.setIntroduction("");
        doctor.setEnabled(true);
        doctors.save(doctor);

        UserAccount patient = account("p" + suffix, "患者" + suffix, UserRole.PATIENT);
        Visitor visitor = new Visitor();
        visitor.setUserId(patient.getId());
        visitor.setName(patient.getRealName());
        visitor.setRelationship("本人");
        visitor.setSex("男");
        visitor.setAge(40);
        visitor.setPhone("13900000000");
        visitor.setChronicFlag(false);
        visitors.save(visitor);

        ClinicSchedule schedule = new ClinicSchedule();
        schedule.setDoctorId(doctor.getId());
        schedule.setDepartmentId(department.getId());
        schedule.setWorkDate(date);
        schedule.setPeriod("AM");
        schedule.setStartTime(LocalTime.of(8, 0));
        schedule.setEndTime(LocalTime.of(8, 0).plusMinutes(30L * slotCount));
        schedule.setStatus("PUBLISHED");
        schedules.save(schedule);

        List<ClinicSlot> opened = new ArrayList<>();
        for (int i = 0; i < slotCount; i++) {
            ClinicSlot slot = new ClinicSlot();
            slot.setScheduleId(schedule.getId());
            slot.setSlotIndex(i + 1);
            slot.setStartTime(LocalTime.of(8, 0).plusMinutes(30L * i));
            slot.setEndTime(LocalTime.of(8, 0).plusMinutes(30L * (i + 1)));
            slot.setCapacity(capacity);
            slot.setBookedCount(0);
            opened.add(slots.save(slot));
        }
        return new OpenedClinic(department, doctorUser, doctor, patient, visitor, schedule, opened);
    }

    protected UserAccount account(String username, String realName, UserRole role) {
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("secret12"));
        user.setRole(role);
        user.setRealName(realName);
        user.setStatus("ACTIVE");
        return users.save(user);
    }

    public record OpenedClinic(Department department, UserAccount doctorUser, Doctor doctor, UserAccount patient,
                               Visitor visitor, ClinicSchedule schedule, List<ClinicSlot> slots) {
    }
}
