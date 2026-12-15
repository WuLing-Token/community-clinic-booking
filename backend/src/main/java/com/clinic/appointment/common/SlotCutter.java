package com.clinic.appointment.common;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 把半天起止时间按分钟粒度切成号源。尾段不足一个粒度时仍保留，结束时间对齐班次结束。
 */
public final class SlotCutter {

    private SlotCutter() {
    }

    public static List<LocalTime[]> cut(LocalTime start, LocalTime end, int minutes) {
        if (minutes <= 0) {
            throw new BusinessException("时段粒度必须大于 0");
        }
        if (start == null || end == null || !start.isBefore(end)) {
            throw new BusinessException("结束时间必须晚于开始时间");
        }
        List<LocalTime[]> pieces = new ArrayList<>();
        LocalTime cursor = start;
        for (int guard = 0; guard < 500 && cursor.isBefore(end); guard++) {
            LocalTime next = cursor.plusMinutes(minutes);
            if (!next.isAfter(cursor) || next.isAfter(end)) {
                next = end;
            }
            pieces.add(new LocalTime[]{cursor, next});
            cursor = next;
        }
        return pieces;
    }
}
