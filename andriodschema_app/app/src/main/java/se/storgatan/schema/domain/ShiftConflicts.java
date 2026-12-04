package se.storgatan.schema.domain;

import java.util.List;

public final class ShiftConflicts {
    private ShiftConflicts() {}

    public static Shift findConflict(Shift candidate, List<Shift> myShifts) {
        for (Shift mine : myShifts) {
            if (!mine.getId().equals(candidate.getId()) && mine.getDate().equals(candidate.getDate())) {
                return mine;
            }
        }
        return null;
    }

    public static boolean conflicts(Shift candidate, List<Shift> myShifts) {
        return findConflict(candidate, myShifts) != null;
    }
}
