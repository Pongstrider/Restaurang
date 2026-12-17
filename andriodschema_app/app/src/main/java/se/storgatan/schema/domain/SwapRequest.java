package se.storgatan.schema.domain;

import java.time.Instant;
import java.util.Objects;

public final class SwapRequest {
    private final String id;
    private final Shift shift;
    private final Employee from;
    private final Instant createdAt;

    public SwapRequest(String id, Shift shift, Employee from, Instant createdAt) {
        this.id = id;
        this.shift = shift;
        this.from = from;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public Shift getShift() { return shift; }
    public Employee getFrom() { return from; }
    public Instant getCreatedAt() { return createdAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SwapRequest)) return false;
        return Objects.equals(id, ((SwapRequest) o).id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }
}
