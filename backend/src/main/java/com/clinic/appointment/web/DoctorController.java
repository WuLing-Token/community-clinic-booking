package com.clinic.appointment.web;

import com.clinic.appointment.common.ApiResponse;
import com.clinic.appointment.common.DateRanges;
import com.clinic.appointment.dto.Requests.CompleteRequest;
import com.clinic.appointment.dto.Requests.NoShowRequest;
import com.clinic.appointment.dto.Views.AppointmentView;
import com.clinic.appointment.dto.Views.ScheduleView;
import com.clinic.appointment.dto.Views.TodayView;
import com.clinic.appointment.service.MessageService;
import com.clinic.appointment.service.ScheduleAdminService;
import com.clinic.appointment.service.VisitFlowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "医生工作站")
@RestController
@RequestMapping("/api/doctor")
public class DoctorController {

    private final VisitFlowService visitFlowService;
    private final ScheduleAdminService scheduleAdminService;
    private final MessageService messageService;
    private final Clock clock;

    public DoctorController(VisitFlowService visitFlowService, ScheduleAdminService scheduleAdminService,
                            MessageService messageService, Clock clock) {
        this.visitFlowService = visitFlowService;
        this.scheduleAdminService = scheduleAdminService;
        this.messageService = messageService;
        this.clock = clock;
    }

    @Operation(summary = "当日接诊列表")
    @GetMapping("/today")
    public ApiResponse<TodayView> today(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(visitFlowService.today(date));
    }

    @Operation(summary = "叫下一位")
    @PostMapping("/call-next")
    public ApiResponse<AppointmentView> callNext() {
        return ApiResponse.ok(visitFlowService.callNext());
    }

    @Operation(summary = "重呼当前患者")
    @PostMapping("/recall")
    public ApiResponse<AppointmentView> recall() {
        return ApiResponse.ok(visitFlowService.recall());
    }

    @Operation(summary = "过号")
    @PostMapping("/skip")
    public ApiResponse<AppointmentView> skip() {
        return ApiResponse.ok(visitFlowService.skip());
    }

    @Operation(summary = "完成就诊")
    @PostMapping("/complete")
    public ApiResponse<AppointmentView> complete(@Valid @RequestBody CompleteRequest request) {
        return ApiResponse.ok(visitFlowService.complete(request));
    }

    @Operation(summary = "标记爽约")
    @PostMapping("/no-show")
    public ApiResponse<AppointmentView> noShow(@Valid @RequestBody NoShowRequest request) {
        return ApiResponse.ok(visitFlowService.markNoShow(request.appointmentId()));
    }

    @Operation(summary = "本人排班，含未发布")
    @GetMapping("/schedules")
    public ApiResponse<List<ScheduleView>> schedules(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        DateRanges.Range range = DateRanges.forward(from, to, LocalDate.now(clock), 14);
        return ApiResponse.ok(scheduleAdminService.mine(range.from(), range.to()));
    }

    @Operation(summary = "医生队列推送。EventSource 用查询参数 access_token 鉴权")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return messageService.subscribe();
    }
}
