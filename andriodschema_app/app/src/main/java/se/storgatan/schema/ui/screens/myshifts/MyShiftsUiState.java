package se.storgatan.schema.ui.screens.myshifts;

import java.util.Collections;
import java.util.List;

import se.storgatan.schema.domain.Shift;

public class MyShiftsUiState {
    private final boolean loading;
    private final List<Shift> shifts;
    private final String error;
    private final boolean refreshing;

    public MyShiftsUiState() {
        this(true, Collections.emptyList(), null, false);
    }

    public MyShiftsUiState(boolean loading, List<Shift> shifts, String error, boolean refreshing) {
        this.loading = loading;
        this.shifts = shifts;
        this.error = error;
        this.refreshing = refreshing;
    }

    public boolean isLoading() { return loading; }
    public List<Shift> getShifts() { return shifts; }
    public String getError() { return error; }
    public boolean isRefreshing() { return refreshing; }

    public MyShiftsUiState withLoaded(List<Shift> shifts) {
        return new MyShiftsUiState(false, shifts, null, false);
    }

    public MyShiftsUiState withError(String error) {
        return new MyShiftsUiState(false, this.shifts, error, false);
    }

    public MyShiftsUiState withRefreshing() {
        return new MyShiftsUiState(false, shifts, null, true);
    }
}
