package miun.se.restaurang.notification;

import jakarta.annotation.Resource;
import jakarta.enterprise.concurrent.ManagedExecutorService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class BookingConfirmationService {
    private static final Logger LOG = Logger.getLogger(BookingConfirmationService.class.getName());

    @Resource(lookup = "java:comp/DefaultManagedExecutorService")
    private ManagedExecutorService executor;

    @Inject
    EmailService emails;

    @Inject
    SmsService sms;

    // Bakgrundsjobbet får bara bokningsuppgifter, ingen databasanslutning eller HTTP-begäran.
    public record Booking(int id, String name, LocalDate date, LocalTime time, int guests) {
        private static final DateTimeFormatter DATE =
                DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.forLanguageTag("sv-SE"));

        String formattedDate() {
            return date.format(DATE);
        }
    }

    public void schedule(Booking booking, String email, String phone) {
        // Payara sköter trådarna. Kunden behöver inte vänta på Brevo.
        executor.execute(() -> send(booking, email, phone));
    }

    void send(Booking booking, String email, String phone) {
        try {
            // Formuläret fyller i en av uppgifterna. Om båda finns väljer vi mejl.
            if (email != null) {
                emails.send(booking, email);
            } else if (phone != null) {
                sms.simulate(booking);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            LOG.log(Level.WARNING, "Bekräftelsen avbröts för bokning {0}.", booking.id());
        } catch (IOException | RuntimeException failure) {
            // Felmeddelanden kan innehålla kontaktuppgifter. Logga bara feltyp och bokningsnummer.
            LOG.log(Level.WARNING, "Bekräftelsen misslyckades för bokning {0} ({1}).",
                    new Object[]{booking.id(), failure.getClass().getSimpleName()});
        }
    }
}
