package se.storgatan.schema.data.remote;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import se.storgatan.schema.domain.ReleaseTarget;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftStatus;
import se.storgatan.schema.domain.ShiftType;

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

    private ShiftType toShiftType(String value) {
        if ("LUNCH".equals(value)) return ShiftType.DAY;
        if ("MIDDAG".equals(value)) return ShiftType.EVENING;
        return ShiftType.valueOf(value);
    }

    public Shift toDomain() {
        ReleaseTarget target = null;
        if ("ALL".equals(releasedTo) || "ALL_SAME_ROLE".equals(releasedTo)) {
            target = ReleaseTarget.All.INSTANCE;
        } else if ("COLLEAGUE".equals(releasedTo) && releasedToEmployeeId != null) {
            target = new ReleaseTarget.Colleague(releasedToEmployeeId);
        }

        return new Shift(
                id,
                LocalDate.parse(date),
                toShiftType(type),
                LocalTime.parse(start),
                LocalTime.parse(end),
                employeeId,
                ShiftStatus.valueOf(status),
                releaseReason,
                releasedBy != null ? releasedBy.toDomain() : null,
                releasedAt != null ? Instant.parse(releasedAt) : null,
                target,
                coworkers != null ? coworkers.stream().map(EmployeeDto::toDomain).collect(Collectors.toList()) : Collections.emptyList()
        );
    }
}
