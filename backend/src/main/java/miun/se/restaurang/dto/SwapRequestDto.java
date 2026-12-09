package miun.se.restaurang.dto;

public class SwapRequestDto {
    private String id;
    private ShiftDto shift;
    private EmployeeDto from;
    private String createdAt;

    public SwapRequestDto() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public ShiftDto getShift() { return shift; }
    public void setShift(ShiftDto shift) { this.shift = shift; }

    public EmployeeDto getFrom() { return from; }
    public void setFrom(EmployeeDto from) { this.from = from; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
