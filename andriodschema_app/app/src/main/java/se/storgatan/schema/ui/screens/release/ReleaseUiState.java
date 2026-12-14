package se.storgatan.schema.ui.screens.release;

import java.util.Collections;
import java.util.List;

import se.storgatan.schema.domain.Employee;
import se.storgatan.schema.domain.Shift;

public class ReleaseUiState {
    private final Shift shift;
    private final List<Employee> colleagues;
    private final String reason;
    private final boolean targetAll;
    private final Employee selectedColleague;
    private final boolean submitting;
    private final boolean success;
    private final String error;
    private final boolean loaded;

    public ReleaseUiState() {
        this(null, Collections.emptyList(), "", true, null, false, false, null, false);
    }

    public ReleaseUiState(Shift shift, List<Employee> colleagues, String reason, boolean targetAll,
                          Employee selectedColleague, boolean submitting, boolean success, String error, boolean loaded) {
        this.shift = shift;
        this.colleagues = colleagues;
        this.reason = reason;
        this.targetAll = targetAll;
        this.selectedColleague = selectedColleague;
        this.submitting = submitting;
        this.success = success;
        this.error = error;
        this.loaded = loaded;
    }

    public Shift getShift() { return shift; }
    public List<Employee> getColleagues() { return colleagues; }
    public String getReason() { return reason; }
    public boolean isTargetAll() { return targetAll; }
    public Employee getSelectedColleague() { return selectedColleague; }
    public boolean isSubmitting() { return submitting; }
    public boolean isSuccess() { return success; }
    public String getError() { return error; }
    public boolean isLoaded() { return loaded; }

    public ReleaseUiState withReason(String reason) {
        return new ReleaseUiState(shift, colleagues, reason, targetAll, selectedColleague, false, false, null, loaded);
    }

    public ReleaseUiState withTargetAll() {
        return new ReleaseUiState(shift, colleagues, reason, true, null, false, false, null, loaded);
    }

    public ReleaseUiState withSelectedColleague(Employee c) {
        return new ReleaseUiState(shift, colleagues, reason, false, c, false, false, null, loaded);
    }

    public ReleaseUiState withSubmitting() {
        return new ReleaseUiState(shift, colleagues, reason, targetAll, selectedColleague, true, false, null, loaded);
    }

    public ReleaseUiState withSuccess() {
        return new ReleaseUiState(shift, colleagues, reason, targetAll, selectedColleague, false, true, null, loaded);
    }

    public ReleaseUiState withSuccessConsumed() {
        return new ReleaseUiState(shift, colleagues, reason, targetAll, selectedColleague, false, false, null, loaded);
    }

    public ReleaseUiState withSubmitError(String error) {
        return new ReleaseUiState(shift, colleagues, reason, targetAll, selectedColleague, false, false, error, loaded);
    }
}
