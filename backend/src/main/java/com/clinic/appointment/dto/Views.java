package com.clinic.appointment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 业务接口响应体。字段名与 docs/api.md 一致。
 */
public final class Views {

    private Views() {
    }

    public record DepartmentView(Long id, String name, String code, String description, String location,
                                 BigDecimal regFee, Integer sortOrder, Boolean enabled, long doctorCount) {
    }

    public record DoctorView(Long id, Long userId, String username, String realName, String phone,
                             Long departmentId, String departmentName, String title, String specialty,
                             String introduction, Boolean enabled) {
    }

    public record TemplateView(Long id, Long doctorId, String doctorName, Long departmentId, String departmentName,
                               Integer weekday, String weekdayLabel, String period, String periodLabel,
                               LocalTime startTime, LocalTime endTime, Integer slotMinutes, Integer capacity,
                               Boolean enabled) {
    }

    public record SlotView(Long id, Integer slotIndex, LocalTime startTime, LocalTime endTime,
                           Integer capacity, Integer bookedCount, Integer remaining, boolean expired) {
    }

    public record ScheduleView(Long id, Long doctorId, String doctorName, String title, Long departmentId,
                               String departmentName, String location, LocalDate workDate, String period,
                               String periodLabel, String status, List<SlotView> slots) {
    }

    public record VisitorView(Long id, String name, String relationship, String sex, Integer age, String phone,
                              String idCard, Boolean chronicFlag, List<String> chronicTags, String chronicNote,
                              long noShowCount) {
    }

    public record AppointmentView(Long id, String appointmentNo, Long visitorId, String visitorName,
                                  String visitorSex, Integer visitorAge, Boolean chronicFlag, List<String> chronicTags,
                                  Boolean chronicRevisit, Long departmentId, String departmentName, String location,
                                  Long doctorId, String doctorName, String doctorTitle, LocalDate workDate,
                                  String period, String periodLabel, LocalTime visitTime, LocalTime visitEndTime,
                                  Integer queueNo, String status, String statusLabel, BigDecimal regFee,
                                  String payStatus, String payStatusLabel, LocalDateTime holdExpireAt,
                                  String symptomText, String urgency, String urgencyLabel, String diagnosis,
                                  LocalDate followUpDate, Boolean passed, String cancelReason,
                                  LocalDateTime checkInAt, LocalDateTime calledAt, LocalDateTime finishedAt,
                                  LocalDateTime createdAt, Integer aheadCount, Integer currentQueueNo) {
    }

    public record MessageView(Long id, String type, String typeLabel, String title, String content, String status,
                              Boolean readFlag, LocalDateTime planTime, LocalDateTime sentTime, Long appointmentId) {
    }

    public record RecommendationView(Long departmentId, String departmentName, String location, BigDecimal regFee,
                                     int score, int confidence, String reason) {
    }

    public record TriageView(String urgency, String urgencyLabel, boolean redFlag, String advice, List<String> hits,
                             List<RecommendationView> recommendations) {
    }

    public record QueueView(Long appointmentId, String status, String statusLabel, Integer queueNo,
                            Integer aheadCount, String currentVisitorName, Integer currentQueueNo,
                            String doctorName, String departmentName, String location, Boolean passed) {
    }

    public record UnreadCount(long count) {
    }

    public record GenerateResult(int createdSchedules, int createdSlots, int skipped) {
    }

    public record TodayView(LocalDate date, Long doctorId, String doctorName, String departmentName,
                            long waitingCount, AppointmentView inVisit, long completedCount, long bookedCount,
                            long noShowCount, List<AppointmentView> items) {
    }

    public record DailyStat(LocalDate date, long bookings, long visits, long noShow, long slotCapacity,
                            long slotUsed, double usageRate) {
    }

    public record NamedStat(Long id, String name, long bookings, long visits, long noShow, long slotCapacity,
                            long slotUsed, double usageRate) {
    }

    public record DoctorStat(Long id, String name, String departmentName, long bookings, long visits, long noShow,
                             long slotCapacity, long slotUsed, double usageRate) {
    }

    public record PieItem(String name, long value) {
    }

    public record StatsView(LocalDate from, LocalDate to, long slotCapacity, long slotUsed, double slotUsageRate,
                            long visitCount, long bookingCount, long noShowCount, double noShowRate,
                            List<DailyStat> daily, List<NamedStat> byDepartment, List<DoctorStat> byDoctor,
                            List<PieItem> statusPie) {
    }

    public record UserRow(Long id, String username, String realName, String role, String phone, String sex,
                          Integer age, String status, long noShowCount) {
    }

    public record NoShowView(Long id, Long appointmentId, String appointmentNo, String visitorName,
                             String doctorName, String departmentName, LocalDate workDate, String reason,
                             LocalDateTime recordedAt) {
    }

    public record TriageRuleView(Long id, String keyword, Long departmentId, String departmentName, Integer weight,
                                 String urgency, Boolean redFlag, Integer minAge, Integer maxAge, String sex,
                                 Boolean enabled, String advice) {
    }
}
