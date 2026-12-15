package com.clinic.appointment.web;

import com.clinic.appointment.common.ApiResponse;
import com.clinic.appointment.common.DateRanges;
import com.clinic.appointment.dto.Views.DepartmentView;
import com.clinic.appointment.dto.Views.DoctorView;
import com.clinic.appointment.dto.Views.ScheduleView;
import com.clinic.appointment.service.CatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "号源目录")
@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    private final CatalogService catalogService;
    private final Clock clock;

    public CatalogController(CatalogService catalogService, Clock clock) {
        this.catalogService = catalogService;
        this.clock = clock;
    }

    @Operation(summary = "启用科室")
    @GetMapping("/departments")
    public ApiResponse<List<DepartmentView>> departments() {
        return ApiResponse.ok(catalogService.departments());
    }

    @Operation(summary = "科室下的启用医生")
    @GetMapping("/departments/{id}/doctors")
    public ApiResponse<List<DoctorView>> doctors(@PathVariable Long id) {
        return ApiResponse.ok(catalogService.doctorsOf(id));
    }

    @Operation(summary = "医生详情")
    @GetMapping("/doctors/{id}")
    public ApiResponse<DoctorView> doctor(@PathVariable Long id) {
        return ApiResponse.ok(catalogService.doctor(id));
    }

    @Operation(summary = "医生已发布排班")
    @GetMapping("/doctors/{id}/schedules")
    public ApiResponse<List<ScheduleView>> doctorSchedules(@PathVariable Long id,
                                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        DateRanges.Range range = DateRanges.forward(from, to, LocalDate.now(clock), 14);
        return ApiResponse.ok(catalogService.doctorSchedules(id, range.from(), range.to()));
    }

    @Operation(summary = "科室已发布排班")
    @GetMapping("/departments/{id}/schedules")
    public ApiResponse<List<ScheduleView>> departmentSchedules(@PathVariable Long id,
                                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        DateRanges.Range range = DateRanges.forward(from, to, LocalDate.now(clock), 14);
        return ApiResponse.ok(catalogService.departmentSchedules(id, range.from(), range.to()));
    }
}
