package com.clinic.appointment.service;

import com.clinic.appointment.common.AfterCommit;
import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.common.QueuePositions;
import com.clinic.appointment.config.ClinicProperties;
import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.Department;
import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.domain.NoShowRecord;
import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.dto.Requests.CompleteRequest;
import com.clinic.appointment.dto.Views.AppointmentView;
import com.clinic.appointment.dto.Views.QueueView;
import com.clinic.appointment.dto.Views.TodayView;
import com.clinic.appointment.repo.AppointmentRepository;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.NoShowRecordRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import com.clinic.appointment.security.SecurityUtils;
import com.clinic.appointment.visit.VisitStateMachine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 签到、叫号、过号、完成和爽约。排队操作先锁医生账号，再锁挂号。
 */
@Service
public class VisitFlowService {

    private static final Set<VisitStatus> QUEUE_EXCLUDED = EnumSet.of(
            VisitStatus.CANCELLED, VisitStatus.UNPAID, VisitStatus.NO_SHOW);

    private static final Comparator<Appointment> DISPLAY_ORDER = Comparator
            .comparingInt((Appointment row) -> "AM".equals(row.getPeriod()) ? 0 : 1)
            .thenComparingInt(row -> row.getQueueNo() == null ? 1 : 0)
            .thenComparingInt(row -> row.getQueueNo() == null ? Integer.MAX_VALUE : row.getQueueNo())
            .thenComparing(Appointment::getVisitTime)
            .thenComparing(Appointment::getId);

    private final AppointmentRepository appointments;
    private final DoctorRepository doctors;
    private final DepartmentRepository departments;
    private final UserAccountRepository users;
    private final NoShowRecordRepository noShows;
    private final MessageService messages;
    private final ViewAssembler assembler;
    private final SseHub sseHub;
    private final ClinicProperties properties;
    private final Clock clock;

    public VisitFlowService(AppointmentRepository appointments, DoctorRepository doctors,
                            DepartmentRepository departments, UserAccountRepository users,
                            NoShowRecordRepository noShows, MessageService messages, ViewAssembler assembler,
                            SseHub sseHub, ClinicProperties properties, Clock clock) {
        this.appointments = appointments;
        this.doctors = doctors;
        this.departments = departments;
        this.users = users;
        this.noShows = noShows;
        this.messages = messages;
        this.assembler = assembler;
        this.sseHub = sseHub;
        this.properties = properties;
        this.clock = clock;
    }

    public TodayView today(LocalDate date) {
        Doctor doctor = currentDoctor();
        LocalDate day = date == null ? LocalDate.now(clock) : date;
        List<Appointment> rows = new ArrayList<>(appointments.findByDoctorIdAndWorkDateOrderByQueueNoAscIdAsc(doctor.getId(), day));
        return buildToday(doctor, day, rows);
    }

    @Transactional
    public AppointmentView checkIn(Long id) {
        Appointment peek = appointments.findById(id).orElseThrow(() -> new BusinessException("挂号不存在"));
        if (!peek.getUserId().equals(SecurityUtils.current().userId())) {
            throw new BusinessException("挂号不存在");
        }
        Doctor doctor = doctors.findById(peek.getDoctorId()).orElseThrow(() -> new BusinessException("医生不存在"));
        users.lockById(doctor.getUserId()).orElseThrow(() -> new BusinessException("医生不存在"));
        Appointment appointment = appointments.lockById(id).orElseThrow(() -> new BusinessException("挂号不存在"));
        if (!appointment.getUserId().equals(SecurityUtils.current().userId())) {
            throw new BusinessException("挂号不存在");
        }
        if (!appointment.getWorkDate().equals(LocalDate.now(clock))) {
            throw new BusinessException("仅能在就诊当天签到");
        }
        VisitStateMachine.transit(appointment.getStatus(), VisitStatus.CHECKED_IN);
        Long maxNo = appointments.maxQueueNo(appointment.getDoctorId(), appointment.getWorkDate(),
                appointment.getPeriod(), QUEUE_EXCLUDED);
        int queueNo = (maxNo == null ? 0 : maxNo.intValue()) + 1;
        appointment.setStatus(VisitStatus.CHECKED_IN);
        appointment.setQueueNo(queueNo);
        appointment.setCheckInAt(LocalDateTime.now(clock));
        appointment.setPassed(false);
        messages.notifyCheckIn(appointment);
        publishQueue(doctor, appointment.getWorkDate());
        return assembler.appointment(appointment);
    }

