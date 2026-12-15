package com.clinic.appointment.support;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Instant;
import java.time.ZoneId;

/**
 * 替换应用里的系统时钟。2026-12-15 09:00（上海）。
 */
public class TestClockConfig {

    @Bean
    @Primary
    public AdjustableClock testClock() {
        return new AdjustableClock(Instant.parse("2026-12-15T01:00:00Z"), ZoneId.of("Asia/Shanghai"));
    }
}
