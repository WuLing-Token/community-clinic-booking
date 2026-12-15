package com.clinic.appointment.common;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SlotCutterTest {

    @Test
    void cutsEvenMorningShiftIntoSevenSlots() {
        List<LocalTime[]> pieces = SlotCutter.cut(LocalTime.of(8, 0), LocalTime.of(11, 30), 30);
        assertEquals(7, pieces.size());
        assertEquals(LocalTime.of(8, 0), pieces.get(0)[0]);
        assertEquals(LocalTime.of(8, 30), pieces.get(0)[1]);
        assertEquals(LocalTime.of(11, 0), pieces.get(6)[0]);
        assertEquals(LocalTime.of(11, 30), pieces.get(6)[1]);
    }

    @Test
    void keepsShortTail() {
        List<LocalTime[]> pieces = SlotCutter.cut(LocalTime.of(8, 0), LocalTime.of(8, 20), 30);
        assertEquals(1, pieces.size());
        assertEquals(LocalTime.of(8, 20), pieces.get(0)[1]);
    }

    @Test
    void rejectsReversedRange() {
        assertThrows(BusinessException.class,
                () -> SlotCutter.cut(LocalTime.of(11, 0), LocalTime.of(8, 0), 30));
    }
}
