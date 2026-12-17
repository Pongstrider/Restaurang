package se.storgatan.schema.data.session;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import se.storgatan.schema.domain.Employee;

public class InMemorySessionStore implements SessionStore {
    private final MutableLiveData<SessionState> state;

    public InMemorySessionStore() {
        state = new MutableLiveData<>(SessionState.LoggedOut.INSTANCE);
    }

    public InMemorySessionStore(SessionState initial) {
        state = new MutableLiveData<>(initial);
    }

    @Override
    public LiveData<SessionState> getState() { return state; }

    @Override
    public void save(String token, Employee employee) {
        state.postValue(new SessionState.LoggedIn(token, employee));
    }

    @Override
    public void clear() {
        state.postValue(SessionState.LoggedOut.INSTANCE);
    }
}
