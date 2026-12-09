package se.storgatan.schema.ui.screens.calendar;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import se.storgatan.schema.domain.Shift;

public final class CalendarDay {
    private final LocalDate date;
    private final boolean currentMonth;
    private final boolean today;
    private final boolean selected;
    private final List<Shift> shifts;

    public CalendarDay(LocalDate date, boolean currentMonth, boolean today,
                       boolean selected, List<Shift> shifts) {
        this.date = date;
        this.currentMonth = currentMonth;
        this.today = today;
        this.selected = selected;
        this.shifts = shifts != null ? shifts : Collections.emptyList();
    }

    public LocalDate getDate() { return date; }
    public boolean isCurrentMonth() { return currentMonth; }
    public boolean isToday() { return today; }
    public boolean isSelected() { return selected; }
    public List<Shift> getShifts() { return shifts; }
    public int getDayOfMonth() { return date.getDayOfMonth(); }
}
