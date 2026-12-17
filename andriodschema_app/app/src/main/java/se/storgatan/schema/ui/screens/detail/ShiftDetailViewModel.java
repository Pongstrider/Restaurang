package se.storgatan.schema.ui.screens.detail;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import se.storgatan.schema.domain.ErrorUtils;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftRepository;
import se.storgatan.schema.domain.SwapRequest;

@HiltViewModel
public class ShiftDetailViewModel extends ViewModel {
    private final ShiftRepository shiftRepository;
    private final String shiftId;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<ShiftDetailUiState> state =
            new MutableLiveData<>(new ShiftDetailUiState());
    private final Observer<Integer> changesObserver = value -> load();

    @Inject
    public ShiftDetailViewModel(ShiftRepository shiftRepository, SavedStateHandle savedStateHandle) {
        this.shiftRepository = shiftRepository;
        this.shiftId = savedStateHandle.get("shiftId");
        shiftRepository.getChanges().observeForever(changesObserver);
    }

    public LiveData<ShiftDetailUiState> getState() { return state; }

    public void unrelease() {
        executor.execute(() -> {
            try {
                shiftRepository.unrelease(shiftId);
            } catch (Exception e) {
                ShiftDetailUiState current = current();
                state.postValue(new ShiftDetailUiState(current.getShift(),
                        current.getSwapRequests(), false, ErrorUtils.userMessage(e)));
            }
        });
    }

    private ShiftDetailUiState current() {
        ShiftDetailUiState current = state.getValue();
        return current != null ? current : new ShiftDetailUiState();
    }

    private void load() {
        executor.execute(() -> {
            try {
                Shift shift = shiftRepository.shift(shiftId);
                List<SwapRequest> requests = Collections.emptyList();
                if (shift.isReleased()) {
                    List<SwapRequest> allRequests = shiftRepository.incomingSwaps();
                    requests = new ArrayList<>();
                    for (SwapRequest request : allRequests) {
                        if (shiftId.equals(request.getShift().getId())) requests.add(request);
                    }
                }
                state.postValue(new ShiftDetailUiState(shift, requests, false, null));
            } catch (Exception e) {
                state.postValue(new ShiftDetailUiState(null, Collections.emptyList(),
                        false, ErrorUtils.userMessage(e)));
            }
        });
    }

    @Override protected void onCleared() {
        super.onCleared();
        shiftRepository.getChanges().removeObserver(changesObserver);
        executor.shutdownNow();
    }
}
