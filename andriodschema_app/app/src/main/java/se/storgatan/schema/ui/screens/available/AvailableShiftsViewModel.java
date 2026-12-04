package se.storgatan.schema.ui.screens.available;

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
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftConflicts;
import se.storgatan.schema.domain.ShiftRepository;

@HiltViewModel
public class AvailableShiftsViewModel extends ViewModel {

    private final ShiftRepository shiftRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<AvailableUiState> _state = new MutableLiveData<>(new AvailableUiState());
    private final Observer<Integer> changesObserver = val -> load(true);

    public LiveData<AvailableUiState> getState() { return _state; }

    @Inject
    public AvailableShiftsViewModel(ShiftRepository shiftRepository) {
        this.shiftRepository = shiftRepository;
        load(false);
        shiftRepository.getChanges().observeForever(changesObserver);
    }

    public void refresh() {
        AvailableUiState current = _state.getValue();
        if (current != null) {
            _state.postValue(new AvailableUiState(current.getItems(), false, true, null, null, null));
        }
        load(true);
    }

    public void claim(String shiftId) {
        AvailableUiState current = _state.getValue();
        if (current == null) return;
        _state.postValue(new AvailableUiState(current.getItems(), false, false, shiftId, null, null));
        executor.execute(() -> {
            try {
                shiftRepository.claim(shiftId);
                AvailableUiState s = _state.getValue();
                List<AvailableShiftItem> items = s != null ? s.getItems() : Collections.emptyList();
                _state.postValue(new AvailableUiState(items, false, false, null, null, shiftId));
            } catch (Exception e) {
                AvailableUiState s = _state.getValue();
                List<AvailableShiftItem> items = s != null ? s.getItems() : Collections.emptyList();
                _state.postValue(new AvailableUiState(items, false, false, null, ErrorUtils.userMessage(e), null));
            }
        });
    }

    public void clearClaimed() {
        AvailableUiState current = _state.getValue();
        if (current != null) {
            _state.postValue(new AvailableUiState(current.getItems(), false, false, null, null, null));
        }
    }

    private void load(boolean silent) {
        if (!silent) _state.postValue(new AvailableUiState());
        executor.execute(() -> {
            try {
                List<Shift> released = shiftRepository.releasedShifts();
                List<Shift> myShifts = shiftRepository.myShifts();
                List<AvailableShiftItem> items = new ArrayList<>();
                for (Shift shift : released) {
                    Shift conflict = ShiftConflicts.findConflict(shift, myShifts);
                    items.add(new AvailableShiftItem(shift, conflict != null, conflict));
                }
                _state.postValue(new AvailableUiState(items, false, false, null, null, null));
            } catch (Exception e) {
                _state.postValue(new AvailableUiState(Collections.emptyList(), false, false, null, ErrorUtils.userMessage(e), null));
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
