package se.storgatan.schema.data.remote;

public class DeviceTokenRequest {
    private final String fcmToken;

    public DeviceTokenRequest(String fcmToken) { this.fcmToken = fcmToken; }
    public String getFcmToken() { return fcmToken; }
}
