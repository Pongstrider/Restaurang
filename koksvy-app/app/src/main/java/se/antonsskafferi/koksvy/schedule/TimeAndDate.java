package se.antonsskafferi.koksvy.schedule;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * All tids- och datumhantering i köksvyn samlad på ett ställe, byggd på java.time.
 * Tider lagras som epoch-millisekunder; omräkningar till och från klocktid sker i
 * restaurangens tidszon {@link #ZONE}.
 */
public final class TimeAndDate {

    /** Restaurangens tidszon. */
    public static final ZoneId ZONE = ZoneId.of("Europe/Stockholm");

    /** Systemklockan i restaurangens tidszon. */
    private static final Clock CLOCK = Clock.system(ZONE);

    /** Format för klockslag på korten, t.ex. "18:54". */
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private TimeAndDate() {
    }

    /**
     * Aktuell tid enligt systemklockan i {@link #ZONE}.
     *
     * @return nuvarande tidsstämpel i epoch-millisekunder
     */
    public static long now() {
        return CLOCK.millis();
    }

    /**
     * Lägger till ett antal minuter till en tidsstämpel.
     *
     * @param millis  tidsstämpel i epoch-millisekunder
     * @param minutes antal minuter att lägga till (får vara negativt)
     * @return den nya tidsstämpeln i epoch-millisekunder
     */
    public static long plusMinutes(long millis, long minutes) {
        return Instant.ofEpochMilli(millis).plus(Duration.ofMinutes(minutes)).toEpochMilli();
    }

    /**
     * Räknar om minuter till millisekunder.
     *
     * @param minutes antal minuter
     * @return samma tidslängd i millisekunder
     */
    public static long minutesToMillis(long minutes) {
        return Duration.ofMinutes(minutes).toMillis();
    }

    /**
     * Klockslaget för en tidsstämpel i {@link #ZONE}.
     *
     * @param millis tidsstämpel i epoch-millisekunder
     * @return klockslaget
     */
    public static LocalTime toLocalTime(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZONE).toLocalTime();
    }

    /**
     * Formaterar en tidsstämpel som "HH:mm" i {@link #ZONE}, för korten i UI:t.
     *
     * @param millis tidsstämpel i epoch-millisekunder
     * @return klockslaget som text, t.ex. "18:54"
     */
    public static String formatHHmm(long millis) {
        return HH_MM.format(toLocalTime(millis));
    }
}
