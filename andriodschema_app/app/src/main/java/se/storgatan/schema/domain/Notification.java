package se.storgatan.schema.domain;

import java.time.Instant;
import java.util.Objects;

public final class Notification {
    private final String id;
    private final NotificationType type;
    private final String title;
    private final String body;
    private final Instant createdAt;
    private final boolean read;
    private final String swapId;

    public Notification(String id, NotificationType type, String title, String body,
                        Instant createdAt, boolean read, String swapId) {
        this.id = id;
        this.type = type;
        this.title = title;
        this.body = body;
        this.createdAt = createdAt;
        this.read = read;
        this.swapId = swapId;
    }

    public Notification(String id, NotificationType type, String title, String body,
                        Instant createdAt, boolean read) {
        this(id, type, title, body, createdAt, read, null);
    }

    public String getId() { return id; }
    public NotificationType getType() { return type; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isRead() { return read; }
    public String getSwapId() { return swapId; }

    public Notification withRead(boolean read) {
        return new Notification(id, type, title, body, createdAt, read, swapId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Notification)) return false;
        return Objects.equals(id, ((Notification) o).id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }
}
