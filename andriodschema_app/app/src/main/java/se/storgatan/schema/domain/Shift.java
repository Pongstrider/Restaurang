package se.storgatan.schema.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class Shift {
    private final String id;
    private final LocalDate date;
    private final ShiftType type;
    private final LocalTime start;
    private final LocalTime end;
    private final String employeeId;
    private final ShiftStatus status;
    private final String releaseReason;
    private final Employee releasedBy;
    private final Instant releasedAt;
    private final ReleaseTarget releasedTo;
    private final List<Employee> coworkers;

    public Shift(String id, LocalDate date, ShiftType type, LocalTime start, LocalTime end,
                 String employeeId, ShiftStatus status, String releaseReason,
                 Employee releasedBy, Instant releasedAt, ReleaseTarget releasedTo,
                 List<Employee> coworkers) {
        this.id = id;
        this.date = date;
        this.type = type;
        this.start = start;
        this.end = end;
        this.employeeId = employeeId;
        this.status = status;
        this.releaseReason = releaseReason;
        this.releasedBy = releasedBy;
        this.releasedAt = releasedAt;
        this.releasedTo = releasedTo;
        this.coworkers = coworkers != null ? coworkers : Collections.emptyList();
    }

    public Shift(String id, LocalDate date, ShiftType type, LocalTime start, LocalTime end,
                 String employeeId, ShiftStatus status) {
        this(id, date, type, start, end, employeeId, status, null, null, null, null, Collections.emptyList());
    }

    public String getId() { return id; }
    public LocalDate getDate() { return date; }
    public ShiftType getType() { return type; }
    public LocalTime getStart() { return start; }
    public LocalTime getEnd() { return end; }
    public String getEmployeeId() { return employeeId; }
    public ShiftStatus getStatus() { return status; }
    public String getReleaseReason() { return releaseReason; }
    public Employee getReleasedBy() { return releasedBy; }
    public Instant getReleasedAt() { return releasedAt; }
    public ReleaseTarget getReleasedTo() { return releasedTo; }
    public List<Employee> getCoworkers() { return coworkers; }

    public boolean isReleased() { return status == ShiftStatus.RELEASED; }

    public Builder toBuilder() { return new Builder(this); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Shift)) return false;
        Shift s = (Shift) o;
        return Objects.equals(id, s.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    public static final class Builder {
        private String id;
        private LocalDate date;
        private ShiftType type;
        private LocalTime start;
        private LocalTime end;
        private String employeeId;
        private ShiftStatus status;
        private String releaseReason;
        private Employee releasedBy;
        private Instant releasedAt;
        private ReleaseTarget releasedTo;
        private List<Employee> coworkers;

        Builder(Shift s) {
            id = s.id; date = s.date; type = s.type; start = s.start; end = s.end;
            employeeId = s.employeeId; status = s.status; releaseReason = s.releaseReason;
            releasedBy = s.releasedBy; releasedAt = s.releasedAt; releasedTo = s.releasedTo;
            coworkers = s.coworkers;
        }

        public Builder id(String v) { id = v; return this; }
        public Builder date(LocalDate v) { date = v; return this; }
        public Builder type(ShiftType v) { type = v; return this; }
        public Builder start(LocalTime v) { start = v; return this; }
        public Builder end(LocalTime v) { end = v; return this; }
        public Builder employeeId(String v) { employeeId = v; return this; }
        public Builder status(ShiftStatus v) { status = v; return this; }
        public Builder releaseReason(String v) { releaseReason = v; return this; }
        public Builder releasedBy(Employee v) { releasedBy = v; return this; }
        public Builder releasedAt(Instant v) { releasedAt = v; return this; }
        public Builder releasedTo(ReleaseTarget v) { releasedTo = v; return this; }
        public Builder coworkers(List<Employee> v) { coworkers = v; return this; }

        public Shift build() {
            return new Shift(id, date, type, start, end, employeeId, status,
                    releaseReason, releasedBy, releasedAt, releasedTo, coworkers);
        }
    }
}
