package com.clinic.appointment.visit;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.domain.VisitStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VisitStateMachineTest {

    @Test
    void allowsDocumentedTransitions() {
        assertTrue(VisitStateMachine.canTransit(VisitStatus.UNPAID, VisitStatus.BOOKED));
        assertTrue(VisitStateMachine.canTransit(VisitStatus.UNPAID, VisitStatus.CANCELLED));
        assertTrue(VisitStateMachine.canTransit(VisitStatus.BOOKED, VisitStatus.CHECKED_IN));
        assertTrue(VisitStateMachine.canTransit(VisitStatus.BOOKED, VisitStatus.CANCELLED));
        assertTrue(VisitStateMachine.canTransit(VisitStatus.BOOKED, VisitStatus.NO_SHOW));
        assertTrue(VisitStateMachine.canTransit(VisitStatus.CHECKED_IN, VisitStatus.IN_VISIT));
        assertTrue(VisitStateMachine.canTransit(VisitStatus.IN_VISIT, VisitStatus.COMPLETED));
        assertTrue(VisitStateMachine.canTransit(VisitStatus.IN_VISIT, VisitStatus.CHECKED_IN));
    }

    @Test
    void rejectsIllegalTransitionWithExplicitMessage() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> VisitStateMachine.transit(VisitStatus.COMPLETED, VisitStatus.BOOKED));
        assertEquals("不允许的状态变更：已完成 → 已预约", ex.getMessage());
        assertFalse(VisitStateMachine.canTransit(VisitStatus.CHECKED_IN, VisitStatus.CANCELLED));
        assertFalse(VisitStateMachine.canTransit(VisitStatus.NO_SHOW, VisitStatus.BOOKED));
        assertFalse(VisitStateMachine.canTransit(VisitStatus.CANCELLED, VisitStatus.BOOKED));
    }
}
