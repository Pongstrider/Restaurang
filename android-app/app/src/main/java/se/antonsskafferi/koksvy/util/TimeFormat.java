package se.antonsskafferi.koksvy.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Tids- och datumformat på svenska. */
public final class TimeFormat {

    public static final Locale SWEDISH = new Locale("sv", "SE");

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm", SWEDISH);
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", SWEDISH);

    private TimeFormat() {
    }

    /** "18:54" */
    public static String time(long epochMillis) {
        return TIME.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
    }

    /** "Onsdag 2 december 2026" – stor första bokstav. */
    public static String date(long epochMillis) {
        String s = DATE.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
        if (s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase(SWEDISH) + s.substring(1);
    }
}
