package se.storgatan.schema.data.remote;

public class LoginResponse {
    private String token;
    private EmployeeDto employee;

    public String getToken() { return token; }
    public EmployeeDto getEmployee() { return employee; }
}
