package com.clinic.appointment.service;

import com.clinic.appointment.common.AfterCommit;
import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.common.Labels;
import com.clinic.appointment.config.ClinicProperties;
import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.ClinicMessage;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.dto.Views.MessageView;
import com.clinic.appointment.dto.Views.UnreadCount;
import com.clinic.appointment.repo.ClinicMessageRepository;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 消息中心：即时消息直接已发送并推送，就诊前和复诊提醒先待发送。
 */
@Service
public class MessageService {

    public static final String PENDING = "PENDING";
    public static final String SENT = "SENT";
    public static final String CANCELLED = "CANCELLED";

    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final ClinicMessageRepository messages;
    private final DepartmentRepository departments;
    private final ViewAssembler assembler;
    private final SseHub sseHub;
    private final ClinicProperties properties;
    private final Clock clock;

    public MessageService(ClinicMessageRepository messages, DepartmentRepository departments, ViewAssembler assembler,
                          SseHub sseHub, ClinicProperties properties, Clock clock) {
        this.messages = messages;
        this.departments = departments;
        this.assembler = assembler;
        this.sseHub = sseHub;
        this.properties = properties;
        this.clock = clock;
    }

    public SseEmitter subscribe() {
        return sseHub.subscribe(SecurityUtils.current().userId());
    }

    public List<MessageView> mine() {
        return messages.findByUserIdOrderByCreatedAtDesc(SecurityUtils.current().userId()).stream()
                .map(assembler::message).toList();
    }

    @Transactional
    public MessageView read(Long id) {
        ClinicMessage message = messages.findById(id).orElseThrow(() -> new BusinessException("消息不存在"));
        if (!message.getUserId().equals(SecurityUtils.current().userId())) {
            throw new BusinessException("消息不存在");
        }
        message.setReadFlag(true);
        return assembler.message(message);
    }

    public UnreadCount unread() {
        long count = messages.countByUserIdAndStatusAndReadFlag(SecurityUtils.current().userId(), SENT, false);
        return new UnreadCount(count);
    }

    @Transactional
    public void cancelPending(Long appointmentId) {
        for (ClinicMessage message : messages.findByAppointmentIdAndStatus(appointmentId, PENDING)) {
            message.setStatus(CANCELLED);
        }
    }

