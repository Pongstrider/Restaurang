package se.storgatan.schema.ui.screens.available;

import java.util.Collections;
import java.util.List;

public class AvailableUiState {
    private final List<AvailableShiftItem> items;
    private final boolean isLoading;
    private final boolean isRefreshing;
    private final String claimingId;
    private final String error;
    private final String claimedShiftId;

    public AvailableUiState() {
        this(Collections.emptyList(), true, false, null, null, null);
    }

    public AvailableUiState(List<AvailableShiftItem> items, boolean isLoading, boolean isRefreshing,
                            String claimingId, String error, String claimedShiftId) {
        this.items = items;
        this.isLoading = isLoading;
        this.isRefreshing = isRefreshing;
        this.claimingId = claimingId;
        this.error = error;
        this.claimedShiftId = claimedShiftId;
    }

    public List<AvailableShiftItem> getItems() { return items; }
    public boolean isLoading() { return isLoading; }
    public boolean isRefreshing() { return isRefreshing; }
    public String getClaimingId() { return claimingId; }
    public String getError() { return error; }
    public String getClaimedShiftId() { return claimedShiftId; }
}
