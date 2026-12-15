package com.clinic.appointment.common;

import com.clinic.appointment.domain.PayStatus;
import com.clinic.appointment.domain.Urgency;
import com.clinic.appointment.domain.VisitStatus;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public final class Labels {

    private Labels() {
    }

    public static String period(String period) {
        if ("AM".equals(period)) {
            return "上午";
        }
        if ("PM".equals(period)) {
            return "下午";
        }
        return period == null ? "" : period;
    }

    public static String weekday(int weekday) {
        return switch (weekday) {
            case 1 -> "周一";
            case 2 -> "周二";
            case 3 -> "周三";
            case 4 -> "周四";
            case 5 -> "周五";
            case 6 -> "周六";
            case 7 -> "周日";
            default -> "周" + weekday;
        };
    }

    public static String visit(VisitStatus status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case UNPAID -> "待支付";
            case BOOKED -> "已预约";
            case CHECKED_IN -> "候诊中";
            case IN_VISIT -> "就诊中";
            case COMPLETED -> "已完成";
            case CANCELLED -> "已取消";
            case NO_SHOW -> "爽约";
        };
    }

    public static String pay(PayStatus status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case UNPAID -> "待支付";
            case PAID -> "已支付";
            case REFUNDED -> "已退款";
            case CLOSED -> "已关闭";
        };
    }

    public static String urgency(Urgency urgency) {
        if (urgency == null) {
            return "";
        }
        return switch (urgency) {
            case NORMAL -> "一般";
            case PRIORITY -> "优先";
            case EMERGENCY -> "急症";
        };
    }

    public static String messageType(String type) {
        if (type == null) {
            return "";
        }
        return switch (type) {
            case "BOOKED" -> "预约成功";
            case "CANCELLED" -> "预约取消";
            case "REFUND" -> "退款";
            case "PAY_TIMEOUT" -> "超时取消";
            case "QUEUE_CALL" -> "叫号提醒";
            case "QUEUE_SOON" -> "即将轮到";
            case "CHECK_IN" -> "签到";
            case "PASSED" -> "过号";
            case "DAY_BEFORE" -> "就诊前提醒";
            case "HOUR_BEFORE" -> "即将就诊";
            case "NO_SHOW" -> "爽约记录";
            case "FOLLOW_UP" -> "慢病复诊";
            case "COMPLETED" -> "就诊完成";
            default -> type;
        };
    }

    public static List<String> splitTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,，]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    public static String joinTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return null;
        }
        String joined = tags.stream().map(String::trim).filter(s -> !s.isEmpty()).distinct()
                .collect(Collectors.joining(","));
        return joined.isEmpty() ? null : joined;
    }
}
