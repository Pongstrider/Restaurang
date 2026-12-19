package miun.se.restaurang.notification;

import miun.se.restaurang.notification.BookingConfirmationService.Booking;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BookingConfirmationServiceTest {
    private static final Booking BOOKING = new Booking(125, "Anna Test",
            LocalDate.of(2027, 1, 15), LocalTime.of(18, 30), 4);
    private static final String EMAIL = "anna@example.com";
    private static final String PHONE = "0700000000";

    private final BookingConfirmationService service = new BookingConfirmationService();
    private final List<String> sent = new ArrayList<>();

    @BeforeEach
    void useLocalServices() {
        // Ersätt utskicken även om datorn råkar ha en riktig Brevo-nyckel.
        service.emails = new EmailService() {
            @Override
            void send(Booking booking, String recipient) {
                assertEquals(BOOKING, booking);
                sent.add(recipient);
            }
        };
        service.sms = new SmsService() {
            @Override
            void simulate(Booking booking) {
                sent.add(SmsService.preview(booking));
            }
        };
    }

    @Test
    void sendsOnlyToSelectedEmail() {
        service.send(BOOKING, EMAIL, null);
        assertEquals(List.of(EMAIL), sent);
    }

    @Test
    void choosesOnlyEmailWhenBothContactDetailsArePresent() {
        service.send(BOOKING, EMAIL, PHONE);
        assertEquals(List.of(EMAIL), sent);
    }

    @Test
    void demonstratesSimulatedSmsWithFictionalBooking() {
        service.send(BOOKING, null, PHONE);
        assertEquals(1, sent.size());
        String preview = sent.get(0);
        assertTrue(preview.contains("SIMULERAT SMS"));
        assertTrue(preview.contains("Antons Skafferi"));
        assertTrue(preview.contains("15 januari 2027 kl. 18:30 för 4 gäster"));
        assertTrue(preview.contains("Bokningsnummer 125"));
        assertFalse(preview.contains(PHONE));
        assertFalse(preview.contains(BOOKING.name()));
        System.out.println(preview);
    }

    @Test
    void emailFailureDoesNotEscapeOrTriggerSms() {
        service.emails = new EmailService() {
            @Override
            void send(Booking booking, String recipient) throws IOException {
                throw new IOException("Simulerat nätverksfel");
            }
        };
        assertDoesNotThrow(() -> service.send(BOOKING, EMAIL, PHONE));
        assertTrue(sent.isEmpty());
    }

    @Test
    void htmlIncludesTheBookingAndEscapesCustomerInput() {
        Booking booking = new Booking(125, "Åsa & <b>Eva</b>", BOOKING.date(), BOOKING.time(), 4);
        String html = EmailService.html(booking);
        assertTrue(html.contains("Antons Skafferi"));
        assertTrue(html.contains("Åsa &amp; &lt;b&gt;Eva&lt;/b&gt;"));
        assertFalse(html.contains("<b>Eva</b>"));
        assertTrue(html.contains("15 januari 2027"));
        assertTrue(html.contains("18:30"));
        assertTrue(html.contains("Antal gäster"));
        assertTrue(html.contains(">4</td>"));
        assertTrue(html.contains("Bokningsnummer"));
        assertTrue(html.contains(">125</td>"));
    }
}
