package se.storgatan.schema.data.remote;

public class ReleaseRequest {
    private final String reason;
    private final String visibleTo;
    private final String employeeId;

    public ReleaseRequest(String reason, String visibleTo, String employeeId) {
        this.reason = reason;
        this.visibleTo = visibleTo;
        this.employeeId = employeeId;
    }

    public String getReason() { return reason; }
    public String getVisibleTo() { return visibleTo; }
    public String getEmployeeId() { return employeeId; }
}
