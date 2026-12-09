package miun.se.restaurang.dto;

public class DeviceTokenRequest {
    private String fcmToken;

    public DeviceTokenRequest() {}

    public String getFcmToken() { return fcmToken; }
    public void setFcmToken(String fcmToken) { this.fcmToken = fcmToken; }
}
