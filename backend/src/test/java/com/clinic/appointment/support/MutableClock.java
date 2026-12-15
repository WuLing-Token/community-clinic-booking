package com.clinic.appointment.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 测试里可固定、可拨动的时钟。生产代码应注入 {@link Clock}，不要直接调用 {@code now()}。
 */
public final class MutableClock extends Clock {

    private final ZoneId zone;
    private Instant instant;

    public MutableClock(LocalDateTime start, ZoneId zone) {
        this.zone = zone;
        this.instant = start.atZone(zone).toInstant();
    }

    public synchronized void set(LocalDateTime time) {
        this.instant = time.atZone(zone).toInstant();
    }

    public synchronized void advance(Duration duration) {
        this.instant = this.instant.plus(duration);
    }

    public synchronized LocalDateTime localDateTime() {
        return LocalDateTime.ofInstant(instant, zone);
    }

    public synchronized LocalDate today() {
        return localDateTime().toLocalDate();
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zoneId) {
        return Clock.fixed(instant(), zoneId);
    }

    @Override
    public synchronized Instant instant() {
        return instant;
    }
}
