package se.storgatan.schema.data.remote;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

public interface SchemaApi {
    @POST("auth/login")
    Call<LoginResponse> login(@Body LoginRequest body);

    @GET("me/shifts")
    Call<List<ShiftDto>> myShifts();

    @GET("shifts/{id}")
    Call<ShiftDto> shift(@Path("id") String id);

    @GET("colleagues")
    Call<List<EmployeeDto>> colleagues();

    @POST("shifts/{id}/release")
    Call<ShiftDto> release(@Path("id") String id, @Body ReleaseRequest body);

    @POST("shifts/{id}/unrelease")
    Call<ShiftDto> unrelease(@Path("id") String id);

    @GET("shifts/released")
    Call<List<ShiftDto>> releasedShifts();

    @POST("shifts/{id}/claim")
    Call<ShiftDto> claim(@Path("id") String id);

    @GET("swaps/incoming")
    Call<List<SwapRequestDto>> incomingSwaps();

    @POST("swaps/{id}/accept")
    Call<ShiftDto> acceptSwap(@Path("id") String id);

    @POST("swaps/{id}/decline")
    Call<Void> declineSwap(@Path("id") String id);

    @GET("me/notifications")
    Call<List<NotificationDto>> notifications();

    @POST("me/notifications/read")
    Call<Void> markNotificationsRead(@Body MarkReadRequest body);

    @POST("me/device-token")
    Call<Void> registerDeviceToken(@Body DeviceTokenRequest body);
}
