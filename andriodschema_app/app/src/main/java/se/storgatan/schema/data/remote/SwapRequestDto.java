package se.storgatan.schema.data.remote;

import java.time.Instant;

import se.storgatan.schema.domain.SwapRequest;

public class SwapRequestDto {
    private String id;
    private ShiftDto shift;
    private EmployeeDto from;
    private String createdAt;

    public SwapRequest toDomain() {
        return new SwapRequest(id, shift.toDomain(), from.toDomain(), Instant.parse(createdAt));
    }
}
