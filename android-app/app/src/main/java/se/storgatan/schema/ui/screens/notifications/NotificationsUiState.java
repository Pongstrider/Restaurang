package se.storgatan.schema.ui.screens.notifications;

import java.util.Collections;
import java.util.List;

import se.storgatan.schema.domain.Notification;
import se.storgatan.schema.domain.SwapRequest;

public class NotificationsUiState {
    private final List<Notification> notifications;
    private final List<SwapRequest> swaps;
    private final boolean isLoading;
    private final boolean isRefreshing;
    private final String processingSwapId;
    private final String error;

    public NotificationsUiState() {
        this(Collections.emptyList(), Collections.emptyList(), true, false, null, null);
    }

    public NotificationsUiState(List<Notification> notifications, List<SwapRequest> swaps,
                                boolean isLoading, boolean isRefreshing,
                                String processingSwapId, String error) {
        this.notifications = notifications;
        this.swaps = swaps;
        this.isLoading = isLoading;
        this.isRefreshing = isRefreshing;
        this.processingSwapId = processingSwapId;
        this.error = error;
    }

    public List<Notification> getNotifications() { return notifications; }
    public List<SwapRequest> getSwaps() { return swaps; }
    public boolean isLoading() { return isLoading; }
    public boolean isRefreshing() { return isRefreshing; }
    public String getProcessingSwapId() { return processingSwapId; }
    public String getError() { return error; }
}
