package se.storgatan.schema.ui.screens.detail;

import java.util.Collections;
import java.util.List;

import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.SwapRequest;

public class ShiftDetailUiState {
    private final Shift shift;
    private final List<SwapRequest> swapRequests;
    private final boolean isLoading;
    private final String error;

    public ShiftDetailUiState() { this(null, Collections.emptyList(), true, null); }

    public ShiftDetailUiState(Shift shift, List<SwapRequest> swapRequests, boolean isLoading, String error) {
        this.shift = shift; this.swapRequests = swapRequests; this.isLoading = isLoading; this.error = error;
    }

    public Shift getShift() { return shift; }
    public List<SwapRequest> getSwapRequests() { return swapRequests; }
    public boolean isLoading() { return isLoading; }
    public String getError() { return error; }
}
