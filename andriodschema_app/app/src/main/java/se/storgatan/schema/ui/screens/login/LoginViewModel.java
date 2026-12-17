package se.storgatan.schema.ui.screens.login;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import se.storgatan.schema.domain.AuthRepository;
import se.storgatan.schema.domain.ErrorUtils;

@HiltViewModel
public class LoginViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<LoginUiState> _state = new MutableLiveData<>(new LoginUiState());

    public LiveData<LoginUiState> getState() { return _state; }

    @Inject
    public LoginViewModel(AuthRepository authRepository) {
        this.authRepository = authRepository;
    }

    public void onEmailChange(String value) {
        LoginUiState current = _state.getValue();
        if (current != null) _state.setValue(current.withEmail(value));
    }

    public void onPasswordChange(String value) {
        LoginUiState current = _state.getValue();
        if (current != null) _state.setValue(current.withPassword(value));
    }

    public void login() {
        LoginUiState current = _state.getValue();
        if (current == null) return;
        if (current.getEmail().isBlank() || current.getPassword().isBlank()) {
            _state.setValue(current.withError("Fyll i både e-post och lösenord."));
            return;
        }
        _state.setValue(current.withLoading());
        String email = current.getEmail();
        String password = current.getPassword();
        executor.execute(() -> {
            try {
                authRepository.login(email, password);
                LoginUiState s = _state.getValue();
                _state.postValue(s != null ? s.withLoginSuccess() : new LoginUiState().withLoginSuccess());
            } catch (Exception e) {
                LoginUiState s = _state.getValue();
                _state.postValue(s != null ? s.withError(ErrorUtils.userMessage(e)) : new LoginUiState().withError(ErrorUtils.userMessage(e)));
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        executor.shutdownNow();
    }
}
