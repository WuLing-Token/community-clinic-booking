package com.clinic.appointment.service;

import com.clinic.appointment.common.Labels;
import com.clinic.appointment.common.QueuePositions;
import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.ClinicMessage;
import com.clinic.appointment.domain.ClinicSchedule;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.Department;
import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.domain.ScheduleTemplate;
import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.domain.Visitor;
import com.clinic.appointment.dto.Views.AppointmentView;
import com.clinic.appointment.dto.Views.DepartmentView;
import com.clinic.appointment.dto.Views.DoctorView;
import com.clinic.appointment.dto.Views.MessageView;
import com.clinic.appointment.dto.Views.QueueView;
import com.clinic.appointment.dto.Views.ScheduleView;
import com.clinic.appointment.dto.Views.SlotView;
import com.clinic.appointment.dto.Views.TemplateView;
import com.clinic.appointment.dto.Views.VisitorView;
import com.clinic.appointment.repo.AppointmentRepository;
import com.clinic.appointment.repo.ClinicSlotRepository;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 把实体收成契约里的响应对象。列表场景按主键批量加载，避免逐条查库。
 */
@Service
public class ViewAssembler {

    private final DepartmentRepository departments;
    private final DoctorRepository doctors;
    private final UserAccountRepository users;
    private final ClinicSlotRepository slots;
    private final AppointmentRepository appointments;
    private final Clock clock;

    public ViewAssembler(DepartmentRepository departments, DoctorRepository doctors, UserAccountRepository users,
                         ClinicSlotRepository slots, AppointmentRepository appointments, Clock clock) {
        this.departments = departments;
        this.doctors = doctors;
        this.users = users;
        this.slots = slots;
        this.appointments = appointments;
        this.clock = clock;
    }

    public DepartmentView department(Department row, long doctorCount) {
        return new DepartmentView(row.getId(), row.getName(), row.getCode(), empty(row.getDescription()),
                empty(row.getLocation()), row.getRegFee(), row.getSortOrder(), row.getEnabled(), doctorCount);
    }

    public DoctorView doctor(Doctor row, UserAccount user, Department department) {
        return new DoctorView(row.getId(), row.getUserId(), user == null ? "" : user.getUsername(),
                user == null ? "" : user.getRealName(), user == null ? null : user.getPhone(),
                row.getDepartmentId(), department == null ? "" : department.getName(),
                empty(row.getTitle()), empty(row.getSpecialty()), empty(row.getIntroduction()), row.getEnabled());
    }

    public TemplateView template(ScheduleTemplate row, String doctorName, String departmentName) {
        return new TemplateView(row.getId(), row.getDoctorId(), doctorName, row.getDepartmentId(), departmentName,
                row.getWeekday(), Labels.weekday(row.getWeekday()), row.getPeriod(), Labels.period(row.getPeriod()),
                row.getStartTime(), row.getEndTime(), row.getSlotMinutes(), row.getCapacity(), row.getEnabled());
    }

    public List<ScheduleView> schedules(List<ClinicSchedule> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, Department> deptMap = index(departments.findAllById(rows.stream().map(ClinicSchedule::getDepartmentId).distinct().toList()), Department::getId);
        Map<Long, Doctor> doctorMap = index(doctors.findAllById(rows.stream().map(ClinicSchedule::getDoctorId).distinct().toList()), Doctor::getId);
        Map<Long, UserAccount> userMap = index(users.findAllById(doctorMap.values().stream().map(Doctor::getUserId).distinct().toList()), UserAccount::getId);
        List<Long> scheduleIds = rows.stream().map(ClinicSchedule::getId).toList();
        Map<Long, List<ClinicSlot>> slotMap = slots.findByScheduleIdInOrderBySlotIndexAsc(scheduleIds).stream()
                .collect(Collectors.groupingBy(ClinicSlot::getScheduleId));
        LocalDateTime now = LocalDateTime.now(clock);
        List<ScheduleView> views = new ArrayList<>();
        for (ClinicSchedule row : rows) {
            Doctor doctor = doctorMap.get(row.getDoctorId());
            UserAccount user = doctor == null ? null : userMap.get(doctor.getUserId());
            Department department = deptMap.get(row.getDepartmentId());
            List<SlotView> slotViews = slotMap.getOrDefault(row.getId(), List.of()).stream()
                    .map(slot -> slotView(row, slot, now))
                    .toList();
            views.add(new ScheduleView(row.getId(), row.getDoctorId(), user == null ? "" : user.getRealName(),
                    doctor == null ? "" : empty(doctor.getTitle()), row.getDepartmentId(),
                    department == null ? "" : department.getName(), department == null ? "" : empty(department.getLocation()),
                    row.getWorkDate(), row.getPeriod(), Labels.period(row.getPeriod()), row.getStatus(), slotViews));
        }
        return views;
    }

