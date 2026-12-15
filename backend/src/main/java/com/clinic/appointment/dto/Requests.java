package com.clinic.appointment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 业务接口请求体。字段名与 docs/api.md 一致。
 */
public final class Requests {

    private Requests() {
    }

    public record ProfileUpdate(
            @NotBlank(message = "请输入姓名") @Size(max = 50, message = "姓名过长") String realName,
            String phone,
            String email,
            String sex,
            Integer age,
            String idCard
    ) {
    }

    public record VisitorRequest(
            @NotBlank(message = "请输入就诊人姓名") @Size(max = 50, message = "姓名过长") String name,
            @NotBlank(message = "请选择与本人关系") String relationship,
            String sex,
            Integer age,
            String phone,
            String idCard,
            Boolean chronicFlag,
            List<String> chronicTags,
            String chronicNote
    ) {
    }

    public record TriageRequest(String symptomText, List<String> tags, Integer age, String sex) {
    }

    public record BookRequest(
            @NotNull(message = "请选择号源") Long slotId,
            @NotNull(message = "请选择就诊人") Long visitorId,
            @Size(max = 1000, message = "症状描述过长") String symptomText,
            List<String> tags
    ) {
    }

    public record CancelRequest(String reason) {
    }

    public record RescheduleRequest(@NotNull(message = "请选择号源") Long slotId) {
    }

    public record CompleteRequest(
            @NotNull(message = "请指定挂号单") Long appointmentId,
            @NotBlank(message = "请填写诊断") @Size(max = 1000, message = "诊断过长") String diagnosis,
            LocalDate followUpDate
    ) {
    }

    public record NoShowRequest(@NotNull(message = "请指定挂号单") Long appointmentId) {
    }

    public record DepartmentRequest(
            @NotBlank(message = "请输入科室名称") @Size(max = 50) String name,
            @NotBlank(message = "请输入科室编码") @Size(max = 30) String code,
            @Size(max = 500) String description,
            @Size(max = 100) String location,
            @NotNull(message = "请输入挂号费") BigDecimal regFee,
            @NotNull(message = "请输入排序") Integer sortOrder,
            @NotNull(message = "请指定是否启用") Boolean enabled
    ) {
    }

    public record DoctorCreateRequest(
            @NotBlank(message = "请输入用户名") @Size(min = 4, max = 20, message = "用户名长度为 4 到 20 位") String username,
            @NotBlank(message = "请输入密码") @Size(min = 6, max = 32, message = "密码长度为 6 到 32 位") String password,
            @NotBlank(message = "请输入姓名") @Size(max = 50) String realName,
            String phone,
            @NotNull(message = "请选择科室") Long departmentId,
            String title,
            String specialty,
            String introduction
    ) {
    }

    public record DoctorUpdateRequest(
            @NotBlank(message = "请输入姓名") @Size(max = 50) String realName,
            String phone,
            @NotNull(message = "请选择科室") Long departmentId,
            String title,
            String specialty,
            String introduction,
            @NotNull(message = "请指定是否启用") Boolean enabled
    ) {
    }

    public record TemplateRequest(
            @NotNull(message = "请选择医生") Long doctorId,
            @NotNull(message = "请选择星期") Integer weekday,
            @NotBlank(message = "请选择上午或下午") String period,
            @NotNull(message = "请填写开始时间") LocalTime startTime,
            @NotNull(message = "请填写结束时间") LocalTime endTime,
            @NotNull(message = "请填写时段粒度") Integer slotMinutes,
            @NotNull(message = "请填写号源数量") Integer capacity,
            @NotNull(message = "请指定是否启用") Boolean enabled
    ) {
    }

    public record GenerateRequest(
            List<Long> doctorIds,
            @NotNull(message = "请填写开始日期") LocalDate startDate,
            @NotNull(message = "请填写结束日期") LocalDate endDate,
            Boolean publish
    ) {
    }

    public record TriageRuleRequest(
            @NotBlank(message = "请输入关键词") @Size(max = 50) String keyword,
            Long departmentId,
            @NotNull(message = "请填写权重") Integer weight,
            @NotBlank(message = "请选择紧急程度") String urgency,
            @NotNull(message = "请指定是否急症") Boolean redFlag,
            Integer minAge,
            Integer maxAge,
            String sex,
            @NotNull(message = "请指定是否启用") Boolean enabled,
            @Size(max = 300) String advice
    ) {
    }

    public record UserStatusRequest(@NotBlank(message = "请指定状态") String status) {
    }
}
