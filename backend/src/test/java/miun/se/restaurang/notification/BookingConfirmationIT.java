package miun.se.restaurang.notification;

import jakarta.enterprise.concurrent.ManagedExecutorService;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import miun.se.restaurang.BokningResource;
import miun.se.restaurang.notification.BookingConfirmationService.Booking;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.lang.reflect.Proxy;
import java.net.http.HttpRequest;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.Flow;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.*;

/** Isolerat test med Payaras bibliotek. Kräver ingen server, MySQL eller Brevo-nyckel. */
class BookingConfirmationIT {
    private static final String CUSTOMER = "anna@example.com";
    private static final String SENDER = "bokning@example.org";

    private final BokningResource resource = new BokningResource();
    private final Queue<Runnable> jobs = new ArrayDeque<>();
    private final LocalDate date = LocalDate.now().plusDays(1);
    private Connection testConnection;
    private HttpRequest mail;
    private String sms;
    private boolean rejectJobs;

    @BeforeEach
    void prepare() throws Exception {
        // Varje test får en egen H2-tabell i minnet. Ingen konfiguration läses från Payara.
        String url = "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL";
        testConnection = DriverManager.getConnection(url);
        try (var sql = testConnection.createStatement()) {
            sql.execute("""
                    CREATE TABLE bokningar (
                        id INT AUTO_INCREMENT PRIMARY KEY, namn VARCHAR(100),
                        epost VARCHAR(150), telefon VARCHAR(30), datum DATE, tid TIME,
                        antal INT, meddelande VARCHAR(500), status VARCHAR(16) DEFAULT 'BOKAD',
                        bord_nr INT, besok_id INT)
                    """);
        }
        DataSource dataSource = (DataSource) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{DataSource.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getConnection")) return DriverManager.getConnection(url);
                    throw new UnsupportedOperationException(method.getName());
                });

