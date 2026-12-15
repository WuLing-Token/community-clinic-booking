package com.clinic.appointment.web;

import com.clinic.appointment.common.ApiResponse;
import com.clinic.appointment.common.DateRanges;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.dto.Requests.DepartmentRequest;
import com.clinic.appointment.dto.Requests.DoctorCreateRequest;
import com.clinic.appointment.dto.Requests.DoctorUpdateRequest;
import com.clinic.appointment.dto.Requests.GenerateRequest;
import com.clinic.appointment.dto.Requests.TemplateRequest;
import com.clinic.appointment.dto.Requests.TriageRuleRequest;
import com.clinic.appointment.dto.Requests.UserStatusRequest;
import com.clinic.appointment.dto.Views.AppointmentView;
import com.clinic.appointment.dto.Views.DepartmentView;
import com.clinic.appointment.dto.Views.DoctorView;
import com.clinic.appointment.dto.Views.GenerateResult;
import com.clinic.appointment.dto.Views.NoShowView;
import com.clinic.appointment.dto.Views.ScheduleView;
import com.clinic.appointment.dto.Views.StatsView;
import com.clinic.appointment.dto.Views.TemplateView;
import com.clinic.appointment.dto.Views.TriageRuleView;
import com.clinic.appointment.dto.Views.UserRow;
import com.clinic.appointment.service.AdminDirectoryService;
import com.clinic.appointment.service.AdminQueryService;
import com.clinic.appointment.service.ScheduleAdminService;
import com.clinic.appointment.service.StatsService;
import com.clinic.appointment.service.TriageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "管理端")
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminDirectoryService directoryService;
    private final ScheduleAdminService scheduleAdminService;
    private final TriageService triageService;
    private final StatsService statsService;
    private final AdminQueryService queryService;
    private final Clock clock;

    public AdminController(AdminDirectoryService directoryService, ScheduleAdminService scheduleAdminService,
                           TriageService triageService, StatsService statsService, AdminQueryService queryService,
                           Clock clock) {
        this.directoryService = directoryService;
        this.scheduleAdminService = scheduleAdminService;
        this.triageService = triageService;
        this.statsService = statsService;
        this.queryService = queryService;
        this.clock = clock;
    }

    @Operation(summary = "统计")
    @GetMapping("/stats")
    public ApiResponse<StatsView> stats(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                        @RequestParam(required = false) Long departmentId,
                                        @RequestParam(required = false) Long doctorId) {
        return ApiResponse.ok(statsService.stats(from, to, departmentId, doctorId));
    }

    @Operation(summary = "全部科室")
    @GetMapping("/departments")
    public ApiResponse<List<DepartmentView>> departments() {
        return ApiResponse.ok(directoryService.departments());
    }

    @Operation(summary = "新增科室")
    @PostMapping("/departments")
    public ApiResponse<DepartmentView> createDepartment(@Valid @RequestBody DepartmentRequest request) {
        return ApiResponse.ok(directoryService.createDepartment(request));
    }

    @Operation(summary = "修改科室")
    @PutMapping("/departments/{id}")
    public ApiResponse<DepartmentView> updateDepartment(@PathVariable Long id, @Valid @RequestBody DepartmentRequest request) {
        return ApiResponse.ok(directoryService.updateDepartment(id, request));
    }

    @Operation(summary = "停用科室")
    @DeleteMapping("/departments/{id}")
    public ApiResponse<Void> deleteDepartment(@PathVariable Long id) {
        directoryService.disableDepartment(id);
        return ApiResponse.ok();
    }

    @Operation(summary = "全部医生")
    @GetMapping("/doctors")
    public ApiResponse<List<DoctorView>> doctors() {
        return ApiResponse.ok(directoryService.doctors());
    }

    @Operation(summary = "新增医生并创建账号")
    @PostMapping("/doctors")
    public ApiResponse<DoctorView> createDoctor(@Valid @RequestBody DoctorCreateRequest request) {
        return ApiResponse.ok(directoryService.createDoctor(request));
    }

    @Operation(summary = "修改医生")
    @PutMapping("/doctors/{id}")
    public ApiResponse<DoctorView> updateDoctor(@PathVariable Long id, @Valid @RequestBody DoctorUpdateRequest request) {
        return ApiResponse.ok(directoryService.updateDoctor(id, request));
    }

    @Operation(summary = "停用医生")
    @DeleteMapping("/doctors/{id}")
    public ApiResponse<Void> deleteDoctor(@PathVariable Long id) {
        directoryService.disableDoctor(id);
        return ApiResponse.ok();
    }

    @Operation(summary = "周模板")
    @GetMapping("/templates")
    public ApiResponse<List<TemplateView>> templates(@RequestParam(required = false) Long doctorId) {
        return ApiResponse.ok(scheduleAdminService.templates(doctorId));
    }

    @Operation(summary = "新增周模板")
    @PostMapping("/templates")
    public ApiResponse<TemplateView> createTemplate(@Valid @RequestBody TemplateRequest request) {
        return ApiResponse.ok(scheduleAdminService.createTemplate(request));
    }

    @Operation(summary = "修改周模板")
    @PutMapping("/templates/{id}")
    public ApiResponse<TemplateView> updateTemplate(@PathVariable Long id, @Valid @RequestBody TemplateRequest request) {
        return ApiResponse.ok(scheduleAdminService.updateTemplate(id, request));
    }

    @Operation(summary = "删除周模板")
    @DeleteMapping("/templates/{id}")
    public ApiResponse<Void> deleteTemplate(@PathVariable Long id) {
        scheduleAdminService.deleteTemplate(id);
        return ApiResponse.ok();
    }

    @Operation(summary = "按周模板批量生成排班和号源")
    @PostMapping("/schedules/generate")
    public ApiResponse<GenerateResult> generate(@Valid @RequestBody GenerateRequest request) {
        return ApiResponse.ok(scheduleAdminService.generate(request));
    }

    @Operation(summary = "排班列表")
    @GetMapping("/schedules")
    public ApiResponse<List<ScheduleView>> schedules(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                     @RequestParam(required = false) Long departmentId,
                                                     @RequestParam(required = false) Long doctorId) {
        DateRanges.Range range = DateRanges.forward(from, to, LocalDate.now(clock), 14);
        return ApiResponse.ok(scheduleAdminService.list(range.from(), range.to(), departmentId, doctorId, null));
    }

    @Operation(summary = "发布排班")
    @PostMapping("/schedules/{id}/publish")
    public ApiResponse<ScheduleView> publish(@PathVariable Long id) {
        return ApiResponse.ok(scheduleAdminService.publish(id));
    }

    @Operation(summary = "停挂排班")
    @PostMapping("/schedules/{id}/unpublish")
    public ApiResponse<ScheduleView> unpublish(@PathVariable Long id) {
        return ApiResponse.ok(scheduleAdminService.unpublish(id));
    }

    @Operation(summary = "删除空排班")
    @DeleteMapping("/schedules/{id}")
    public ApiResponse<Void> deleteSchedule(@PathVariable Long id) {
        scheduleAdminService.deleteSchedule(id);
        return ApiResponse.ok();
    }

    @Operation(summary = "分诊规则")
    @GetMapping("/triage-rules")
    public ApiResponse<List<TriageRuleView>> rules() {
        return ApiResponse.ok(triageService.listRules());
    }

    @Operation(summary = "新增分诊规则")
    @PostMapping("/triage-rules")
    public ApiResponse<TriageRuleView> createRule(@Valid @RequestBody TriageRuleRequest request) {
        return ApiResponse.ok(triageService.createRule(request));
    }

    @Operation(summary = "修改分诊规则")
    @PutMapping("/triage-rules/{id}")
    public ApiResponse<TriageRuleView> updateRule(@PathVariable Long id, @Valid @RequestBody TriageRuleRequest request) {
        return ApiResponse.ok(triageService.updateRule(id, request));
    }

    @Operation(summary = "删除分诊规则")
    @DeleteMapping("/triage-rules/{id}")
    public ApiResponse<Void> deleteRule(@PathVariable Long id) {
        triageService.deleteRule(id);
        return ApiResponse.ok();
    }

    @Operation(summary = "用户列表")
    @GetMapping("/users")
    public ApiResponse<List<UserRow>> users(@RequestParam(required = false) String role,
                                            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(directoryService.users(role, keyword));
    }

    @Operation(summary = "启用或停用用户")
    @PutMapping("/users/{id}/status")
    public ApiResponse<UserRow> status(@PathVariable Long id, @Valid @RequestBody UserStatusRequest request) {
        return ApiResponse.ok(directoryService.updateStatus(id, request.status()));
    }

    @Operation(summary = "爽约记录")
    @GetMapping("/noshows")
    public ApiResponse<List<NoShowView>> noShows(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                 @RequestParam(required = false) Long departmentId) {
        return ApiResponse.ok(queryService.noShows(from, to, departmentId));
    }

    @Operation(summary = "挂号查询")
    @GetMapping("/appointments")
    public ApiResponse<List<AppointmentView>> appointments(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                                           @RequestParam(required = false) VisitStatus status,
                                                           @RequestParam(required = false) Long departmentId,
                                                           @RequestParam(required = false) Long doctorId) {
        return ApiResponse.ok(queryService.appointments(date, status, departmentId, doctorId));
    }
}
