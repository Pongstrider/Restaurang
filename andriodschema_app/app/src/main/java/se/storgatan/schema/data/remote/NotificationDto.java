package se.storgatan.schema.data.remote;

import java.time.Instant;

import se.storgatan.schema.domain.Notification;
import se.storgatan.schema.domain.NotificationType;

public class NotificationDto {
    private String id;
    private String type;
    private String title;
    private String body;
    private String createdAt;
    private boolean read;
    private String swapId;

    public Notification toDomain() {
        return new Notification(id, NotificationType.valueOf(type), title, body,
                Instant.parse(createdAt), read, swapId);
    }
}
