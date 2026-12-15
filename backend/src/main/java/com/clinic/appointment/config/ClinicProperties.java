package com.clinic.appointment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "clinic")
public record ClinicProperties(
        @DefaultValue("Asia/Shanghai") String timezone,
        Booking booking,
        Reminder reminder,
        FollowUp followUp) {

    public record Booking(int holdMinutes, int maxPerDay, int noshowLimit, int noshowWindowDays, int noshowGraceMinutes) {
    }

    public record Reminder(int dayBeforeHours, int hourBeforeHours, long scanMs) {
    }

    public record FollowUp(int defaultDays) {
    }
}
