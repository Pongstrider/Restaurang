package se.storgatan.schema.ui.screens.release;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import se.storgatan.schema.domain.Employee;
import se.storgatan.schema.domain.ErrorUtils;
import se.storgatan.schema.domain.ReleaseTarget;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftRepository;

@HiltViewModel
public class ReleaseShiftViewModel extends ViewModel {

    private final ShiftRepository shiftRepository;
    private final String shiftId;
    private final boolean initialTargetAll;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<ReleaseUiState> _state = new MutableLiveData<>(new ReleaseUiState());

    public LiveData<ReleaseUiState> getState() { return _state; }

    @Inject
    public ReleaseShiftViewModel(SavedStateHandle savedStateHandle, ShiftRepository shiftRepository) {
        this.shiftRepository = shiftRepository;
        this.shiftId = savedStateHandle.get("shiftId");
        Boolean targetAll = savedStateHandle.get("targetAll");
        this.initialTargetAll = targetAll == null || targetAll;
        load();
    }

    private void load() {
        executor.execute(() -> {
            try {
                Shift shift = shiftRepository.shift(shiftId);
                List<Employee> colleagues = shiftRepository.colleagues();
                _state.postValue(new ReleaseUiState(shift, colleagues, "", initialTargetAll, null, false, false, null, true));
            } catch (Exception e) {
                _state.postValue(new ReleaseUiState(null, java.util.Collections.emptyList(), "", true, null, false, false, ErrorUtils.userMessage(e), true));
            }
        });
    }

    public void onReasonChange(String value) {
        ReleaseUiState current = _state.getValue();
        if (current != null) _state.setValue(current.withReason(value));
    }

    public void selectAll() {
        ReleaseUiState current = _state.getValue();
        if (current != null) _state.setValue(current.withTargetAll());
    }

    public void selectColleague(Employee c) {
        ReleaseUiState current = _state.getValue();
        if (current != null) _state.setValue(current.withSelectedColleague(c));
    }

    public boolean consumeSuccess() {
        ReleaseUiState current = _state.getValue();
        if (current == null || !current.isSuccess()) return false;
        _state.setValue(current.withSuccessConsumed());
        return true;
    }

    public void release() {
        ReleaseUiState current = _state.getValue();
        if (current == null || !current.isLoaded() || current.isSubmitting() || current.isSuccess()) return;
        ReleaseTarget target;
        if (current.isTargetAll()) {
            target = ReleaseTarget.All.INSTANCE;
        } else {
            Employee c = current.getSelectedColleague();
            if (c == null) return;
            target = new ReleaseTarget.Colleague(c.getId());
        }
        _state.setValue(current.withSubmitting());
        String reason = current.getReason();
        String reasonOrNull = reason != null && !reason.isBlank() ? reason : null;
        executor.execute(() -> {
            try {
                shiftRepository.release(shiftId, reasonOrNull, target);
                ReleaseUiState s = _state.getValue();
                _state.postValue(s != null ? s.withSuccess() : new ReleaseUiState().withSuccess());
            } catch (Exception e) {
                ReleaseUiState s = _state.getValue();
                _state.postValue(s != null ? s.withSubmitError(ErrorUtils.userMessage(e)) : new ReleaseUiState().withSubmitError(ErrorUtils.userMessage(e)));
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        executor.shutdownNow();
    }
}
