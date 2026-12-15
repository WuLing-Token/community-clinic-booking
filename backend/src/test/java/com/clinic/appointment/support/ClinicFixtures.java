package com.clinic.appointment.support;

import com.clinic.appointment.config.ClinicProperties;
import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.ClinicMessage;
import com.clinic.appointment.domain.ClinicSchedule;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.Department;
import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.domain.NoShowRecord;
import com.clinic.appointment.domain.PayStatus;
import com.clinic.appointment.domain.PaymentOrder;
import com.clinic.appointment.domain.ScheduleTemplate;
import com.clinic.appointment.domain.Urgency;
import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.UserRole;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.domain.Visitor;
import com.clinic.appointment.repo.AppointmentRepository;
import com.clinic.appointment.repo.ClinicMessageRepository;
import com.clinic.appointment.repo.ClinicScheduleRepository;
import com.clinic.appointment.repo.ClinicSlotRepository;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.NoShowRecordRepository;
import com.clinic.appointment.repo.PaymentOrderRepository;
import com.clinic.appointment.repo.ScheduleTemplateRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import com.clinic.appointment.repo.VisitorRepository;
import com.clinic.appointment.security.AuthUser;
import com.clinic.appointment.security.JwtService;
import org.springframework.context.ApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * 造数。账号密码哈希与种子患者一致，令牌直接用现成的 {@link JwtService} 签发。
 */
public final class ClinicFixtures {

    /** data.sql 里 patient_wang 的 bcrypt，明文是 patient123。 */
    public static final String PATIENT_PASSWORD_HASH =
            "$2a$10$sN1EBM7TtEnt.IJQSo.I8uHVDgCGO6wbVqEu6jAWuWsLQTHm5lprO";

    private final UserAccountRepository users;
    private final VisitorRepository visitors;
    private final DoctorRepository doctors;
    private final DepartmentRepository departments;
    private final ScheduleTemplateRepository templates;
    private final ClinicScheduleRepository schedules;
    private final ClinicSlotRepository slots;
    private final AppointmentRepository appointments;
    private final PaymentOrderRepository payments;
    private final NoShowRecordRepository noShows;
    private final ClinicMessageRepository messages;
    private final JwtService jwt;
    private final MutableClock clock;
    private final ClinicProperties properties;

    private ClinicFixtures(UserAccountRepository users, VisitorRepository visitors, DoctorRepository doctors,
                           DepartmentRepository departments, ScheduleTemplateRepository templates,
                           ClinicScheduleRepository schedules, ClinicSlotRepository slots,
                           AppointmentRepository appointments, PaymentOrderRepository payments,
                           NoShowRecordRepository noShows, ClinicMessageRepository messages,
                           JwtService jwt, MutableClock clock, ClinicProperties properties) {
        this.users = users;
        this.visitors = visitors;
        this.doctors = doctors;
        this.departments = departments;
        this.templates = templates;
        this.schedules = schedules;
        this.slots = slots;
        this.appointments = appointments;
        this.payments = payments;
        this.noShows = noShows;
        this.messages = messages;
        this.jwt = jwt;
        this.clock = clock;
        this.properties = properties;
    }

    public static ClinicFixtures from(ApplicationContext context) {
        return new ClinicFixtures(
                context.getBean(UserAccountRepository.class),
                context.getBean(VisitorRepository.class),
                context.getBean(DoctorRepository.class),
                context.getBean(DepartmentRepository.class),
                context.getBean(ScheduleTemplateRepository.class),
                context.getBean(ClinicScheduleRepository.class),
                context.getBean(ClinicSlotRepository.class),
                context.getBean(AppointmentRepository.class),
                context.getBean(PaymentOrderRepository.class),
                context.getBean(NoShowRecordRepository.class),
                context.getBean(ClinicMessageRepository.class),
                context.getBean(JwtService.class),
                context.getBean(MutableClock.class),
                context.getBean(ClinicProperties.class));
    }