    public QueueView queue(Long id) {
        Appointment appointment = appointments.findById(id).orElseThrow(() -> new BusinessException("挂号不存在"));
        if (!appointment.getUserId().equals(SecurityUtils.current().userId())) {
            throw new BusinessException("挂号不存在");
        }
        List<Appointment> peers = appointments.findByDoctorIdAndWorkDateOrderByQueueNoAscIdAsc(
                        appointment.getDoctorId(), appointment.getWorkDate()).stream()
                .filter(row -> appointment.getPeriod().equals(row.getPeriod()))
                .toList();
        QueuePositions.Snapshot snap = QueuePositions.of(appointment, peers);
        if (appointment.getStatus() != VisitStatus.CHECKED_IN) {
            snap = new QueuePositions.Snapshot(null, snap.currentQueueNo(), snap.currentVisitorName());
        }
        return assembler.queue(appointment, snap);
    }

    @Transactional
    public AppointmentView callNext() {
        Doctor doctor = lockDoctor();
        LocalDate today = LocalDate.now(clock);
        List<Appointment> day = appointments.findByDoctorIdAndWorkDateOrderByQueueNoAscIdAsc(doctor.getId(), today);
        if (day.stream().anyMatch(row -> row.getStatus() == VisitStatus.IN_VISIT)) {
            throw new BusinessException("请先完成或过号当前患者");
        }
        List<Appointment> waiting = day.stream()
                .filter(row -> row.getStatus() == VisitStatus.CHECKED_IN)
                .sorted(QueuePositions.CALL_ORDER)
                .toList();
        if (waiting.isEmpty()) {
            throw new BusinessException("当前没有候诊患者");
        }
        Appointment next = appointments.lockById(waiting.get(0).getId()).orElseThrow(() -> new BusinessException("挂号不存在"));
        VisitStateMachine.transit(next.getStatus(), VisitStatus.IN_VISIT);
        next.setStatus(VisitStatus.IN_VISIT);
        next.setPassed(false);
        next.setCalledAt(LocalDateTime.now(clock));
        messages.notifyCall(next);
        if (waiting.size() > 1) {
            messages.notifySoon(waiting.get(1));
        }
        publishQueue(doctor, today);
        return assembler.appointment(next);
    }

    @Transactional
    public AppointmentView recall() {
        Doctor doctor = lockDoctor();
        LocalDate today = LocalDate.now(clock);
        Appointment current = requireInVisit(doctor, today);
        current.setCalledAt(LocalDateTime.now(clock));
        messages.notifyCall(current);
        publishQueue(doctor, today);
        return assembler.appointment(current);
    }

    @Transactional
    public AppointmentView skip() {
        Doctor doctor = lockDoctor();
        LocalDate today = LocalDate.now(clock);
        Appointment current = requireInVisit(doctor, today);
        VisitStateMachine.transit(current.getStatus(), VisitStatus.CHECKED_IN);
        current.setStatus(VisitStatus.CHECKED_IN);
        current.setPassed(true);
        messages.notifyPassed(current);
        publishQueue(doctor, today);
        return assembler.appointment(current);
    }

    @Transactional
    public AppointmentView complete(CompleteRequest request) {
        Doctor doctor = lockDoctor();
        Appointment appointment = appointments.lockById(request.appointmentId())
                .orElseThrow(() -> new BusinessException("挂号不存在"));
        if (!doctor.getId().equals(appointment.getDoctorId())) {
            throw new BusinessException("挂号不存在");
        }
        VisitStateMachine.transit(appointment.getStatus(), VisitStatus.COMPLETED);
        appointment.setStatus(VisitStatus.COMPLETED);
        appointment.setDiagnosis(request.diagnosis().trim());
        appointment.setFinishedAt(LocalDateTime.now(clock));
        if (Boolean.TRUE.equals(appointment.getChronicRevisit())) {
            LocalDate followUp = request.followUpDate() != null
                    ? request.followUpDate()
                    : LocalDate.now(clock).plusDays(properties.followUp().defaultDays());
            appointment.setFollowUpDate(followUp);
            messages.ensureFollowUp(appointment);
        } else if (request.followUpDate() != null) {
            appointment.setFollowUpDate(request.followUpDate());
        }
        messages.notifyCompleted(appointment);
        publishQueue(doctor, appointment.getWorkDate());
        return assembler.appointment(appointment);
    }

    @Transactional
    public AppointmentView markNoShow(Long appointmentId) {
        Doctor doctor = lockDoctor();
        Appointment appointment = appointments.lockById(appointmentId).orElseThrow(() -> new BusinessException("挂号不存在"));
        if (!doctor.getId().equals(appointment.getDoctorId())) {
            throw new BusinessException("挂号不存在");
        }
        applyNoShow(appointment, "医生标记爽约");
        publishQueue(doctor, appointment.getWorkDate());
        return assembler.appointment(appointment);
    }

