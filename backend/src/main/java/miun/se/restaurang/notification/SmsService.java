package miun.se.restaurang.notification;

import jakarta.enterprise.context.ApplicationScoped;
import miun.se.restaurang.notification.BookingConfirmationService.Booking;

import java.util.logging.Logger;

@ApplicationScoped
public class SmsService {
    private static final Logger LOG = Logger.getLogger(SmsService.class.getName());

    // Ingen SMS-leverantör används. Visa innehållet endast vid lokal demonstration.
    void simulate(Booking booking) {
        if (Boolean.parseBoolean(System.getenv("SMS_DEMO"))) {
            LOG.info(preview(booking));
        } else {
            LOG.info("SIMULERAT SMS – inget SMS skickades.");
        }
    }

    // Namn och telefonnummer ska inte hamna i serverloggen.
    static String preview(Booking booking) {
        String guests = booking.guests() == 1 ? "1 gäst" : booking.guests() + " gäster";
        return "SIMULERAT SMS – inget SMS skickades. Antons Skafferi: "
                + "Ditt bord är bokat den " + booking.formattedDate() + " kl. " + booking.time()
                + " för " + guests + ". Bokningsnummer " + booking.id() + ". Välkommen!";
    }
}
