package se.storgatan.schema.ui.screens.confirmation;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftRepository;

@HiltViewModel
public class ConfirmationViewModel extends ViewModel {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<Shift> _shift = new MutableLiveData<>(null);

    public LiveData<Shift> getShift() { return _shift; }

    @Inject
    public ConfirmationViewModel(SavedStateHandle savedStateHandle, ShiftRepository shiftRepository) {
        String shiftId = savedStateHandle.get("shiftId");
        executor.execute(() -> {
            try {
                _shift.postValue(shiftRepository.shift(shiftId));
            } catch (Exception ignored) {}
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        executor.shutdownNow();
    }
}
