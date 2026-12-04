package se.storgatan.schema.data.fake;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import se.storgatan.schema.data.session.SessionStore;
import se.storgatan.schema.domain.AppException;
import se.storgatan.schema.domain.AuthRepository;
import se.storgatan.schema.domain.Employee;
import se.storgatan.schema.domain.InvalidCredentialsException;
import se.storgatan.schema.domain.NotFoundException;
import se.storgatan.schema.domain.Notification;
import se.storgatan.schema.domain.NotificationType;
import se.storgatan.schema.domain.ReleaseTarget;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftConflictException;
import se.storgatan.schema.domain.ShiftConflicts;
import se.storgatan.schema.domain.ShiftFormat;
import se.storgatan.schema.domain.ShiftRepository;
import se.storgatan.schema.domain.ShiftStatus;
import se.storgatan.schema.domain.SwapRequest;
import se.storgatan.schema.domain.UnauthorizedException;

public class FakeRepository implements AuthRepository, ShiftRepository {

    private static final Comparator<Shift> SHIFT_ORDER =
            Comparator.<Shift, java.time.LocalDate>comparing(Shift::getDate).thenComparing(Shift::getStart);

    private final SessionStore session;
    private final Clock clock;
    private final long latencyMs;

    private final Map<String, Employee> employees = new LinkedHashMap<>();
    private final List<Shift> shifts;
    private final List<FakeNotification> notifications;
    private int nextId = 1000;

    private final MutableLiveData<Integer> _changes = new MutableLiveData<>(0);
    private final MutableLiveData<Integer> _unreadCount = new MutableLiveData<>(0);

    public FakeRepository(SessionStore session) {
        this(session, Clock.system(FakeData.ZONE), 600);
    }

    public FakeRepository(SessionStore session, Clock clock) {
        this(session, clock, 600);
    }

    public FakeRepository(SessionStore session, long latencyMs) {
        this(session, Clock.system(FakeData.ZONE), latencyMs);
    }

    public FakeRepository(SessionStore session, Clock clock, long latencyMs) {
        this.session = session;
        this.clock = clock;
        this.latencyMs = latencyMs;
        for (Employee e : FakeData.EMPLOYEES) employees.put(e.getId(), e);
        shifts = new ArrayList<>(FakeData.shifts());
        notifications = new ArrayList<>(FakeData.notifications());
    }

    @Override public LiveData<Integer> getChanges() { return _changes; }
    @Override public LiveData<Integer> getUnreadCount() { return _unreadCount; }

    // ---- Auth ----

    @Override
    public Employee login(String email, String password) throws AppException {
        sleep();
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        Employee employee = null;
        for (Employee e : FakeData.EMPLOYEES) {
            if (FakeData.emailFor(e).equals(normalized)) { employee = e; break; }
        }
        if (employee == null || !FakeData.PASSWORD.equals(password)) throw new InvalidCredentialsException();
        session.save("fake-token-" + employee.getId(), employee);
        synchronized (this) { updateUnread(employee.getId()); }
        return employee;
    }

    @Override
    public void logout() {
        session.clear();
        _unreadCount.postValue(0);
    }

    // ---- Pass ----

    @Override
    public synchronized List<Shift> myShifts() throws AppException {
        sleep();
        Employee me = currentUser();
        return shifts.stream()
                .filter(s -> s.getEmployeeId().equals(me.getId()))
                .sorted(SHIFT_ORDER)
                .map(this::withCoworkers)
                .collect(Collectors.toList());
    }

    @Override
    public synchronized Shift shift(String id) throws AppException {
        sleep();
        currentUser();
        return withCoworkers(findShift(id));
    }

    @Override
    public synchronized List<Employee> colleagues() throws AppException {
        sleep();
        Employee me = currentUser();
        return FakeData.EMPLOYEES.stream().filter(e -> !e.getId().equals(me.getId())).collect(Collectors.toList());
    }

