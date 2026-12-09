package se.storgatan.schema.data.fake;

import se.storgatan.schema.domain.Notification;

public class FakeNotification {
    private final String recipientId;
    private Notification notification;

    public FakeNotification(String recipientId, Notification notification) {
        this.recipientId = recipientId;
        this.notification = notification;
    }

    public String getRecipientId() { return recipientId; }
    public Notification getNotification() { return notification; }
    public void setNotification(Notification notification) { this.notification = notification; }
}
