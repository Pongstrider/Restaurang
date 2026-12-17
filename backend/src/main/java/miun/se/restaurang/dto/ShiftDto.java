package miun.se.restaurang.dto;

import java.util.List;

public class ShiftDto {
    private String id;
    private String date;
    private String type;
    private String start;
    private String end;
    private String employeeId;
    private String status;
    private String releaseReason;
    private EmployeeDto releasedBy;
    private String releasedAt;
    private String releasedTo;
    private String releasedToEmployeeId;
    private List<EmployeeDto> coworkers;
    private String employeeName;

    public ShiftDto() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getStart() { return start; }
    public void setStart(String start) { this.start = start; }

    public String getEnd() { return end; }
    public void setEnd(String end) { this.end = end; }

    public String getEmployeeId() { return employeeId; }
    public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getReleaseReason() { return releaseReason; }
    public void setReleaseReason(String releaseReason) { this.releaseReason = releaseReason; }

    public EmployeeDto getReleasedBy() { return releasedBy; }
    public void setReleasedBy(EmployeeDto releasedBy) { this.releasedBy = releasedBy; }

    public String getReleasedAt() { return releasedAt; }
    public void setReleasedAt(String releasedAt) { this.releasedAt = releasedAt; }

    public String getReleasedTo() { return releasedTo; }
    public void setReleasedTo(String releasedTo) { this.releasedTo = releasedTo; }

    public String getReleasedToEmployeeId() { return releasedToEmployeeId; }
    public void setReleasedToEmployeeId(String releasedToEmployeeId) { this.releasedToEmployeeId = releasedToEmployeeId; }

    public List<EmployeeDto> getCoworkers() { return coworkers; }
    public void setCoworkers(List<EmployeeDto> coworkers) { this.coworkers = coworkers; }

    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
}
