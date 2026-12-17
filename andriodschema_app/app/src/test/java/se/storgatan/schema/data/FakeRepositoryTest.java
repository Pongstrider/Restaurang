package se.storgatan.schema.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import java.time.Clock;
import java.time.ZoneOffset;

import se.storgatan.schema.data.fake.FakeData;
import se.storgatan.schema.data.fake.FakeRepository;
import se.storgatan.schema.data.session.InMemorySessionStore;
import se.storgatan.schema.data.session.SessionState;
import se.storgatan.schema.domain.AppException;
import se.storgatan.schema.domain.InvalidCredentialsException;
import se.storgatan.schema.domain.ReleaseTarget;
import se.storgatan.schema.domain.ShiftConflictException;
import se.storgatan.schema.domain.ShiftStatus;
import se.storgatan.schema.domain.UnauthorizedException;

public class FakeRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private InMemorySessionStore session;
    private FakeRepository repo;

    @Before
    public void setUp() {
        session = new InMemorySessionStore();
        repo = new FakeRepository(session, Clock.fixed(FakeData.at(26, 11, 12, 0), ZoneOffset.UTC), 0);
    }

    private void loginAsErik() throws AppException {
        repo.login("erik@storgatan.se", FakeData.PASSWORD);
    }

    @Test
    public void loginSavesSessionAndWrongPasswordFails() throws AppException {
        try {
            repo.login("erik@storgatan.se", "fel");
            fail("Expected InvalidCredentialsException");
        } catch (InvalidCredentialsException ignored) {}

        var erik = repo.login("  Erik@Storgatan.se ", FakeData.PASSWORD);
        assertEquals("Erik", erik.getName());
        assertTrue(session.getState().getValue() instanceof SessionState.LoggedIn);
    }

    @Test
    public void withoutLoginThrows401() {
        try {
            repo.myShifts();
            fail("Expected UnauthorizedException");
        } catch (AppException e) {
            assertTrue(e instanceof UnauthorizedException);
        }
    }

    @Test
    public void erikHasFourShiftsSortedWithCoworkers() throws AppException {
        loginAsErik();
        var shifts = repo.myShifts();
        assertEquals(4, shifts.size());
        assertEquals("p-101", shifts.get(0).getId());
        assertEquals("p-102", shifts.get(1).getId());
        assertEquals("p-103", shifts.get(2).getId());
        assertEquals("p-104", shifts.get(3).getId());
        assertEquals(4, shifts.get(0).getCoworkers().size());
    }

    @Test
    public void releasedShiftsShowsCorrectShifts() throws AppException {
        loginAsErik();
        var released = repo.releasedShifts();
        assertEquals(4, released.size());
    }

    @Test
    public void releaseAndUnreleaseVisibleImmediately() throws AppException {
        loginAsErik();
        repo.release("p-101", "  Sjuk  ", ReleaseTarget.All.INSTANCE);
        var released = repo.myShifts().stream().filter(s -> s.getId().equals("p-101")).findFirst().get();
        assertEquals(ShiftStatus.RELEASED, released.getStatus());
        assertEquals("Sjuk", released.getReleaseReason());

        repo.unrelease("p-101");
        var back = repo.myShifts().stream().filter(s -> s.getId().equals("p-101")).findFirst().get();
        assertEquals(ShiftStatus.ASSIGNED, back.getStatus());
        assertNull(back.getReleaseReason());
    }

    @Test
    public void claimNonConflictingShiftMovesToMe() throws AppException {
        loginAsErik();
        var taken = repo.claim("p-403");
        assertEquals(FakeData.ERIK.getId(), taken.getEmployeeId());
        assertEquals(ShiftStatus.SWAPPED, taken.getStatus());
        assertTrue(repo.myShifts().stream().anyMatch(s -> s.getId().equals("p-403")));
        assertFalse(repo.releasedShifts().stream().anyMatch(s -> s.getId().equals("p-403")));
    }

    @Test
    public void claimConflictingShiftThrows409() throws AppException {
        loginAsErik();
        try {
            repo.claim("p-402");
            fail("Expected ShiftConflictException");
        } catch (ShiftConflictException ignored) {}
        assertTrue(repo.releasedShifts().stream().anyMatch(s -> s.getId().equals("p-402")));
    }

    @Test
    public void sameShiftCannotBeTakenTwice() throws AppException {
        loginAsErik();
        repo.claim("p-403");
        repo.logout();
        repo.login("lina@storgatan.se", FakeData.PASSWORD);
        try {
            repo.claim("p-403");
            fail("Expected ShiftConflictException");
        } catch (ShiftConflictException ignored) {}
    }

    @Test
    public void acceptSwapGivesMeTheShift() throws AppException {
        loginAsErik();
        var swap = repo.incomingSwaps().get(0);
        assertEquals("Maja", swap.getFrom().getName());
        repo.acceptSwap(swap.getId());
        assertTrue(repo.myShifts().stream().anyMatch(s -> s.getId().equals("p-404")));
        assertTrue(repo.incomingSwaps().isEmpty());
    }

    @Test
    public void declineSwapLeavesShiftWithColleague() throws AppException {
        loginAsErik();
        repo.declineSwap(repo.incomingSwaps().get(0).getId());
        assertFalse(repo.myShifts().stream().anyMatch(s -> s.getId().equals("p-404")));
        assertTrue(repo.incomingSwaps().isEmpty());
        assertFalse(repo.releasedShifts().stream().anyMatch(s -> s.getId().equals("p-404")));
    }

    @Test
    public void releaseToColleagueCreatesSwapRequest() throws AppException {
        loginAsErik();
        repo.release("p-103", null, new ReleaseTarget.Colleague(FakeData.MAJA.getId()));
        repo.logout();
        repo.login("maja@storgatan.se", FakeData.PASSWORD);
        assertEquals("p-103", repo.incomingSwaps().get(0).getShift().getId());
        assertTrue(repo.notifications().stream().anyMatch(n ->
                n.getSwapId() != null && n.getSwapId().equals(FakeData.swapIdFor("p-103")) && !n.isRead()));
    }

    @Test
    public void unreadNotificationsCountAndMarkAsRead() throws AppException {
        loginAsErik();
        assertEquals(Integer.valueOf(2), repo.getUnreadCount().getValue());
        var unread = repo.notifications().stream().filter(n -> !n.isRead()).map(n -> n.getId()).collect(java.util.stream.Collectors.toList());
        repo.markNotificationsRead(unread);
        assertEquals(Integer.valueOf(0), repo.getUnreadCount().getValue());
    }
}