    @Override
    public Shift release(String shiftId, String reason, ReleaseTarget target) throws AppException {
        sleep();
        Shift updated;
        synchronized (this) {
            Employee me = currentUser();
            Shift shift = findShift(shiftId);
            if (!shift.getEmployeeId().equals(me.getId())) throw new ShiftConflictException("Det här passet är inte ditt.");
            if (shift.isReleased()) throw new ShiftConflictException("Passet är redan utlagt.");
            if (target instanceof ReleaseTarget.Colleague) {
                String cid = ((ReleaseTarget.Colleague) target).getEmployeeId();
                if (cid.equals(me.getId()) || !employees.containsKey(cid)) throw new NotFoundException("Hittade inte kollegan.");
            }
            String trimmedReason = reason != null && !reason.trim().isEmpty() ? reason.trim() : null;
            updated = shift.toBuilder()
                    .status(ShiftStatus.RELEASED)
                    .releaseReason(trimmedReason)
                    .releasedBy(me)
                    .releasedAt(clock.instant())
                    .releasedTo(target)
                    .build();
            replace(updated);
            if (target instanceof ReleaseTarget.Colleague) {
                String cid = ((ReleaseTarget.Colleague) target).getEmployeeId();
                notify(cid, NotificationType.SWAP_REQUEST,
                        me.getName() + " vill ge dig ett pass",
                        describe(updated) + (updated.getReleaseReason() != null ? " \"" + updated.getReleaseReason() + "\"" : ""),
                        FakeData.swapIdFor(updated.getId()));
            } else {
                for (Employee e : employees.values()) {
                    if (!e.getId().equals(me.getId())) {
                        notify(e.getId(), NotificationType.SHIFT_RELEASED, "Nytt ledigt pass",
                                me.getName() + " har lagt ut " + describe(updated) + ".", null);
                    }
                }
            }
            updated = withCoworkers(updated);
        }
        bumpChanges();
        return updated;
    }

    @Override
    public Shift unrelease(String shiftId) throws AppException {
        sleep();
        Shift updated;
        synchronized (this) {
            Employee me = currentUser();
            Shift shift = findShift(shiftId);
            if (!shift.getEmployeeId().equals(me.getId()) || !shift.isReleased()) {
                throw new ShiftConflictException("Passet kan inte ångras – någon har redan tagit det.");
            }
            updated = clearRelease(shift, ShiftStatus.ASSIGNED);
            replace(updated);
            updated = withCoworkers(updated);
        }
        bumpChanges();
        return updated;
    }

    @Override
    public synchronized List<Shift> releasedShifts() throws AppException {
        sleep();
        Employee me = currentUser();
        return shifts.stream()
                .filter(s -> s.isReleased() && !s.getEmployeeId().equals(me.getId()) && isVisibleTo(s, me))
                .sorted(SHIFT_ORDER)
                .map(this::withCoworkers)
                .collect(Collectors.toList());
    }

    @Override
    public Shift claim(String shiftId) throws AppException {
        sleep();
        Shift result;
        synchronized (this) {
            result = claimLocked(currentUser(), shiftId);
        }
        bumpChanges();
        return result;
    }

    // ---- Byten ----

    @Override
    public synchronized List<SwapRequest> incomingSwaps() throws AppException {
        sleep();
        Employee me = currentUser();
        return shifts.stream()
                .filter(s -> s.isReleased() && s.getReleasedTo() instanceof ReleaseTarget.Colleague
                        && ((ReleaseTarget.Colleague) s.getReleasedTo()).getEmployeeId().equals(me.getId()))
                .sorted(SHIFT_ORDER)
                .map(s -> new SwapRequest(
                        FakeData.swapIdFor(s.getId()),
                        withCoworkers(s),
                        s.getReleasedBy() != null ? s.getReleasedBy() : employees.get(s.getEmployeeId()),
                        s.getReleasedAt() != null ? s.getReleasedAt() : clock.instant()))
                .collect(Collectors.toList());
    }

    @Override
    public Shift acceptSwap(String swapId) throws AppException {
        sleep();
        Shift result;
        synchronized (this) {
            Employee me = currentUser();
            result = claimLocked(me, pendingSwapShift(me, swapId).getId());
        }
        bumpChanges();
        return result;
    }

    @Override
    public void declineSwap(String swapId) throws AppException {
        sleep();
        synchronized (this) {
            Employee me = currentUser();
            Shift shift = pendingSwapShift(me, swapId);
            replace(clearRelease(shift, ShiftStatus.ASSIGNED));
            notify(shift.getEmployeeId(), NotificationType.SWAP_DECLINED,
                    me.getName() + " kunde inte ta passet",
                    describe(shift) + " är fortfarande ditt.", null);
        }
        bumpChanges();
    }

    // ---- Notiser ----

