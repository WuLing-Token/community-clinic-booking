package com.clinic.appointment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "clinic")
public record ClinicProperties(Booking booking, Reminder reminder, FollowUp followUp) {

    public record Booking(int holdMinutes, int maxPerDay, int noshowLimit, int noshowWindowDays, int noshowGraceMinutes) {
    }

    public record Reminder(int dayBeforeHours, int hourBeforeHours, long scanMs) {
    }

    public record FollowUp(int defaultDays) {
    }
}
