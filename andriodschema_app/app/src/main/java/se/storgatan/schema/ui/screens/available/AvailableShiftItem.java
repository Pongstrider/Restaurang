package se.storgatan.schema.ui.screens.available;

import se.storgatan.schema.domain.Shift;

public class AvailableShiftItem {
    private final Shift shift;
    private final boolean conflictsWithMine;
    private final Shift conflictingShift;

    public AvailableShiftItem(Shift shift, boolean conflictsWithMine, Shift conflictingShift) {
        this.shift = shift;
        this.conflictsWithMine = conflictsWithMine;
        this.conflictingShift = conflictingShift;
    }

    public Shift getShift() { return shift; }
    public boolean isConflictsWithMine() { return conflictsWithMine; }
    public boolean getConflictsWithMine() { return conflictsWithMine; }
    public Shift getConflictingShift() { return conflictingShift; }
}
