package com.clinic.appointment.service;

import com.clinic.appointment.common.DateRanges;
import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.Department;
import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.domain.NoShowRecord;
import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.dto.Views.AppointmentView;
import com.clinic.appointment.dto.Views.NoShowView;
import com.clinic.appointment.repo.AppointmentRepository;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.NoShowRecordRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class AdminQueryService {

    private final AppointmentRepository appointments;
    private final NoShowRecordRepository noShows;
    private final DepartmentRepository departments;
    private final DoctorRepository doctors;
    private final UserAccountRepository users;
    private final ViewAssembler assembler;
    private final Clock clock;

    public AdminQueryService(AppointmentRepository appointments, NoShowRecordRepository noShows,
                             DepartmentRepository departments, DoctorRepository doctors, UserAccountRepository users,
                             ViewAssembler assembler, Clock clock) {
        this.appointments = appointments;
        this.noShows = noShows;
        this.departments = departments;
        this.doctors = doctors;
        this.users = users;
        this.assembler = assembler;
        this.clock = clock;
    }

    public List<AppointmentView> appointments(LocalDate date, VisitStatus status, Long departmentId, Long doctorId) {
        return assembler.appointments(appointments.search(date, status, departmentId, doctorId));
    }

    public List<NoShowView> noShows(LocalDate from, LocalDate to, Long departmentId) {
        DateRanges.Range range = DateRanges.ending(from, to, LocalDate.now(clock), 90);
        List<NoShowRecord> rows = departmentId == null
                ? noShows.findByWorkDateBetweenOrderByRecordedAtDesc(range.from(), range.to())
                : noShows.findByDepartmentIdAndWorkDateBetweenOrderByRecordedAtDesc(departmentId, range.from(), range.to());
        List<NoShowView> views = new ArrayList<>();
        for (NoShowRecord row : rows) {
            Appointment appointment = appointments.findById(row.getAppointmentId()).orElse(null);
            Doctor doctor = doctors.findById(row.getDoctorId()).orElse(null);
            UserAccount user = doctor == null ? null : users.findById(doctor.getUserId()).orElse(null);
            Department department = departments.findById(row.getDepartmentId()).orElse(null);
            views.add(new NoShowView(row.getId(), row.getAppointmentId(),
                    appointment == null ? "" : appointment.getAppointmentNo(),
                    appointment == null ? "" : appointment.getVisitorName(),
                    user == null ? "" : user.getRealName(),
                    department == null ? "" : department.getName(),
                    row.getWorkDate(), row.getReason(), row.getRecordedAt()));
        }
        return views;
    }
}