    @Override
    public synchronized List<Notification> notifications() throws AppException {
        sleep();
        Employee me = currentUser();
        updateUnread(me.getId());
        return notifications.stream()
                .filter(n -> n.getRecipientId().equals(me.getId()))
                .map(FakeNotification::getNotification)
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized void markNotificationsRead(List<String> ids) throws AppException {
        sleep();
        Employee me = currentUser();
        for (FakeNotification n : notifications) {
            if (n.getRecipientId().equals(me.getId()) && ids.contains(n.getNotification().getId())) {
                n.setNotification(n.getNotification().withRead(true));
            }
        }
        updateUnread(me.getId());
    }

    @Override
    public void refreshUnreadCount() throws AppException {
        sleep();
        synchronized (this) {
            Employee me = currentUser();
            updateUnread(me.getId());
        }
    }

    @Override
    public void registerDeviceToken(String fcmToken) throws AppException {
        sleep();
        synchronized (this) { currentUser(); }
    }

    // ---- Helpers ----

    private void sleep() {
        try { Thread.sleep(latencyMs); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }

    private Employee currentUser() throws UnauthorizedException {
        Employee e = session.getCurrentEmployee();
        if (e == null) throw new UnauthorizedException();
        return e;
    }

    private Shift claimLocked(Employee me, String shiftId) throws AppException {
        Shift shift = findShift(shiftId);
        if (!shift.isReleased() || shift.getEmployeeId().equals(me.getId()) || !isVisibleTo(shift, me)) {
            throw new ShiftConflictException("Passet är inte längre ledigt – någon hann före.");
        }
        List<Shift> mine = shifts.stream().filter(s -> s.getEmployeeId().equals(me.getId())).collect(Collectors.toList());
        if (ShiftConflicts.conflicts(shift, mine)) {
            throw new ShiftConflictException("Krockar med ditt pass samma dag.");
        }
        String previousOwner = shift.getEmployeeId();
        Shift updated = clearRelease(shift, ShiftStatus.SWAPPED).toBuilder().employeeId(me.getId()).build();
        replace(updated);
        Employee prev = employees.get(previousOwner);
        notify(previousOwner, NotificationType.SHIFT_TAKEN,
                me.getName() + " tog ditt pass", describe(updated) + " är inte längre ditt.", null);
        notify(FakeData.MANAGER_ID, NotificationType.SHIFT_TAKEN,
                "Pass har bytt person",
                describe(updated) + ": " + (prev != null ? prev.getName() : "?") + " → " + me.getName() + ".", null);
        return withCoworkers(updated);
    }

    private Shift pendingSwapShift(Employee me, String swapId) throws ShiftConflictException {
        for (Shift s : shifts) {
            if (FakeData.swapIdFor(s.getId()).equals(swapId) && s.isReleased()
                    && s.getReleasedTo() instanceof ReleaseTarget.Colleague
                    && ((ReleaseTarget.Colleague) s.getReleasedTo()).getEmployeeId().equals(me.getId())) {
                return s;
            }
        }
        throw new ShiftConflictException("Förfrågan gäller inte längre.");
    }

    private Shift findShift(String id) throws NotFoundException {
        for (Shift s : shifts) {
            if (s.getId().equals(id)) return s;
        }
        throw new NotFoundException();
    }

    private void replace(Shift updated) {
        for (int i = 0; i < shifts.size(); i++) {
            if (shifts.get(i).getId().equals(updated.getId())) { shifts.set(i, updated); return; }
        }
    }

    private boolean isVisibleTo(Shift shift, Employee me) {
        ReleaseTarget to = shift.getReleasedTo();
        if (to == null || to instanceof ReleaseTarget.All) return true;
        if (to instanceof ReleaseTarget.Colleague) return ((ReleaseTarget.Colleague) to).getEmployeeId().equals(me.getId());
        return false;
    }

    private Shift withCoworkers(Shift shift) {
        List<Employee> cw = shifts.stream()
                .filter(s -> s.getDate().equals(shift.getDate()) && s.getType() == shift.getType()
                        && !s.getEmployeeId().equals(shift.getEmployeeId()))
                .map(s -> employees.get(s.getEmployeeId()))
                .filter(e -> e != null)
                .distinct()
                .collect(Collectors.toList());
        return shift.toBuilder().coworkers(cw).build();
    }

    private Shift clearRelease(Shift shift, ShiftStatus newStatus) {
        return shift.toBuilder()
                .status(newStatus)
                .releaseReason(null)
                .releasedBy(null)
                .releasedAt(null)
                .releasedTo(null)
                .build();
    }

    private void notify(String recipientId, NotificationType type, String title, String body, String swapId) {
        Notification n = new Notification("n-" + (nextId++), type, title, body, clock.instant(), false, swapId);
        notifications.add(new FakeNotification(recipientId, n));
        Employee me = session.getCurrentEmployee();
        if (me != null) updateUnread(me.getId());
    }

    private void updateUnread(String meId) {
        int count = 0;
        for (FakeNotification n : notifications) {
            if (n.getRecipientId().equals(meId) && !n.getNotification().isRead()) count++;
        }
        _unreadCount.postValue(count);
    }

    private String describe(Shift shift) {
        String d = ShiftFormat.describe(shift);
        return d.substring(0, 1).toUpperCase(Locale.ROOT) + d.substring(1);
    }

    private void bumpChanges() {
        Integer current = _changes.getValue();
        _changes.postValue(current != null ? current + 1 : 1);
    }
}