    @Transactional
    public int dispatchDue() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<ClinicMessage> due = messages.findByStatusAndPlanTimeLessThanEqualOrderByPlanTimeAsc(PENDING, now);
        List<MessageView> pushed = new ArrayList<>();
        List<Long> users = new ArrayList<>();
        for (ClinicMessage message : due) {
            message.setStatus(SENT);
            message.setSentTime(now);
            pushed.add(assembler.message(message));
            users.add(message.getUserId());
        }
        AfterCommit.run(() -> {
            for (int i = 0; i < pushed.size(); i++) {
                sseHub.pushMessage(users.get(i), pushed.get(i));
            }
        });
        return due.size();
    }

    /**
     * 支付成功后补就诊前提醒。计划时间已过去的不再生成。
     */
    @Transactional
    public int ensureVisitReminders(Appointment appointment, LocalDateTime now) {
        if (appointment.getStatus() != VisitStatus.BOOKED
                && appointment.getStatus() != VisitStatus.CHECKED_IN
                && appointment.getStatus() != VisitStatus.IN_VISIT) {
            return 0;
        }
        LocalDateTime visitAt = LocalDateTime.of(appointment.getWorkDate(), appointment.getVisitTime());
        int created = 0;
        created += scheduleFuture(appointment, "DAY_BEFORE",
                visitAt.minusHours(properties.reminder().dayBeforeHours()), now);
        created += scheduleFuture(appointment, "HOUR_BEFORE",
                visitAt.minusHours(properties.reminder().hourBeforeHours()), now);
        return created;
    }

    /**
     * 慢病复诊提醒的计划时间是复诊日 08:00。到点后再改为已发送。
     */
    @Transactional
    public boolean ensureFollowUp(Appointment appointment) {
        if (!Boolean.TRUE.equals(appointment.getChronicRevisit()) || appointment.getFollowUpDate() == null) {
            return false;
        }
        if (messages.existsByAppointmentIdAndType(appointment.getId(), "FOLLOW_UP")) {
            return false;
        }
        LocalDateTime plan = appointment.getFollowUpDate().atTime(8, 0);
        savePending(appointment, "FOLLOW_UP", followUpText(appointment), plan);
        return true;
    }

    public void notifyBooked(Appointment appointment) {
        sendNow(appointment, "BOOKED", "您已成功预约" + place(appointment) + "，就诊时间 "
                + appointment.getWorkDate() + " " + Labels.period(appointment.getPeriod()) + " "
                + appointment.getVisitTime().format(HM) + "-" + appointment.getVisitEndTime().format(HM)
                + "。请按时到诊签到。");
    }

    public void notifyCancelled(Appointment appointment) {
        sendNow(appointment, "CANCELLED", "挂号 " + appointment.getAppointmentNo() + " 已取消。");
    }

    public void notifyRefund(Appointment appointment) {
        sendNow(appointment, "REFUND", "挂号 " + appointment.getAppointmentNo() + " 已取消，挂号费 "
                + appointment.getRegFee().toPlainString() + " 元已模拟退回。");
    }

    public void notifyTimeout(Appointment appointment) {
        sendNow(appointment, "PAY_TIMEOUT", "挂号 " + appointment.getAppointmentNo() + " 超时未支付，已自动取消并释放号源。");
    }

    public void notifyCheckIn(Appointment appointment) {
        sendNow(appointment, "CHECK_IN", "签到成功，您的排队号是 " + appointment.getQueueNo() + "。");
    }

    public void notifyCall(Appointment appointment) {
        sendNow(appointment, "QUEUE_CALL", "请 " + appointment.getVisitorName() + "（"
                + appointment.getQueueNo() + " 号）前往" + location(appointment) + "就诊。");
    }

    public void notifySoon(Appointment appointment) {
        sendNow(appointment, "QUEUE_SOON", "即将轮到您（" + appointment.getQueueNo() + " 号），请到诊室门口等候。");
    }

    public void notifyPassed(Appointment appointment) {
        sendNow(appointment, "PASSED", "您（" + appointment.getQueueNo() + " 号）已被过号，请留意再次叫号。");
    }

    public void notifyNoShow(Appointment appointment) {
        sendNow(appointment, "NO_SHOW", "挂号 " + appointment.getAppointmentNo() + " 已记为爽约。");
    }

    public void notifyCompleted(Appointment appointment) {
        sendNow(appointment, "COMPLETED", "就诊已完成。诊断：" + appointment.getDiagnosis());
    }

    private int scheduleFuture(Appointment appointment, String type, LocalDateTime plan, LocalDateTime now) {
        if (!plan.isAfter(now) || messages.existsByAppointmentIdAndType(appointment.getId(), type)) {
            return 0;
        }
        String content = "DAY_BEFORE".equals(type)
                ? "您预约的" + place(appointment) + "将于 " + appointment.getWorkDate() + " "
                + appointment.getVisitTime().format(HM) + " 就诊，请提前安排。"
                : "距离" + place(appointment) + "就诊大约还有 " + properties.reminder().hourBeforeHours()
                + " 小时（" + appointment.getVisitTime().format(HM) + "），请准时到达" + location(appointment) + "。";
        savePending(appointment, type, content, plan);
        return 1;
    }

    private void savePending(Appointment appointment, String type, String content, LocalDateTime plan) {
        ClinicMessage message = base(appointment.getUserId(), appointment.getId(), type, content);
        message.setStatus(PENDING);
        message.setPlanTime(plan);
        messages.save(message);
    }

    private void sendNow(Appointment appointment, String type, String content) {
        LocalDateTime now = LocalDateTime.now(clock);
        ClinicMessage message = base(appointment.getUserId(), appointment.getId(), type, content);
        message.setStatus(SENT);
        message.setPlanTime(now);
        message.setSentTime(now);
        messages.save(message);
        MessageView view = assembler.message(message);
        AfterCommit.run(() -> sseHub.pushMessage(appointment.getUserId(), view));
    }

    private ClinicMessage base(Long userId, Long appointmentId, String type, String content) {
        ClinicMessage message = new ClinicMessage();
        message.setUserId(userId);
        message.setAppointmentId(appointmentId);
        message.setType(type);
        message.setTitle(Labels.messageType(type));
        message.setContent(trim(content));
        message.setReadFlag(false);
        return message;
    }

    private String followUpText(Appointment appointment) {
        String tags = Labels.splitTags(appointment.getChronicTags()).isEmpty()
                ? ""
                : "（" + String.join("、", Labels.splitTags(appointment.getChronicTags())) + "）";
        return "请于 " + appointment.getFollowUpDate() + " 到" + deptName(appointment) + "复诊" + tags + "。";
    }

    private String place(Appointment appointment) {
        return deptName(appointment);
    }

    private String location(Appointment appointment) {
        return departments.findById(appointment.getDepartmentId())
                .map(row -> row.getLocation() == null || row.getLocation().isBlank() ? row.getName() : row.getLocation())
                .orElse("诊室");
    }

    private String deptName(Appointment appointment) {
        return departments.findById(appointment.getDepartmentId()).map(row -> row.getName()).orElse("门诊");
    }

    private static String trim(String content) {
        if (content == null) {
            return "";
        }
        return content.length() <= 1000 ? content : content.substring(0, 1000);
    }
}
