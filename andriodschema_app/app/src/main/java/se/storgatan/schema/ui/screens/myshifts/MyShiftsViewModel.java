package se.storgatan.schema.ui.screens.myshifts;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import se.storgatan.schema.domain.AuthRepository;
import se.storgatan.schema.domain.ErrorUtils;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftRepository;

@HiltViewModel
public class MyShiftsViewModel extends ViewModel {

    private final ShiftRepository shiftRepository;
    private final AuthRepository authRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<MyShiftsUiState> _state = new MutableLiveData<>(new MyShiftsUiState());

    public LiveData<MyShiftsUiState> getState() { return _state; }

    @Inject
    public MyShiftsViewModel(ShiftRepository shiftRepository, AuthRepository authRepository) {
        this.shiftRepository = shiftRepository;
        this.authRepository = authRepository;
        load();
    }

    private void load() {
        executor.execute(() -> {
            try {
                List<Shift> shifts = shiftRepository.myShifts();
                MyShiftsUiState s = _state.getValue();
                _state.postValue(s != null ? s.withLoaded(shifts) : new MyShiftsUiState().withLoaded(shifts));
            } catch (Exception e) {
                MyShiftsUiState s = _state.getValue();
                _state.postValue(s != null ? s.withError(ErrorUtils.userMessage(e)) : new MyShiftsUiState().withError(ErrorUtils.userMessage(e)));
            }
        });
    }

    public void refresh() {
        MyShiftsUiState current = _state.getValue();
        if (current != null) _state.setValue(current.withRefreshing());
        load();
    }

    public void logout() {
        authRepository.logout();
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        executor.shutdownNow();
    }
}
