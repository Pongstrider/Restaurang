package miun.se.restaurang.dto;

public class ReleaseRequest {
    private String reason;
    private String visibleTo;
    private String employeeId;

    public ReleaseRequest() {}

    public String getReason() { return reason; }
    public String getVisibleTo() { return visibleTo; }
    public String getEmployeeId() { return employeeId; }
}
