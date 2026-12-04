package se.storgatan.schema.domain;

import androidx.lifecycle.LiveData;

import java.util.List;

public interface ShiftRepository {
    LiveData<Integer> getChanges();
    LiveData<Integer> getUnreadCount();
    List<Shift> myShifts() throws AppException;
    Shift shift(String id) throws AppException;
    List<Employee> colleagues() throws AppException;
    Shift release(String shiftId, String reason, ReleaseTarget target) throws AppException;
    Shift unrelease(String shiftId) throws AppException;
    List<Shift> releasedShifts() throws AppException;
    Shift claim(String shiftId) throws AppException;
    List<SwapRequest> incomingSwaps() throws AppException;
    Shift acceptSwap(String swapId) throws AppException;
    void declineSwap(String swapId) throws AppException;
    List<Notification> notifications() throws AppException;
    void markNotificationsRead(List<String> ids) throws AppException;
    void refreshUnreadCount() throws AppException;
    void registerDeviceToken(String fcmToken) throws AppException;
}
