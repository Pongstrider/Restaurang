package se.storgatan.schema.ui.screens.calendar;

import java.util.Collections;
import java.util.List;

import se.storgatan.schema.domain.Shift;

public class CalendarUiState {
    private final boolean loading;
    private final List<Shift> shifts;
    private final String error;
    private final boolean refreshing;

    public CalendarUiState() {
        this(true, Collections.emptyList(), null, false);
    }

    public CalendarUiState(boolean loading, List<Shift> shifts, String error, boolean refreshing) {
        this.loading = loading;
        this.shifts = shifts;
        this.error = error;
        this.refreshing = refreshing;
    }

    public boolean isLoading() { return loading; }
    public List<Shift> getShifts() { return shifts; }
    public String getError() { return error; }
    public boolean isRefreshing() { return refreshing; }

    public CalendarUiState withLoaded(List<Shift> shifts) {
        return new CalendarUiState(false, shifts, null, false);
    }

    public CalendarUiState withError(String error) {
        return new CalendarUiState(false, this.shifts, error, false);
    }

    public CalendarUiState withRefreshing() {
        return new CalendarUiState(false, shifts, null, true);
    }
}
