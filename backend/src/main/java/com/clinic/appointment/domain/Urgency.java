package com.clinic.appointment.domain;

public enum Urgency {
    NORMAL,
    PRIORITY,
    EMERGENCY;

    public Urgency higher(Urgency other) {
        return this.ordinal() >= other.ordinal() ? this : other;
    }
}