        // Vi kör kön själva så att vi kan kontrollera bokningen innan bekräftelsen skapas.
        var confirmations = new BookingConfirmationService();
        var executor = Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{ManagedExecutorService.class}, (proxy, method, args) -> {
                    assertEquals("execute", method.getName());
                    if (rejectJobs) throw new RejectedExecutionException();
                    jobs.add((Runnable) args[0]);
                    return null;
                });
        inject(confirmations, "executor", executor);
        confirmations.emails = new EmailService() {
            @Override
            void send(Booking booking, String recipient) {
                // Skapa samma HTTP-anrop som i produktion men skicka det aldrig.
                mail = EmailService.buildRequest(booking, recipient, SENDER, UUID.randomUUID().toString());
            }
        };
        confirmations.sms = new SmsService() {
            @Override
            void simulate(Booking booking) {
                sms = SmsService.preview(booking);
            }
        };
        inject(resource, "database", dataSource);
        inject(resource, "confirmations", confirmations);
    }

    @AfterEach
    void close() throws Exception {
        if (testConnection != null) testConnection.close();
    }

    @Test
    void bookingAddressesTheCustomerAndUsesTheSavedBookingNumber() throws Exception {
        Response result = resource.create(form("epost", CUSTOMER));
        assertEquals(201, result.getStatus());
        JsonObject saved = (JsonObject) result.getEntity();
        assertFalse(saved.containsKey("epost"));
        assertFalse(saved.containsKey("telefon"));
        try (var sql = testConnection.createStatement();
             var rows = sql.executeQuery("SELECT id, epost, telefon FROM bokningar")) {
            assertTrue(rows.next());
            assertEquals(saved.getInt("id"), rows.getInt("id"));
            assertEquals(CUSTOMER, rows.getString("epost"));
            assertNull(rows.getString("telefon"));
            assertFalse(rows.next());
        }

        assertNull(mail);
        assertEquals(1, jobs.size());
        jobs.remove().run();
        assertNull(sms);
        assertEquals("POST", mail.method());
        assertEquals("https://api.brevo.com/v3/smtp/email", mail.uri().toString());
        assertTrue(mail.headers().firstValue("api-key").isPresent());
        JsonObject body = readBody(mail);
        assertEquals(SENDER, body.getJsonObject("sender").getString("email"));
        assertEquals("Antons Skafferi", body.getJsonObject("sender").getString("name"));
        assertEquals(1, body.getJsonArray("to").size());
        assertEquals(CUSTOMER, body.getJsonArray("to").getJsonObject(0).getString("email"));
        String html = body.getString("htmlContent");
        assertTrue(html.contains("Anna Test"));
        DateTimeFormatter swedishDate = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.forLanguageTag("sv"));
        assertTrue(html.contains(date.format(swedishDate)));
        assertTrue(html.contains("18:30"));
        assertTrue(html.contains(">4</td>"));
        assertTrue(html.contains(">" + saved.getInt("id") + "</td>"));
        Files.writeString(Path.of("target", "provbokning-mejl.html"), html);
    }

    @Test
    void phoneBookingOnlyCreatesSimulatedSms() throws Exception {
        Response result = resource.create(form("telefon", "0700000000"));
        assertEquals(201, result.getStatus());
        assertEquals(1, jobs.size());
        jobs.remove().run();
        assertNull(mail);
        assertTrue(sms.contains("SIMULERAT SMS"));
        assertTrue(sms.contains("18:30 för 4 gäster"));
        assertTrue(sms.contains("Bokningsnummer " + ((JsonObject) result.getEntity()).getInt("id")));
        Files.writeString(Path.of("target", "provbokning-sms.txt"), sms);
    }

    @Test
    void invalidContactDoesNotQueueConfirmation() {
        var failure = assertThrows(WebApplicationException.class,
                () -> resource.create(form("epost", "felaktig")));
        assertEquals(400, failure.getResponse().getStatus());
        assertTrue(jobs.isEmpty());
    }

    @Test
    void missingTableDoesNotQueueConfirmation() throws Exception {
        // När sista anslutningen stängs försvinner H2-tabellen. Nästa anslutning är tom.
        testConnection.close();
        var failure = assertThrows(WebApplicationException.class,
                () -> resource.create(form("epost", CUSTOMER)));
        assertEquals(500, failure.getResponse().getStatus());
        assertTrue(jobs.isEmpty());
        assertNull(mail);
        assertNull(sms);
    }

    @Test
    void rejectedJobDoesNotCancelBooking() throws Exception {
        rejectJobs = true;
        assertEquals(201, resource.create(form("epost", CUSTOMER)).getStatus());
        assertTrue(jobs.isEmpty());
        try (var sql = testConnection.createStatement();
             var rows = sql.executeQuery("SELECT COUNT(*) FROM bokningar")) {
            assertTrue(rows.next());
            assertEquals(1, rows.getInt(1));
        }
    }

    private JsonObject form(String field, String contact) {
        return Json.createObjectBuilder().add("namn", "Anna Test")
                .add("antal", 4).add("datum", date.toString()).add("tid", "18:30")
                .add(field, contact).addNull(field.equals("epost") ? "telefon" : "epost").build();
    }

    // Motsvarar de fält som Payara fyller i när appen startar.
    private static void inject(Object target, String fieldName, Object value) throws Exception {
        var field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    // Läs de faktiska UTF-8-byten som HttpClient skulle skicka utan att öppna en anslutning.
    private static JsonObject readBody(HttpRequest request) {
        var bytes = new ByteArrayOutputStream();
        request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<>() {
            public void onSubscribe(Flow.Subscription subscription) { subscription.request(Long.MAX_VALUE); }
            public void onNext(ByteBuffer buffer) {
                byte[] chunk = new byte[buffer.remaining()];
                buffer.get(chunk);
                bytes.writeBytes(chunk);
            }
            public void onError(Throwable error) { fail(error); }
            public void onComplete() {}
        });
        try (var reader = Json.createReader(new StringReader(bytes.toString(StandardCharsets.UTF_8)))) {
            return reader.readObject();
        }
    }
}
