package com.clinic.appointment.domain;

/**
 * 就诊状态。合法流转见 {@code VisitStateMachine}。
 */
public enum VisitStatus {
    UNPAID,
    BOOKED,
    CHECKED_IN,
    IN_VISIT,
    COMPLETED,
    CANCELLED,
    NO_SHOW
}
