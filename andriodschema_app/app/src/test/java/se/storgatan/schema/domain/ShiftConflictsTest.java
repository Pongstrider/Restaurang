package se.storgatan.schema.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ShiftConflictsTest {

    private Shift shift(String id, int day, ShiftType type, ShiftStatus status) {
        LocalTime start = type == ShiftType.DAY ? LocalTime.of(10, 0) : LocalTime.of(16, 0);
        LocalTime end = type == ShiftType.DAY ? LocalTime.of(15, 0) : LocalTime.of(23, 0);
        return new Shift(id, LocalDate.of(2026, 12, day), type, start, end, "e-erik", status);
    }

    private Shift shift(String id, int day, ShiftType type) {
        return shift(id, day, type, ShiftStatus.ASSIGNED);
    }

    private final List<Shift> mine = Arrays.asList(
            shift("m1", 1, ShiftType.EVENING),
            shift("m2", 4, ShiftType.EVENING)
    );

    @Test
    public void sameDayConflictsEvenIfTimesDoNotOverlap() {
        Shift lunchSameDay = shift("x", 4, ShiftType.DAY);
        assertEquals("m2", ShiftConflicts.findConflict(lunchSameDay, mine).getId());
    }

    @Test
    public void differentDayDoesNotConflict() {
        assertNull(ShiftConflicts.findConflict(shift("x", 3, ShiftType.EVENING), mine));
    }

    @Test
    public void sameShiftDoesNotConflictWithItself() {
        assertFalse(ShiftConflicts.conflicts(mine.get(0), mine));
    }

    @Test
    public void ownReleasedShiftStillCountsAsMine() {
        List<Shift> released = Collections.singletonList(shift("m3", 5, ShiftType.EVENING, ShiftStatus.RELEASED));
        assertTrue(ShiftConflicts.conflicts(shift("x", 5, ShiftType.DAY), released));
    }

    @Test
    public void noOwnShiftsMeansNoConflict() {
        assertFalse(ShiftConflicts.conflicts(shift("x", 5, ShiftType.DAY), Collections.emptyList()));
    }
}
