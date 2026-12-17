package se.storgatan.schema.data.session;

import se.storgatan.schema.domain.Employee;

public abstract class SessionState {
    private SessionState() {}

    public static final class Loading extends SessionState {
        public static final Loading INSTANCE = new Loading();
        private Loading() {}
    }

    public static final class LoggedOut extends SessionState {
        public static final LoggedOut INSTANCE = new LoggedOut();
        private LoggedOut() {}
    }

    public static final class LoggedIn extends SessionState {
        private final String token;
        private final Employee employee;

        public LoggedIn(String token, Employee employee) {
            this.token = token;
            this.employee = employee;
        }

        public String getToken() { return token; }
        public Employee getEmployee() { return employee; }
    }
}
