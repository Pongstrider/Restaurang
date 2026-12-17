package se.storgatan.schema.data.session;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import se.storgatan.schema.domain.Employee;

public interface SessionStore {
    LiveData<SessionState> getState();

    @Nullable
    default String getToken() {
        SessionState s = getState().getValue();
        return s instanceof SessionState.LoggedIn ? ((SessionState.LoggedIn) s).getToken() : null;
    }

    @Nullable
    default Employee getCurrentEmployee() {
        SessionState s = getState().getValue();
        return s instanceof SessionState.LoggedIn ? ((SessionState.LoggedIn) s).getEmployee() : null;
    }

    void save(String token, Employee employee);
    void clear();
}
