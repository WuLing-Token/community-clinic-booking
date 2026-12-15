package com.clinic.appointment.common;

import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.VisitStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class QueuePositionsTest {

    @Test
    void aheadCountIncludesCurrentVisitAndEarlierWaiting() {
        Appointment first = waiting(1L, 1, false);
        Appointment current = visit(2L, 2);
        Appointment self = waiting(3L, 3, false);
        Appointment passed = waiting(4L, 4, true);
        var snap = QueuePositions.of(self, List.of(first, current, self, passed));
        assertEquals(2, snap.aheadCount());
        assertEquals(2, snap.currentQueueNo());
        assertEquals("患者2", snap.currentVisitorName());

        var firstSnap = QueuePositions.of(first, List.of(first, current, self, passed));
        assertEquals(1, firstSnap.aheadCount());

        var passedSnap = QueuePositions.of(passed, List.of(first, current, self, passed));
        assertEquals(3, passedSnap.aheadCount());
    }

    @Test
    void aheadCountIsNullBeforeCheckIn() {
        Appointment booked = waiting(1L, null, false);
        booked.setStatus(VisitStatus.BOOKED);
        var snap = QueuePositions.of(booked, List.of(booked));
        assertNull(snap.aheadCount());
    }

    private static Appointment waiting(Long id, Integer queueNo, boolean passed) {
        Appointment row = new Appointment();
        row.setId(id);
        row.setQueueNo(queueNo);
        row.setStatus(VisitStatus.CHECKED_IN);
        row.setPassed(passed);
        row.setVisitorName("患者" + id);
        row.setPeriod("AM");
        return row;
    }

    private static Appointment visit(Long id, int queueNo) {
        Appointment row = waiting(id, queueNo, false);
        row.setStatus(VisitStatus.IN_VISIT);
        return row;
    }
}
