package miun.se.restaurang.dto;

public class ReleaseRequest {
    private String reason;
    private String visibleTo;
    private String employeeId;

    public ReleaseRequest() {}

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getVisibleTo() { return visibleTo; }
    public void setVisibleTo(String visibleTo) { this.visibleTo = visibleTo; }
    public String getEmployeeId() { return employeeId; }
    public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
}
