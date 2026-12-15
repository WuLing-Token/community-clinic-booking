package com.clinic.appointment.service;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.config.ClinicProperties;
import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.ClinicSchedule;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.Department;
import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.domain.PayStatus;
import com.clinic.appointment.domain.PaymentOrder;
import com.clinic.appointment.domain.Urgency;
import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.domain.Visitor;
import com.clinic.appointment.dto.Requests.BookRequest;
import com.clinic.appointment.dto.Views.AppointmentView;
import com.clinic.appointment.repo.AppointmentRepository;
import com.clinic.appointment.repo.ClinicScheduleRepository;
import com.clinic.appointment.repo.ClinicSlotRepository;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.NoShowRecordRepository;
import com.clinic.appointment.repo.PaymentOrderRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import com.clinic.appointment.repo.VisitorRepository;
import com.clinic.appointment.security.SecurityUtils;
import com.clinic.appointment.common.VisitSets;
import com.clinic.appointment.visit.VisitStateMachine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 预约、模拟支付、取消、改约，以及未支付超时释放号源。
 * 扣减号源先 {@code lockById} 行锁，再靠 version 乐观锁兜底。
 */
@Service
public class BookingService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE;
    private final AtomicInteger sequence = new AtomicInteger((int) (System.nanoTime() % 80000));

    private final AppointmentRepository appointments;
    private final ClinicSlotRepository slots;
    private final ClinicScheduleRepository schedules;
    private final VisitorRepository visitors;
    private final DepartmentRepository departments;
    private final DoctorRepository doctors;
    private final UserAccountRepository users;
    private final PaymentOrderRepository payments;
    private final NoShowRecordRepository noShows;
    private final MessageService messages;
    private final TriageService triage;
    private final ViewAssembler assembler;
    private final ClinicProperties properties;
    private final Clock clock;

    public BookingService(AppointmentRepository appointments, ClinicSlotRepository slots,
                          ClinicScheduleRepository schedules, VisitorRepository visitors,
                          DepartmentRepository departments, DoctorRepository doctors, UserAccountRepository users,
                          PaymentOrderRepository payments, NoShowRecordRepository noShows, MessageService messages,
                          TriageService triage, ViewAssembler assembler, ClinicProperties properties, Clock clock) {
        this.appointments = appointments;
        this.slots = slots;
        this.schedules = schedules;
        this.visitors = visitors;
        this.departments = departments;
        this.doctors = doctors;
        this.users = users;
        this.payments = payments;
        this.noShows = noShows;
        this.messages = messages;
        this.triage = triage;
        this.assembler = assembler;
        this.properties = properties;
        this.clock = clock;
    }

    public List<AppointmentView> mine(VisitStatus status) {
        Long userId = SecurityUtils.current().userId();
        return appointments.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(row -> status == null || row.getStatus() == status)
                .map(assembler::appointment)
                .toList();
    }

    public AppointmentView detail(Long id) {
        return assembler.appointment(own(id));
    }

    @Transactional
    public AppointmentView book(BookRequest request) {
        Long userId = SecurityUtils.current().userId();
        UserAccount account = users.lockById(userId).orElseThrow(() -> new BusinessException(401, "未登录或登录已过期"));
        if (!"ACTIVE".equals(account.getStatus())) {
            throw new BusinessException("账号已停用");
        }
        Visitor visitor = visitors.findByIdAndUserId(request.visitorId(), userId)
                .orElseThrow(() -> new BusinessException("就诊人不存在"));
        ClinicSlot slot = slots.lockById(request.slotId()).orElseThrow(() -> new BusinessException("号源不存在"));
        ClinicSchedule schedule = requireOpen(slot);
        Department department = requireDepartment(schedule.getDepartmentId());
        ensureNoShowAllowed(visitor.getId());
        ensureVisitorFree(visitor.getId(), slot.getId());
        ensureDayQuota(userId, schedule.getWorkDate());
        occupy(slot);

        LocalDateTime now = LocalDateTime.now(clock);
        Appointment appointment = new Appointment();
        appointment.setAppointmentNo(nextNo(schedule.getWorkDate()));
        appointment.setUserId(userId);
        appointment.setVisitorId(visitor.getId());
        appointment.setVisitorName(visitor.getName());
        appointment.setVisitorSex(visitor.getSex());
        appointment.setVisitorAge(visitor.getAge());
        appointment.setDepartmentId(schedule.getDepartmentId());
        appointment.setDoctorId(schedule.getDoctorId());
        appointment.setScheduleId(schedule.getId());
        appointment.setSlotId(slot.getId());
        appointment.setWorkDate(schedule.getWorkDate());
        appointment.setPeriod(schedule.getPeriod());
        appointment.setVisitTime(slot.getStartTime());
        appointment.setVisitEndTime(slot.getEndTime());
        appointment.setStatus(VisitStatus.UNPAID);
        appointment.setPayStatus(PayStatus.UNPAID);
        appointment.setRegFee(money(department.getRegFee()));
        appointment.setHoldExpireAt(now.plusMinutes(properties.booking().holdMinutes()));
        appointment.setPassed(false);
        boolean chronic = Boolean.TRUE.equals(visitor.getChronicFlag());
        appointment.setChronicRevisit(chronic);
        appointment.setChronicTags(chronic ? visitor.getChronicTags() : null);
        appointment.setSymptomText(blankToNull(request.symptomText()));
        appointment.setUrgency(classify(request, visitor));
        appointments.save(appointment);

        PaymentOrder order = new PaymentOrder();
        order.setAppointmentId(appointment.getId());
        order.setAmount(appointment.getRegFee());
        order.setStatus(PayStatus.UNPAID);
        order.setChannel("MOCK");
        payments.save(order);
        return assembler.appointment(appointment);
    }

    @Transactional
    public AppointmentView pay(Long id) {
        Long userId = SecurityUtils.current().userId();
        users.lockById(userId).orElseThrow(() -> new BusinessException(401, "未登录或登录已过期"));
        Appointment appointment = lockOwn(id, userId);
        if (appointment.getPayStatus() == PayStatus.PAID) {
            return assembler.appointment(appointment);
        }
        VisitStateMachine.transit(appointment.getStatus(), VisitStatus.BOOKED);
        LocalDateTime now = LocalDateTime.now(clock);
        appointment.setStatus(VisitStatus.BOOKED);
        appointment.setPayStatus(PayStatus.PAID);
        appointment.setPaidAt(now);
        appointment.setHoldExpireAt(null);
        PaymentOrder order = payments.findByAppointmentId(appointment.getId())
                .orElseThrow(() -> new BusinessException("支付单不存在"));
        order.setStatus(PayStatus.PAID);
        order.setPaidAt(now);
        messages.notifyBooked(appointment);
        messages.ensureVisitReminders(appointment, now);
        return assembler.appointment(appointment);
    }

    @Transactional
    public AppointmentView cancel(Long id, String reason) {
        Long userId = SecurityUtils.current().userId();
        users.lockById(userId).orElseThrow(() -> new BusinessException(401, "未登录或登录已过期"));
        Appointment appointment = lockOwn(id, userId);
        VisitStateMachine.transit(appointment.getStatus(), VisitStatus.CANCELLED);
        LocalDateTime now = LocalDateTime.now(clock);
        boolean paid = appointment.getPayStatus() == PayStatus.PAID;
        appointment.setStatus(VisitStatus.CANCELLED);
        appointment.setCancelReason(blankToNull(reason));
        appointment.setPayStatus(paid ? PayStatus.REFUNDED : PayStatus.CLOSED);
        PaymentOrder order = payments.findByAppointmentId(appointment.getId()).orElse(null);
        if (order != null) {
            order.setStatus(paid ? PayStatus.REFUNDED : PayStatus.CLOSED);
            if (paid) {
                order.setRefundAt(now);
            }
        }
        releaseSlot(appointment.getSlotId());
        messages.cancelPending(appointment.getId());
        if (paid) {
            messages.notifyRefund(appointment);
        } else {
            messages.notifyCancelled(appointment);
        }
        return assembler.appointment(appointment);
    }

    @Transactional
    public AppointmentView reschedule(Long id, Long slotId) {
        Long userId = SecurityUtils.current().userId();
        users.lockById(userId).orElseThrow(() -> new BusinessException(401, "未登录或登录已过期"));
        Appointment appointment = lockOwn(id, userId);
        if (appointment.getStatus() != VisitStatus.UNPAID && appointment.getStatus() != VisitStatus.BOOKED) {
            throw new BusinessException("仅待支付或已预约可以改约");
        }
        if (appointment.getSlotId().equals(slotId)) {
            return assembler.appointment(appointment);
        }
        long firstId = Math.min(appointment.getSlotId(), slotId);
        long secondId = Math.max(appointment.getSlotId(), slotId);
        ClinicSlot first = slots.lockById(firstId).orElseThrow(() -> new BusinessException("号源不存在"));
        ClinicSlot second = slots.lockById(secondId).orElseThrow(() -> new BusinessException("号源不存在"));
        ClinicSlot oldSlot = first.getId().equals(appointment.getSlotId()) ? first : second;
        ClinicSlot newSlot = first.getId().equals(slotId) ? first : second;
        ClinicSchedule schedule = requireOpen(newSlot);
        if (!schedule.getWorkDate().equals(appointment.getWorkDate())) {
            ensureDayQuota(userId, schedule.getWorkDate());
        }
        ensureVisitorFree(appointment.getVisitorId(), newSlot.getId());
        ensureNoShowAllowed(appointment.getVisitorId());
        Department department = requireDepartment(schedule.getDepartmentId());
        releaseLocked(oldSlot);
        occupy(newSlot);
        appointment.setSlotId(newSlot.getId());
        appointment.setScheduleId(schedule.getId());
        appointment.setDepartmentId(schedule.getDepartmentId());
        appointment.setDoctorId(schedule.getDoctorId());
        appointment.setWorkDate(schedule.getWorkDate());
        appointment.setPeriod(schedule.getPeriod());
        appointment.setVisitTime(newSlot.getStartTime());
        appointment.setVisitEndTime(newSlot.getEndTime());
        if (appointment.getStatus() == VisitStatus.UNPAID) {
            appointment.setRegFee(money(department.getRegFee()));
            appointment.setHoldExpireAt(LocalDateTime.now(clock).plusMinutes(properties.booking().holdMinutes()));
            payments.findByAppointmentId(appointment.getId()).ifPresent(order -> order.setAmount(appointment.getRegFee()));
        }
        messages.cancelPending(appointment.getId());
        if (appointment.getStatus() == VisitStatus.BOOKED) {
            messages.ensureVisitReminders(appointment, LocalDateTime.now(clock));
        }
        return assembler.appointment(appointment);
    }

    /**
     * 超时未支付：取消挂号、关闭支付单、归还号源，并写一条消息。
     */
    @Transactional
    public int releaseExpiredUnpaid() {
        LocalDateTime now = LocalDateTime.now(clock);
        int count = 0;
        for (Appointment stale : appointments.findUnpaidDue(VisitStatus.UNPAID, now)) {
            Appointment appointment = appointments.lockById(stale.getId()).orElse(null);
            if (appointment == null || appointment.getStatus() != VisitStatus.UNPAID) {
                continue;
            }
            if (appointment.getHoldExpireAt() == null || appointment.getHoldExpireAt().isAfter(now)) {
                continue;
            }
            VisitStateMachine.transit(appointment.getStatus(), VisitStatus.CANCELLED);
            appointment.setStatus(VisitStatus.CANCELLED);
            appointment.setPayStatus(PayStatus.CLOSED);
            appointment.setCancelReason("超时未支付");
            payments.findByAppointmentId(appointment.getId()).ifPresent(order -> order.setStatus(PayStatus.CLOSED));
            releaseSlot(appointment.getSlotId());
            messages.cancelPending(appointment.getId());
            messages.notifyTimeout(appointment);
            count++;
        }
        return count;
    }

    private Appointment own(Long id) {
        Appointment appointment = appointments.findById(id).orElseThrow(() -> new BusinessException("挂号不存在"));
        if (!appointment.getUserId().equals(SecurityUtils.current().userId())) {
            throw new BusinessException("挂号不存在");
        }
        return appointment;
    }

    private Appointment lockOwn(Long id, Long userId) {
        Appointment appointment = appointments.lockById(id).orElseThrow(() -> new BusinessException("挂号不存在"));
        if (!appointment.getUserId().equals(userId)) {
            throw new BusinessException("挂号不存在");
        }
        return appointment;
    }

    private ClinicSchedule requireOpen(ClinicSlot slot) {
        ClinicSchedule schedule = schedules.findById(slot.getScheduleId()).orElseThrow(() -> new BusinessException("排班不存在"));
        if (!"PUBLISHED".equals(schedule.getStatus())) {
            throw new BusinessException("排班未发布");
        }
        if (!LocalDateTime.of(schedule.getWorkDate(), slot.getEndTime()).isAfter(LocalDateTime.now(clock))) {
            throw new BusinessException("该时段已过期");
        }
        Doctor doctor = doctors.findById(schedule.getDoctorId()).orElseThrow(() -> new BusinessException("医生不存在"));
        if (!Boolean.TRUE.equals(doctor.getEnabled())) {
            throw new BusinessException("该医生已停诊");
        }
        return schedule;
    }

    private Department requireDepartment(Long departmentId) {
        Department department = departments.findById(departmentId).orElseThrow(() -> new BusinessException("科室不存在"));
        if (!Boolean.TRUE.equals(department.getEnabled())) {
            throw new BusinessException("该科室已停用");
        }
        return department;
    }

    private void occupy(ClinicSlot slot) {
        int booked = slot.getBookedCount() == null ? 0 : slot.getBookedCount();
        if (booked >= slot.getCapacity()) {
            throw new BusinessException("号源已满");
        }
        slot.setBookedCount(booked + 1);
    }

    private void releaseSlot(Long slotId) {
        ClinicSlot slot = slots.lockById(slotId).orElseThrow(() -> new BusinessException("号源不存在"));
        releaseLocked(slot);
    }

    private void releaseLocked(ClinicSlot slot) {
        int booked = slot.getBookedCount() == null ? 0 : slot.getBookedCount();
        if (booked > 0) {
            slot.setBookedCount(booked - 1);
        }
    }

    private void ensureVisitorFree(Long visitorId, Long slotId) {
        long taken = appointments.countByVisitorAndSlotAndStatusIn(visitorId, slotId, VisitSets.SLOT_TAKEN);
        if (taken > 0) {
            throw new BusinessException("该就诊人已预约此时段");
        }
    }

    private void ensureDayQuota(Long userId, LocalDate date) {
        long count = appointments.countByUserAndDateAndStatusIn(userId, date, VisitSets.ACTIVE);
        if (count >= properties.booking().maxPerDay()) {
            throw new BusinessException("同一天有效挂号不能超过" + properties.booking().maxPerDay() + "个");
        }
    }

    private void ensureNoShowAllowed(Long visitorId) {
        LocalDate from = LocalDate.now(clock).minusDays(properties.booking().noshowWindowDays());
        long count = noShows.countByVisitorIdAndWorkDateGreaterThanEqual(visitorId, from);
        if (count >= properties.booking().noshowLimit()) {
            throw new BusinessException("该就诊人在近" + properties.booking().noshowWindowDays()
                    + "天内爽约已达" + properties.booking().noshowLimit() + "次，暂不能预约");
        }
    }

    private Urgency classify(BookRequest request, Visitor visitor) {
        boolean hasText = request.symptomText() != null && !request.symptomText().isBlank();
        boolean hasTags = request.tags() != null && !request.tags().isEmpty();
        if (!hasText && !hasTags) {
            return Urgency.NORMAL;
        }
        return triage.classify(request.symptomText(), request.tags(), visitor.getAge(), visitor.getSex());
    }

    private String nextNo(LocalDate workDate) {
        String prefix = "GH" + workDate.format(DAY);
        for (int i = 0; i < 30; i++) {
            int value = sequence.updateAndGet(current -> current >= 99999 ? 1 : current + 1);
            String no = prefix + String.format("%05d", value);
            if (!appointments.existsByAppointmentNo(no)) {
                return no;
            }
        }
        throw new BusinessException("挂号单号生成失败，请重试");
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
