package com.clinic.appointment.web;

import com.clinic.appointment.common.ApiResponse;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.dto.AuthDtos.Profile;
import com.clinic.appointment.dto.Requests.BookRequest;
import com.clinic.appointment.dto.Requests.CancelRequest;
import com.clinic.appointment.dto.Requests.ProfileUpdate;
import com.clinic.appointment.dto.Requests.RescheduleRequest;
import com.clinic.appointment.dto.Requests.TriageRequest;
import com.clinic.appointment.dto.Requests.VisitorRequest;
import com.clinic.appointment.dto.Views.AppointmentView;
import com.clinic.appointment.dto.Views.MessageView;
import com.clinic.appointment.dto.Views.QueueView;
import com.clinic.appointment.dto.Views.TriageView;
import com.clinic.appointment.dto.Views.UnreadCount;
import com.clinic.appointment.dto.Views.VisitorView;
import com.clinic.appointment.service.AuthService;
import com.clinic.appointment.service.BookingService;
import com.clinic.appointment.service.MessageService;
import com.clinic.appointment.service.TriageService;
import com.clinic.appointment.service.VisitFlowService;
import com.clinic.appointment.service.VisitorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@Tag(name = "患者端")
@RestController
@RequestMapping("/api/patient")
public class PatientController {

    private final AuthService authService;
    private final VisitorService visitorService;
    private final TriageService triageService;
    private final BookingService bookingService;
    private final VisitFlowService visitFlowService;
    private final MessageService messageService;

    public PatientController(AuthService authService, VisitorService visitorService, TriageService triageService,
                             BookingService bookingService, VisitFlowService visitFlowService,
                             MessageService messageService) {
        this.authService = authService;
        this.visitorService = visitorService;
        this.triageService = triageService;
        this.bookingService = bookingService;
        this.visitFlowService = visitFlowService;
        this.messageService = messageService;
    }

    @Operation(summary = "修改个人资料")
    @PutMapping("/profile")
    public ApiResponse<Profile> profile(@Valid @RequestBody ProfileUpdate request) {
        return ApiResponse.ok(authService.updateProfile(request));
    }

    @Operation(summary = "我的就诊人")
    @GetMapping("/visitors")
    public ApiResponse<List<VisitorView>> visitors() {
        return ApiResponse.ok(visitorService.mine());
    }

    @Operation(summary = "新增就诊人")
    @PostMapping("/visitors")
    public ApiResponse<VisitorView> createVisitor(@Valid @RequestBody VisitorRequest request) {
        return ApiResponse.ok(visitorService.create(request));
    }

    @Operation(summary = "修改就诊人")
    @PutMapping("/visitors/{id}")
    public ApiResponse<VisitorView> updateVisitor(@PathVariable Long id, @Valid @RequestBody VisitorRequest request) {
        return ApiResponse.ok(visitorService.update(id, request));
    }

    @Operation(summary = "删除就诊人")
    @DeleteMapping("/visitors/{id}")
    public ApiResponse<Void> deleteVisitor(@PathVariable Long id) {
        visitorService.delete(id);
        return ApiResponse.ok();
    }

    @Operation(summary = "症状分诊")
    @PostMapping("/triage")
    public ApiResponse<TriageView> triage(@RequestBody(required = false) TriageRequest request) {
        return ApiResponse.ok(triageService.triage(request == null ? new TriageRequest(null, List.of(), null, null) : request));
    }

    @Operation(summary = "预约挂号，立即占用号源")
    @PostMapping("/appointments")
    public ApiResponse<AppointmentView> book(@Valid @RequestBody BookRequest request) {
        return ApiResponse.ok(bookingService.book(request));
    }

    @Operation(summary = "我的挂号")
    @GetMapping("/appointments")
    public ApiResponse<List<AppointmentView>> appointments(@RequestParam(required = false) VisitStatus status) {
        return ApiResponse.ok(bookingService.mine(status));
    }

    @Operation(summary = "挂号详情")
    @GetMapping("/appointments/{id}")
    public ApiResponse<AppointmentView> appointment(@PathVariable Long id) {
        return ApiResponse.ok(bookingService.detail(id));
    }

    @Operation(summary = "模拟支付")
    @PostMapping("/appointments/{id}/pay")
    public ApiResponse<AppointmentView> pay(@PathVariable Long id) {
        return ApiResponse.ok(bookingService.pay(id));
    }

    @Operation(summary = "取消挂号并释放号源")
    @PostMapping("/appointments/{id}/cancel")
    public ApiResponse<AppointmentView> cancel(@PathVariable Long id,
                                               @RequestBody(required = false) CancelRequest request) {
        return ApiResponse.ok(bookingService.cancel(id, request == null ? null : request.reason()));
    }

    @Operation(summary = "改约到其他号源")
    @PostMapping("/appointments/{id}/reschedule")
    public ApiResponse<AppointmentView> reschedule(@PathVariable Long id, @Valid @RequestBody RescheduleRequest request) {
        return ApiResponse.ok(bookingService.reschedule(id, request.slotId()));
    }

    @Operation(summary = "就诊当天签到")
    @PostMapping("/appointments/{id}/check-in")
    public ApiResponse<AppointmentView> checkIn(@PathVariable Long id) {
        return ApiResponse.ok(visitFlowService.checkIn(id));
    }

    @Operation(summary = "排队位置")
    @GetMapping("/appointments/{id}/queue")
    public ApiResponse<QueueView> queue(@PathVariable Long id) {
        return ApiResponse.ok(visitFlowService.queue(id));
    }

    @Operation(summary = "消息列表")
    @GetMapping("/messages")
    public ApiResponse<List<MessageView>> messages() {
        return ApiResponse.ok(messageService.mine());
    }

    @Operation(summary = "消息已读")
    @PostMapping("/messages/{id}/read")
    public ApiResponse<MessageView> read(@PathVariable Long id) {
        return ApiResponse.ok(messageService.read(id));
    }

    @Operation(summary = "未读数量")
    @GetMapping("/messages/unread-count")
    public ApiResponse<UnreadCount> unread() {
        return ApiResponse.ok(messageService.unread());
    }

    @Operation(summary = "患者消息推送。EventSource 用查询参数 access_token 鉴权")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return messageService.subscribe();
    }
}
