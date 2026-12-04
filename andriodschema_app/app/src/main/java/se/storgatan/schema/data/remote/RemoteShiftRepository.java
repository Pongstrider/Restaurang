package se.storgatan.schema.data.remote;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

import retrofit2.Response;
import se.storgatan.schema.data.session.SessionStore;
import se.storgatan.schema.domain.AppException;
import se.storgatan.schema.domain.Employee;
import se.storgatan.schema.domain.NetworkException;
import se.storgatan.schema.domain.Notification;
import se.storgatan.schema.domain.ReleaseTarget;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftRepository;
import se.storgatan.schema.domain.SwapRequest;

public class RemoteShiftRepository implements ShiftRepository {
    private final SchemaApi api;
    private final MutableLiveData<Integer> _changes = new MutableLiveData<>(0);
    private final MutableLiveData<Integer> _unreadCount = new MutableLiveData<>(0);

    public RemoteShiftRepository(SchemaApi api, SessionStore session) {
        this.api = api;
    }

    @Override public LiveData<Integer> getChanges() { return _changes; }
    @Override public LiveData<Integer> getUnreadCount() { return _unreadCount; }

    @Override
    public List<Shift> myShifts() throws AppException {
        return execute(api.myShifts()).stream().map(ShiftDto::toDomain).collect(Collectors.toList());
    }

    @Override
    public Shift shift(String id) throws AppException {
        return execute(api.shift(id)).toDomain();
    }

    @Override
    public List<Employee> colleagues() throws AppException {
        return execute(api.colleagues()).stream().map(EmployeeDto::toDomain).collect(Collectors.toList());
    }

    @Override
    public Shift release(String shiftId, String reason, ReleaseTarget target) throws AppException {
        ReleaseRequest body;
        if (target instanceof ReleaseTarget.Colleague) {
            body = new ReleaseRequest(reason, "COLLEAGUE", ((ReleaseTarget.Colleague) target).getEmployeeId());
        } else {
            body = new ReleaseRequest(reason, "ALL", null);
        }
        Shift result = execute(api.release(shiftId, body)).toDomain();
        bumpChanges();
        return result;
    }

    @Override
    public Shift unrelease(String shiftId) throws AppException {
        Shift result = execute(api.unrelease(shiftId)).toDomain();
        bumpChanges();
        return result;
    }

    @Override
    public List<Shift> releasedShifts() throws AppException {
        return execute(api.releasedShifts()).stream().map(ShiftDto::toDomain).collect(Collectors.toList());
    }

    @Override
    public Shift claim(String shiftId) throws AppException {
        Shift result = execute(api.claim(shiftId)).toDomain();
        bumpChanges();
        return result;
    }

    @Override
    public List<SwapRequest> incomingSwaps() throws AppException {
        return execute(api.incomingSwaps()).stream().map(SwapRequestDto::toDomain).collect(Collectors.toList());
    }

    @Override
    public Shift acceptSwap(String swapId) throws AppException {
        Shift result = execute(api.acceptSwap(swapId)).toDomain();
        bumpChanges();
        return result;
    }

    @Override
    public void declineSwap(String swapId) throws AppException {
        execute(api.declineSwap(swapId));
        bumpChanges();
    }

    @Override
    public List<Notification> notifications() throws AppException {
        List<Notification> list = execute(api.notifications()).stream().map(NotificationDto::toDomain).collect(Collectors.toList());
        int unread = 0;
        for (Notification n : list) if (!n.isRead()) unread++;
        _unreadCount.postValue(unread);
        return list;
    }

    @Override
    public void markNotificationsRead(List<String> ids) throws AppException {
        execute(api.markNotificationsRead(new MarkReadRequest(ids)));
        Integer current = _unreadCount.getValue();
        _unreadCount.postValue(Math.max((current != null ? current : 0) - ids.size(), 0));
    }

    @Override
    public void refreshUnreadCount() throws AppException {
        notifications();
    }

    @Override
    public void registerDeviceToken(String fcmToken) throws AppException {
        execute(api.registerDeviceToken(new DeviceTokenRequest(fcmToken)));
    }

    private <T> T execute(retrofit2.Call<T> call) throws AppException {
        try {
            Response<T> response = call.execute();
            if (!response.isSuccessful()) throw ApiCallHelper.mapError(response.code());
            return response.body();
        } catch (AppException e) {
            throw e;
        } catch (IOException e) {
            throw new NetworkException();
        }
    }

    private void bumpChanges() {
        Integer current = _changes.getValue();
        _changes.postValue(current != null ? current + 1 : 1);
    }
}