    /**
     * 时段结束后仍未签到的已预约挂号，过宽限时间记为爽约。不归还号源。
     */
    @Transactional
    public int markNoShows() {
        LocalDateTime now = LocalDateTime.now(clock);
        int grace = properties.booking().noshowGraceMinutes();
        int count = 0;
        for (Appointment stale : appointments.findByStatus(VisitStatus.BOOKED)) {
            LocalDateTime deadline = LocalDateTime.of(stale.getWorkDate(), stale.getVisitEndTime()).plusMinutes(grace);
            if (now.isBefore(deadline)) {
                continue;
            }
            Appointment appointment = appointments.lockById(stale.getId()).orElse(null);
            if (appointment == null || appointment.getStatus() != VisitStatus.BOOKED) {
                continue;
            }
            applyNoShow(appointment, "时段结束未签到");
            doctors.findById(appointment.getDoctorId()).ifPresent(doctor -> publishQueue(doctor, appointment.getWorkDate()));
            count++;
        }
        return count;
    }

    private void applyNoShow(Appointment appointment, String reason) {
        VisitStateMachine.transit(appointment.getStatus(), VisitStatus.NO_SHOW);
        appointment.setStatus(VisitStatus.NO_SHOW);
        if (!noShows.existsByAppointmentId(appointment.getId())) {
            NoShowRecord record = new NoShowRecord();
            record.setAppointmentId(appointment.getId());
            record.setUserId(appointment.getUserId());
            record.setVisitorId(appointment.getVisitorId());
            record.setDoctorId(appointment.getDoctorId());
            record.setDepartmentId(appointment.getDepartmentId());
            record.setWorkDate(appointment.getWorkDate());
            record.setReason(reason);
            noShows.save(record);
        }
        messages.cancelPending(appointment.getId());
        messages.notifyNoShow(appointment);
    }

    private TodayView buildToday(Doctor doctor, LocalDate day, List<Appointment> rows) {
        UserAccount user = users.findById(doctor.getUserId()).orElse(null);
        Department department = departments.findById(doctor.getDepartmentId()).orElse(null);
        List<Appointment> visible = rows.stream()
                .filter(row -> row.getStatus() != VisitStatus.CANCELLED && row.getStatus() != VisitStatus.UNPAID)
                .sorted(DISPLAY_ORDER)
                .toList();
        Map<String, List<Appointment>> byPeriod = rows.stream().collect(Collectors.groupingBy(Appointment::getPeriod));
        List<AppointmentView> items = new ArrayList<>();
        AppointmentView inVisit = null;
        for (Appointment row : visible) {
            QueuePositions.Snapshot snap = QueuePositions.of(row, byPeriod.getOrDefault(row.getPeriod(), List.of()));
            AppointmentView view = assembler.appointment(row, snap);
            items.add(view);
            if (row.getStatus() == VisitStatus.IN_VISIT && inVisit == null) {
                inVisit = view;
            }
        }
        return new TodayView(day, doctor.getId(), user == null ? "" : user.getRealName(),
                department == null ? "" : department.getName(),
                count(rows, VisitStatus.CHECKED_IN), inVisit, count(rows, VisitStatus.COMPLETED),
                count(rows, VisitStatus.BOOKED), count(rows, VisitStatus.NO_SHOW), items);
    }

    private Appointment requireInVisit(Doctor doctor, LocalDate day) {
        List<Appointment> rows = appointments.findByDoctorIdAndWorkDateAndStatus(doctor.getId(), day, VisitStatus.IN_VISIT);
        if (rows.isEmpty()) {
            throw new BusinessException("当前没有就诊中的患者");
        }
        return appointments.lockById(rows.get(0).getId()).orElseThrow(() -> new BusinessException("挂号不存在"));
    }

    private Doctor lockDoctor() {
        Doctor doctor = currentDoctor();
        users.lockById(doctor.getUserId()).orElseThrow(() -> new BusinessException("医生不存在"));
        return doctor;
    }

    private Doctor currentDoctor() {
        return doctors.findByUserId(SecurityUtils.current().userId())
                .orElseThrow(() -> new BusinessException("医生档案不存在"));
    }

    private void publishQueue(Doctor doctor, LocalDate day) {
        List<Appointment> rows = appointments.findByDoctorIdAndWorkDateOrderByQueueNoAscIdAsc(doctor.getId(), day);
        Set<Long> userIds = new LinkedHashSet<>();
        userIds.add(doctor.getUserId());
        for (Appointment row : rows) {
            if (row.getStatus() == VisitStatus.BOOKED || row.getStatus() == VisitStatus.CHECKED_IN
                    || row.getStatus() == VisitStatus.IN_VISIT) {
                userIds.add(row.getUserId());
            }
        }
        AfterCommit.run(() -> sseHub.pushQueue(userIds, doctor.getId(), day));
    }

    private static long count(List<Appointment> rows, VisitStatus status) {
        return rows.stream().filter(row -> row.getStatus() == status).count();
    }
}
