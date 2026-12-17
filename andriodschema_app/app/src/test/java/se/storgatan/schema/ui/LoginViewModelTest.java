package se.storgatan.schema.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import se.storgatan.schema.data.fake.FakeData;
import se.storgatan.schema.data.fake.FakeRepository;
import se.storgatan.schema.data.session.InMemorySessionStore;
import se.storgatan.schema.domain.AppException;
import se.storgatan.schema.domain.AuthRepository;

/**
 * LoginViewModel uses LiveData + ExecutorService which require Android instrumentation.
 * These tests cover the underlying repository logic directly.
 */
public class LoginViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final InMemorySessionStore session = new InMemorySessionStore();
    private final AuthRepository repo = new FakeRepository(session, 0);

    @Test
    public void wrongPasswordReturnsError() {
        try {
            repo.login("erik@storgatan.se", "fel");
        } catch (AppException e) {
            assertEquals("Fel e-post eller lösenord.", e.getMessage());
            return;
        }
        throw new AssertionError("Expected exception");
    }

    @Test
    public void correctCredentialsReturnsEmployee() throws AppException {
        var employee = repo.login("erik@storgatan.se", FakeData.PASSWORD);
        assertEquals("Erik", employee.getName());
    }
}
