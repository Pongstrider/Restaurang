package se.storgatan.schema.ui.screens.notifications;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import se.storgatan.schema.domain.ErrorUtils;
import se.storgatan.schema.domain.Notification;
import se.storgatan.schema.domain.ShiftRepository;
import se.storgatan.schema.domain.SwapRequest;

@HiltViewModel
public class NotificationsViewModel extends ViewModel {

    private final ShiftRepository shiftRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<NotificationsUiState> _state = new MutableLiveData<>(new NotificationsUiState());
    private final Observer<Integer> changesObserver = val -> load(true);

    public LiveData<NotificationsUiState> getState() { return _state; }

    @Inject
    public NotificationsViewModel(ShiftRepository shiftRepository) {
        this.shiftRepository = shiftRepository;
        load(false);
        shiftRepository.getChanges().observeForever(changesObserver);
    }

    public void refresh() {
        NotificationsUiState current = _state.getValue();
        if (current != null) {
            _state.postValue(new NotificationsUiState(current.getNotifications(), current.getSwaps(), false, true, null, null));
        }
        load(true);
    }

    public void acceptSwap(String swapId) {
        NotificationsUiState current = _state.getValue();
        if (current == null) return;
        _state.postValue(new NotificationsUiState(current.getNotifications(), current.getSwaps(), false, false, swapId, null));
        executor.execute(() -> {
            try {
                shiftRepository.acceptSwap(swapId);
                load(true);
            } catch (Exception e) {
                NotificationsUiState s = _state.getValue();
                _state.postValue(new NotificationsUiState(
                        s != null ? s.getNotifications() : Collections.emptyList(),
                        s != null ? s.getSwaps() : Collections.emptyList(),
                        false, false, null, ErrorUtils.userMessage(e)));
            }
        });
    }

    public void declineSwap(String swapId) {
        NotificationsUiState current = _state.getValue();
        if (current == null) return;
        _state.postValue(new NotificationsUiState(current.getNotifications(), current.getSwaps(), false, false, swapId, null));
        executor.execute(() -> {
            try {
                shiftRepository.declineSwap(swapId);
                load(true);
            } catch (Exception e) {
                NotificationsUiState s = _state.getValue();
                _state.postValue(new NotificationsUiState(
                        s != null ? s.getNotifications() : Collections.emptyList(),
                        s != null ? s.getSwaps() : Collections.emptyList(),
                        false, false, null, ErrorUtils.userMessage(e)));
            }
        });
    }

    private void load(boolean silent) {
        if (!silent) _state.postValue(new NotificationsUiState());
        executor.execute(() -> {
            try {
                List<Notification> notifications = shiftRepository.notifications();
                List<SwapRequest> swaps = shiftRepository.incomingSwaps();
                List<String> unreadIds = new ArrayList<>();
                for (Notification n : notifications) {
                    if (!n.isRead()) unreadIds.add(n.getId());
                }
                if (!unreadIds.isEmpty()) {
                    shiftRepository.markNotificationsRead(unreadIds);
                }
                _state.postValue(new NotificationsUiState(notifications, swaps, false, false, null, null));
            } catch (Exception e) {
                _state.postValue(new NotificationsUiState(Collections.emptyList(), Collections.emptyList(), false, false, null, ErrorUtils.userMessage(e)));
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        shiftRepository.getChanges().removeObserver(changesObserver);
        executor.shutdownNow();
    }
}