    public VisitorView visitor(Visitor row, long noShowCount) {
        return new VisitorView(row.getId(), row.getName(), row.getRelationship(), row.getSex(), row.getAge(),
                row.getPhone(), row.getIdCard(), Boolean.TRUE.equals(row.getChronicFlag()),
                Labels.splitTags(row.getChronicTags()), empty(row.getChronicNote()), noShowCount);
    }

    public AppointmentView appointment(Appointment row) {
        QueuePositions.Snapshot snap = null;
        if (row.getStatus() == VisitStatus.CHECKED_IN) {
            List<Appointment> peers = appointments.findByDoctorIdAndWorkDateOrderByQueueNoAscIdAsc(row.getDoctorId(), row.getWorkDate())
                    .stream().filter(peer -> row.getPeriod().equals(peer.getPeriod())).toList();
            snap = QueuePositions.of(row, peers);
        }
        return appointment(row, snap);
    }

    public List<AppointmentView> appointments(List<Appointment> rows) {
        return rows.stream().map(this::appointment).toList();
    }

    public AppointmentView appointment(Appointment row, QueuePositions.Snapshot snap) {
        Department department = departments.findById(row.getDepartmentId()).orElse(null);
        Doctor doctor = doctors.findById(row.getDoctorId()).orElse(null);
        UserAccount user = doctor == null ? null : users.findById(doctor.getUserId()).orElse(null);
        boolean chronic = Boolean.TRUE.equals(row.getChronicRevisit());
        Integer ahead = null;
        Integer currentNo = null;
        if (row.getStatus() == VisitStatus.CHECKED_IN && snap != null) {
            ahead = snap.aheadCount();
            currentNo = snap.currentQueueNo();
        }
        return new AppointmentView(row.getId(), row.getAppointmentNo(), row.getVisitorId(), row.getVisitorName(),
                row.getVisitorSex(), row.getVisitorAge(), chronic, Labels.splitTags(row.getChronicTags()), chronic,
                row.getDepartmentId(), department == null ? "" : department.getName(),
                department == null ? "" : empty(department.getLocation()), row.getDoctorId(),
                user == null ? "" : user.getRealName(), doctor == null ? "" : empty(doctor.getTitle()),
                row.getWorkDate(), row.getPeriod(), Labels.period(row.getPeriod()), row.getVisitTime(),
                row.getVisitEndTime(), row.getQueueNo(), row.getStatus().name(), Labels.visit(row.getStatus()),
                row.getRegFee(), row.getPayStatus().name(), Labels.pay(row.getPayStatus()), row.getHoldExpireAt(),
                row.getSymptomText(), row.getUrgency() == null ? null : row.getUrgency().name(),
                row.getUrgency() == null ? null : Labels.urgency(row.getUrgency()), row.getDiagnosis(),
                row.getFollowUpDate(), Boolean.TRUE.equals(row.getPassed()), row.getCancelReason(),
                row.getCheckInAt(), row.getCalledAt(), row.getFinishedAt(), row.getCreatedAt(), ahead, currentNo);
    }

    public MessageView message(ClinicMessage row) {
        return new MessageView(row.getId(), row.getType(), Labels.messageType(row.getType()), row.getTitle(),
                row.getContent(), row.getStatus(), Boolean.TRUE.equals(row.getReadFlag()), row.getPlanTime(),
                row.getSentTime(), row.getAppointmentId());
    }

    public QueueView queue(Appointment row, QueuePositions.Snapshot snap) {
        Department department = departments.findById(row.getDepartmentId()).orElse(null);
        Doctor doctor = doctors.findById(row.getDoctorId()).orElse(null);
        UserAccount user = doctor == null ? null : users.findById(doctor.getUserId()).orElse(null);
        return new QueueView(row.getId(), row.getStatus().name(), Labels.visit(row.getStatus()), row.getQueueNo(),
                snap == null ? null : snap.aheadCount(), snap == null ? null : snap.currentVisitorName(),
                snap == null ? null : snap.currentQueueNo(), user == null ? "" : user.getRealName(),
                department == null ? "" : department.getName(), department == null ? "" : empty(department.getLocation()),
                Boolean.TRUE.equals(row.getPassed()));
    }

    private SlotView slotView(ClinicSchedule schedule, ClinicSlot slot, LocalDateTime now) {
        int booked = slot.getBookedCount() == null ? 0 : slot.getBookedCount();
        int capacity = slot.getCapacity() == null ? 0 : slot.getCapacity();
        int remaining = Math.max(0, capacity - booked);
        LocalDateTime end = LocalDateTime.of(schedule.getWorkDate(), slot.getEndTime());
        return new SlotView(slot.getId(), slot.getSlotIndex(), slot.getStartTime(), slot.getEndTime(),
                capacity, booked, remaining, !end.isAfter(now));
    }

    private static String empty(String value) {
        return value == null ? "" : value;
    }

    private static <T, K> Map<K, T> index(Iterable<T> rows, Function<T, K> key) {
        Map<K, T> map = new HashMap<>();
        for (T row : rows) {
            map.put(key.apply(row), row);
        }
        return map;
    }
}
