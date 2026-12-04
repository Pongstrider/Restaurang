package se.storgatan.schema.data.session;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import se.storgatan.schema.domain.Employee;

public class SharedPrefsSessionStore implements SessionStore {
    private static final String PREFS_NAME = "session";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_EMPLOYEE_ID = "employee_id";
    private static final String KEY_EMPLOYEE_NAME = "employee_name";

    private final SharedPreferences prefs;
    private final MutableLiveData<SessionState> state = new MutableLiveData<>(SessionState.Loading.INSTANCE);

    public SharedPrefsSessionStore(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        restore();
    }

    private void restore() {
        String token = prefs.getString(KEY_TOKEN, null);
        String id = prefs.getString(KEY_EMPLOYEE_ID, null);
        String name = prefs.getString(KEY_EMPLOYEE_NAME, null);
        if (token != null && id != null && name != null) {
            state.postValue(new SessionState.LoggedIn(token, new Employee(id, name)));
        } else {
            state.postValue(SessionState.LoggedOut.INSTANCE);
        }
    }

    @Override
    public LiveData<SessionState> getState() { return state; }

    @Override
    public void save(String token, Employee employee) {
        prefs.edit()
                .putString(KEY_TOKEN, token)
                .putString(KEY_EMPLOYEE_ID, employee.getId())
                .putString(KEY_EMPLOYEE_NAME, employee.getName())
                .apply();
        state.postValue(new SessionState.LoggedIn(token, employee));
    }

    @Override
    public void clear() {
        prefs.edit().clear().apply();
        state.postValue(SessionState.LoggedOut.INSTANCE);
    }
}
