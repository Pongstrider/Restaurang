package se.storgatan.schema.dto;

import se.storgatan.schema.entity.Notification;

public class NotificationDto {

    public String id;
    public String type;
    public String title;
    public String body;
    public String createdAt;
    public boolean read;
    public String swapId;

    public NotificationDto() {}

    public static NotificationDto from(Notification n) {
        NotificationDto dto = new NotificationDto();
        dto.id = n.getId().toString();
        dto.type = n.getType().name();
        dto.title = n.getTitle();
        dto.body = n.getBody();
        dto.createdAt = n.getCreatedAt().toString();
        dto.read = n.isRead();
        dto.swapId = n.getSwap() != null ? n.getSwap().getId().toString() : null;
        return dto;
    }
}
