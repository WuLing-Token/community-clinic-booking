package com.clinic.appointment.common;

import java.time.LocalDate;

/**
 * 查询日期缺省时补齐区间，并拒绝起止颠倒。
 */
public final class DateRanges {

    private DateRanges() {
    }

    public record Range(LocalDate from, LocalDate to) {
    }

    public static Range forward(LocalDate from, LocalDate to, LocalDate today, int days) {
        LocalDate end = to != null ? to : (from != null ? from.plusDays(days - 1L) : today.plusDays(days - 1L));
        LocalDate start = from != null ? from : end.minusDays(days - 1L);
        return check(start, end);
    }

    public static Range ending(LocalDate from, LocalDate to, LocalDate today, int days) {
        LocalDate end = to != null ? to : today;
        LocalDate start = from != null ? from : end.minusDays(days - 1L);
        return check(start, end);
    }

    private static Range check(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) {
            throw new BusinessException("开始日期不能晚于结束日期");
        }
        return new Range(start, end);
    }
}
