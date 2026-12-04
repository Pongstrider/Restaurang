package se.storgatan.schema.ui.screens.calendar;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import se.storgatan.schema.domain.ErrorUtils;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftRepository;

@HiltViewModel
public class CalendarViewModel extends ViewModel {

    private final ShiftRepository shiftRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<CalendarUiState> _state = new MutableLiveData<>(new CalendarUiState());

    public LiveData<CalendarUiState> getState() { return _state; }

    @Inject
    public CalendarViewModel(ShiftRepository shiftRepository) {
        this.shiftRepository = shiftRepository;
        load();
    }

    private void load() {
        executor.execute(() -> {
            try {
                List<Shift> shifts = shiftRepository.myShifts();
                CalendarUiState s = _state.getValue();
                _state.postValue(s != null ? s.withLoaded(shifts) : new CalendarUiState().withLoaded(shifts));
            } catch (Exception e) {
                CalendarUiState s = _state.getValue();
                _state.postValue(s != null ? s.withError(ErrorUtils.userMessage(e)) : new CalendarUiState().withError(ErrorUtils.userMessage(e)));
            }
        });
    }

    public void refresh() {
        CalendarUiState current = _state.getValue();
        if (current != null) _state.setValue(current.withRefreshing());
        load();
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        executor.shutdownNow();
    }
}
