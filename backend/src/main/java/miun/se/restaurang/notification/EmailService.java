package miun.se.restaurang.notification;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.json.Json;
import miun.se.restaurang.notification.BookingConfirmationService.Booking;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class EmailService {
    private static final Logger LOG = Logger.getLogger(EmailService.class.getName());
    private static final URI BREVO = URI.create("https://api.brevo.com/v3/smtp/email");
    private static final String RESTAURANT = "Antons Skafferi";

    // Samma klient kan återanvändas för alla bokningar.
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    void send(Booking booking, String recipient) throws IOException, InterruptedException {
        String apiKey = System.getenv("BREVO_API_KEY");
        String sender = System.getenv("BREVO_SENDER_EMAIL");
        if (apiKey == null || apiKey.isBlank() || sender == null || sender.isBlank()) {
            LOG.warning("Inget mejl skickades. Ange BREVO_API_KEY och BREVO_SENDER_EMAIL i Payaras miljö.");
            return;
        }

        HttpRequest request = buildRequest(booking, recipient, sender, apiKey);
        // Svaret kan innehålla kunduppgifter. Vi behöver bara statuskoden.
        int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        if (status < 200 || status >= 300) {
            LOG.log(Level.WARNING, "Brevo avvisade mejlet för bokning {0} (HTTP {1}).",
                    new Object[]{booking.id(), status});
        }
    }

    static HttpRequest buildRequest(Booking booking, String recipient, String sender, String apiKey) {
        // Jakarta JSON hanterar citattecken och radbrytningar i mejlet.
        String body = Json.createObjectBuilder()
                .add("sender", Json.createObjectBuilder().add("name", RESTAURANT).add("email", sender))
                .add("to", Json.createArrayBuilder().add(Json.createObjectBuilder().add("email", recipient)))
                .add("subject", "Din bokningsbekräftelse från " + RESTAURANT)
                .add("htmlContent", html(booking))
                .build().toString();

        return HttpRequest.newBuilder(BREVO)
                .timeout(Duration.ofSeconds(10))
                .header("api-key", apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    static String html(Booking booking) {
        // Samma färger och typsnitt som i styles.css. Mejlet ska fungera utan externa filer.
        return """
                <!doctype html>
                <html lang="sv">
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"></head>
                <body style="margin:0;background:#faf9f6;color:#51463c">
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" align="center"
                         style="max-width:540px;margin:0 auto;border:1px solid #e6d5bd;background:#faf9f6;
                                color:#51463c;font:16px/1.5 'Courier New',Courier,monospace">
                    <tr><td align="center" style="padding:24px;background:#cbb08d;
                            font:bold 27px Georgia,serif;letter-spacing:2px">%s</td></tr>
                    <tr><td style="padding:28px 24px">
                      <h1 style="margin:0 0 16px;font:normal 26px Georgia,serif">Ditt bord är bokat</h1>
                      <p style="overflow-wrap:anywhere">Hej %s! Tack för din bokning.</p>
                      <table width="100%%" cellpadding="5" cellspacing="0"
                             style="color:#51463c;font:15px/1.5 'Courier New',Courier,monospace;
                                    border-top:1px solid #e6d5bd;border-bottom:1px solid #e6d5bd">
                        <tr><th align="left" scope="row">Datum</th><td align="right">%s</td></tr>
                        <tr><th align="left" scope="row">Tid</th><td align="right">%s</td></tr>
                        <tr><th align="left" scope="row">Antal gäster</th><td align="right">%d</td></tr>
                        <tr><th align="left" scope="row">Bokningsnummer</th><td align="right">%d</td></tr>
                      </table>
                      <p style="margin:24px 0 0;font:italic 20px Georgia,serif">Varmt välkommen!</p>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(RESTAURANT, escapeHtml(booking.name()), booking.formattedDate(),
                booking.time(), booking.guests(), booking.id());
    }

    // Kundens namn är fri text och får aldrig tolkas som HTML.
    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
