package se.storgatan.schema.ui.screens.login;

public class LoginUiState {
    private final String email;
    private final String password;
    private final boolean loading;
    private final String error;
    private final boolean loginSuccess;

    public LoginUiState() {
        this("", "", false, null, false);
    }

    public LoginUiState(String email, String password, boolean loading, String error, boolean loginSuccess) {
        this.email = email;
        this.password = password;
        this.loading = loading;
        this.error = error;
        this.loginSuccess = loginSuccess;
    }

    public String getEmail() { return email; }
    public String getPassword() { return password; }
    public boolean isLoading() { return loading; }
    public String getError() { return error; }
    public boolean isLoginSuccess() { return loginSuccess; }

    public LoginUiState withEmail(String email) {
        return new LoginUiState(email, password, false, null, loginSuccess);
    }

    public LoginUiState withPassword(String password) {
        return new LoginUiState(email, password, false, null, loginSuccess);
    }

    public LoginUiState withLoading() {
        return new LoginUiState(email, password, true, null, loginSuccess);
    }

    public LoginUiState withError(String error) {
        return new LoginUiState(email, password, false, error, loginSuccess);
    }

    public LoginUiState withLoginSuccess() {
        return new LoginUiState(email, password, false, null, true);
    }
}
