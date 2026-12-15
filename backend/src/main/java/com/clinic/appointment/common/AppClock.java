package com.clinic.appointment.common;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 与容器中的 {@link Clock} 保持同一实例，供实体回调这类无法注入的地方取当前时间。
 * 业务代码应直接注入 {@link Clock}，不要调用 {@code LocalDateTime.now()}。
 */
public final class AppClock {

    private static volatile Clock clock = Clock.systemDefaultZone();

    private AppClock() {
    }

    public static void bind(Clock clock) {
        AppClock.clock = clock;
    }

    public static Clock get() {
        return clock;
    }

    public static LocalDateTime dateTime() {
        return LocalDateTime.now(clock);
    }

    public static LocalDate date() {
        return LocalDate.now(clock);
    }

    public static LocalTime time() {
        return LocalTime.now(clock);
    }
}
