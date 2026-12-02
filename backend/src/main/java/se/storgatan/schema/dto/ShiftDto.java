package se.storgatan.schema.dto;

import se.storgatan.schema.entity.Shift;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class ShiftDto {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public String id;
    public String date;
    public String type;
    public String start;
    public String end;
    public String employeeId;
    public String status;
    public String releaseReason;
    public EmployeeDto releasedBy;
    public String releasedAt;
    public String releasedTo;
    public String releasedToEmployeeId;
    public List<EmployeeDto> coworkers;

    public ShiftDto() {}

    public static ShiftDto from(Shift s, List<EmployeeDto> coworkers) {
        ShiftDto dto = new ShiftDto();
        dto.id = s.getId().toString();
        dto.date = s.getDate().toString();
        dto.type = s.getType().name();
        dto.start = s.getStartTime().format(TIME_FMT);
        dto.end = s.getEndTime().format(TIME_FMT);
        dto.employeeId = s.getEmployee().getId().toString();
        dto.status = s.getStatus().name();
        dto.releaseReason = s.getReleaseReason();
        dto.releasedBy = EmployeeDto.from(s.getReleasedBy());
        dto.releasedAt = s.getReleasedAt() != null ? s.getReleasedAt().toString() : null;
        dto.releasedTo = s.getReleasedTo() != null ? s.getReleasedTo().name() : null;
        dto.releasedToEmployeeId = s.getReleasedToEmployee() != null
                ? s.getReleasedToEmployee().getId().toString() : null;
        dto.coworkers = coworkers;
        return dto;
    }
}
