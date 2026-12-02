package se.storgatan.schema.dto;

import se.storgatan.schema.entity.SwapRequest;
import java.util.List;

public class SwapRequestDto {

    public String id;
    public ShiftDto shift;
    public EmployeeDto from;
    public String createdAt;

    public SwapRequestDto() {}

    public static SwapRequestDto from(SwapRequest sr, List<EmployeeDto> shiftCoworkers) {
        SwapRequestDto dto = new SwapRequestDto();
        dto.id = sr.getId().toString();
        dto.shift = ShiftDto.from(sr.getShift(), shiftCoworkers);
        dto.from = EmployeeDto.from(sr.getFromEmployee());
        dto.createdAt = sr.getCreatedAt().toString();
        return dto;
    }
}