    public static String uid(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    public ClinicProperties properties() {
        return properties;
    }

    public MutableClock clock() {
        return clock;
    }

    public String token(UserAccount user) {
        return jwt.issue(new AuthUser(user.getId(), user.getUsername(), user.getRole().name(), user.getRealName()));
    }

    public DoctorAccount newDoctor(String username) {
        Department gp = generalPractice();
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setPassword(PATIENT_PASSWORD_HASH);
        user.setRole(UserRole.DOCTOR);
        user.setRealName("测试医生");
        user.setPhone("13800001111");
        user.setStatus("ACTIVE");
        users.save(user);
        Doctor doctor = new Doctor();
        doctor.setUserId(user.getId());
        doctor.setDepartmentId(gp.getId());
        doctor.setTitle("主治医师");
        doctor.setSpecialty("测试号源");
        doctor.setEnabled(true);
        doctors.save(doctor);
        return new DoctorAccount(user, doctor);
    }

    public PatientAccount newPatient(String username, String name, boolean chronic) {
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setPassword(PATIENT_PASSWORD_HASH);
        user.setRole(UserRole.PATIENT);
        user.setRealName(name);
        user.setPhone("13900001111");
        user.setSex("男");
        user.setAge(chronic ? 56 : 30);
        user.setStatus("ACTIVE");
        users.save(user);
        Visitor visitor = new Visitor();
        visitor.setUserId(user.getId());
        visitor.setName(name);
        visitor.setRelationship("本人");
        visitor.setSex("男");
        visitor.setAge(user.getAge());
        visitor.setPhone(user.getPhone());
        visitor.setChronicFlag(chronic);
        if (chronic) {
            visitor.setChronicTags("高血压,糖尿病");
            visitor.setChronicNote("测试慢病");
        }
        visitors.save(visitor);
        return new PatientAccount(user, visitor);
    }

    public ScheduleTemplate template(DoctorAccount doctor, int weekday, String period, LocalTime start, LocalTime end,
                                     int slotMinutes, int capacity, boolean enabled) {
        ScheduleTemplate template = new ScheduleTemplate();
        template.setDoctorId(doctor.doctor().getId());
        template.setDepartmentId(doctor.doctor().getDepartmentId());
        template.setWeekday(weekday);
        template.setPeriod(period);
        template.setStartTime(start);
        template.setEndTime(end);
        template.setSlotMinutes(slotMinutes);
        template.setCapacity(capacity);
        template.setEnabled(enabled);
        return templates.save(template);
    }

    public SlotBundle openSlot(DoctorAccount doctor, LocalDate date, String period, LocalTime start, LocalTime end,
                               int capacity) {
        ClinicSchedule schedule = schedule(doctor, date, period, start, end, "PUBLISHED");
        ClinicSlot slot = slot(schedule, 1, start, end, capacity, 0);
        return new SlotBundle(schedule, slot);
    }

    public ClinicSchedule schedule(DoctorAccount doctor, LocalDate date, String period, LocalTime start, LocalTime end,
                                   String status) {
        ClinicSchedule schedule = new ClinicSchedule();
        schedule.setDoctorId(doctor.doctor().getId());
        schedule.setDepartmentId(doctor.doctor().getDepartmentId());
        schedule.setWorkDate(date);
        schedule.setPeriod(period);
        schedule.setStartTime(start);
        schedule.setEndTime(end);
        schedule.setStatus(status);
        return schedules.save(schedule);
    }

    public ClinicSlot slot(ClinicSchedule schedule, int index, LocalTime start, LocalTime end, int capacity, int booked) {
        ClinicSlot slot = new ClinicSlot();
        slot.setScheduleId(schedule.getId());
        slot.setSlotIndex(index);
        slot.setStartTime(start);
        slot.setEndTime(end);
        slot.setCapacity(capacity);
        slot.setBookedCount(booked);
        return slots.save(slot);
    }

    public ClinicSlot lockSlot(Long id) {
        return slots.lockById(id).orElseThrow();
    }

    public void saveSlot(ClinicSlot slot) {
        slots.saveAndFlush(slot);
    }

    /** 另起一次查询再改占用数，避免污染调用方手里的旧版本实体。 */
    public void fillSeats(Long slotId, int booked) {
        ClinicSlot current = slots.findById(slotId).orElseThrow();
        current.setBookedCount(booked);
        slots.saveAndFlush(current);
    }

    public Appointment appointment(PatientAccount patient, SlotBundle bundle, VisitStatus status, PayStatus payStatus,
                                   Integer queueNo, LocalDateTime holdExpireAt) {
        Appointment appointment = new Appointment();
        appointment.setAppointmentNo(nextNo());
        appointment.setUserId(patient.user().getId());
        appointment.setVisitorId(patient.visitor().getId());
        appointment.setVisitorName(patient.visitor().getName());
        appointment.setVisitorSex(patient.visitor().getSex());
        appointment.setVisitorAge(patient.visitor().getAge());
        appointment.setDepartmentId(bundle.schedule().getDepartmentId());
        appointment.setDoctorId(bundle.schedule().getDoctorId());
        appointment.setScheduleId(bundle.schedule().getId());
        appointment.setSlotId(bundle.slot().getId());
        appointment.setWorkDate(bundle.schedule().getWorkDate());
        appointment.setPeriod(bundle.schedule().getPeriod());
        appointment.setVisitTime(bundle.slot().getStartTime());
        appointment.setVisitEndTime(bundle.slot().getEndTime());
        appointment.setQueueNo(queueNo);
        appointment.setStatus(status);
        appointment.setPayStatus(payStatus);
        appointment.setRegFee(new BigDecimal("10.00"));
        appointment.setHoldExpireAt(holdExpireAt);
        appointment.setPassed(false);
        boolean chronic = Boolean.TRUE.equals(patient.visitor().getChronicFlag());
        appointment.setChronicRevisit(chronic);
        appointment.setChronicTags(patient.visitor().getChronicTags());
        appointment.setSymptomText("头晕");
        appointment.setUrgency(Urgency.NORMAL);
        appointment.setCreatedAt(clock.localDateTime());
        if (status == VisitStatus.CHECKED_IN || status == VisitStatus.IN_VISIT || status == VisitStatus.COMPLETED) {
            appointment.setCheckInAt(clock.localDateTime().minusMinutes(20));
        }
        if (status == VisitStatus.IN_VISIT || status == VisitStatus.COMPLETED) {
            appointment.setCalledAt(clock.localDateTime().minusMinutes(10));
        }
        if (status == VisitStatus.COMPLETED) {
            appointment.setFinishedAt(clock.localDateTime());
        }
        if (payStatus == PayStatus.PAID || payStatus == PayStatus.REFUNDED) {
            appointment.setPaidAt(clock.localDateTime().minusMinutes(15));
        }
        return appointments.save(appointment);
    }

    public PaymentOrder payment(Appointment appointment, PayStatus status) {
        PaymentOrder order = new PaymentOrder();
        order.setAppointmentId(appointment.getId());
        order.setAmount(appointment.getRegFee());
        order.setStatus(status);
        order.setChannel("MOCK");
        order.setCreatedAt(clock.localDateTime().minusMinutes(10));
        if (status == PayStatus.PAID || status == PayStatus.REFUNDED) {
            order.setPaidAt(clock.localDateTime().minusMinutes(5));
        }
        if (status == PayStatus.REFUNDED) {
            order.setRefundAt(clock.localDateTime());
        }
        return payments.save(order);
    }

    public NoShowRecord noShow(Appointment appointment, LocalDate workDate) {
        NoShowRecord record = new NoShowRecord();
        record.setAppointmentId(appointment.getId());
        record.setUserId(appointment.getUserId());
        record.setVisitorId(appointment.getVisitorId());
        record.setDoctorId(appointment.getDoctorId());
        record.setDepartmentId(appointment.getDepartmentId());
        record.setWorkDate(workDate);
        record.setReason("测试爽约");
        record.setRecordedAt(clock.localDateTime());
        return noShows.save(record);
    }

    public void markRead(ClinicMessage message) {
        message.setReadFlag(true);
        messages.save(message);
    }

    public ClinicMessage message(Long userId, Long appointmentId, String type, String status, LocalDateTime planTime) {
        ClinicMessage message = new ClinicMessage();
        message.setUserId(userId);
        message.setAppointmentId(appointmentId);
        message.setType(type);
        message.setTitle(type);
        message.setContent("测试消息" + type);
        message.setStatus(status);
        message.setReadFlag(false);
        message.setPlanTime(planTime);
        message.setCreatedAt(clock.localDateTime());
        if ("SENT".equals(status)) {
            message.setSentTime(clock.localDateTime());
        }
        return messages.save(message);
    }

    public ClinicSlot reloadSlot(Long id) {
        return slots.findById(id).orElseThrow();
    }

    public ClinicSchedule reloadSchedule(Long id) {
        return schedules.findById(id).orElseThrow();
    }

    public Appointment reloadAppointment(Long id) {
        return appointments.findById(id).orElseThrow();
    }

    public PaymentOrder paymentOf(Long appointmentId) {
        return payments.findByAppointmentId(appointmentId).orElseThrow();
    }

    public boolean hasNoShow(Long appointmentId) {
        return noShows.existsByAppointmentId(appointmentId);
    }

    public long noShowCountSince(Long visitorId, LocalDate from) {
        return noShows.countByVisitorIdAndWorkDateGreaterThanEqual(visitorId, from);
    }

    public List<ClinicMessage> messagesOf(Long userId) {
        return messages.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<Appointment> appointmentsOfSchedule(Long scheduleId) {
        return appointments.findByScheduleId(scheduleId);
    }

    private Department generalPractice() {
        return departments.findAll().stream()
                .filter(department -> "GP".equals(department.getCode()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("种子数据缺少全科"));
    }

    private String nextNo() {
        return "GH" + clock.today().format(DateTimeFormatter.BASIC_ISO_DATE)
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    public record DoctorAccount(UserAccount user, Doctor doctor) {
    }

    public record PatientAccount(UserAccount user, Visitor visitor) {
    }

    public record SlotBundle(ClinicSchedule schedule, ClinicSlot slot) {
    }
}
