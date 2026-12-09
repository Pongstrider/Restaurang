package se.storgatan.schema.domain;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ShiftFormat {
    public static final ZoneId ZONE = ZoneId.of("Europe/Stockholm");

    private static final Map<DayOfWeek, String> SHORT_DAYS = new EnumMap<>(DayOfWeek.class);
    private static final Map<DayOfWeek, String> LONG_DAYS = new EnumMap<>(DayOfWeek.class);
    private static final List<String> MONTHS = Arrays.asList(
            "jan", "feb", "mars", "apr", "maj", "juni", "juli", "aug", "sep", "okt", "nov", "dec");

    static {
        SHORT_DAYS.put(DayOfWeek.MONDAY, "mån"); SHORT_DAYS.put(DayOfWeek.TUESDAY, "tis");
        SHORT_DAYS.put(DayOfWeek.WEDNESDAY, "ons"); SHORT_DAYS.put(DayOfWeek.THURSDAY, "tor");
        SHORT_DAYS.put(DayOfWeek.FRIDAY, "fre"); SHORT_DAYS.put(DayOfWeek.SATURDAY, "lör");
        SHORT_DAYS.put(DayOfWeek.SUNDAY, "sön");

        LONG_DAYS.put(DayOfWeek.MONDAY, "måndag"); LONG_DAYS.put(DayOfWeek.TUESDAY, "tisdag");
        LONG_DAYS.put(DayOfWeek.WEDNESDAY, "onsdag"); LONG_DAYS.put(DayOfWeek.THURSDAY, "torsdag");
        LONG_DAYS.put(DayOfWeek.FRIDAY, "fredag"); LONG_DAYS.put(DayOfWeek.SATURDAY, "lördag");
        LONG_DAYS.put(DayOfWeek.SUNDAY, "söndag");
    }

    private ShiftFormat() {}

    public static String shortDate(LocalDate date) {
        return SHORT_DAYS.get(date.getDayOfWeek()) + " " + date.getDayOfMonth() + " " + MONTHS.get(date.getMonthValue() - 1);
    }

    public static String longDate(LocalDate date) {
        String day = LONG_DAYS.get(date.getDayOfWeek());
        String capitalized = day.substring(0, 1).toUpperCase(Locale.ROOT) + day.substring(1);
        return capitalized + " " + date.getDayOfMonth() + " " + MONTHS.get(date.getMonthValue() - 1);
    }

    public static String shortDay(LocalDate date) {
        return SHORT_DAYS.get(date.getDayOfWeek());
    }

    public static int week(LocalDate date) {
        return date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
    }

    public static String type(ShiftType type) {
        return type == ShiftType.LUNCH ? "Lunch" : "Middag";
    }

    public static String time(LocalTime start, LocalTime end) {
        return clock(start) + "–" + clock(end);
    }

    private static String clock(LocalTime t) {
        return t.getMinute() == 0 ? String.valueOf(t.getHour()) : t.getHour() + "." + String.format(Locale.ROOT, "%02d", t.getMinute());
    }

    public static String describe(Shift shift) {
        return shortDate(shift.getDate()) + ", " + type(shift.getType()).toLowerCase(Locale.ROOT) + " " + time(shift.getStart(), shift.getEnd());
    }

    public static String relative(Instant instant, Instant now) {
        long minutes = ChronoUnit.MINUTES.between(instant, now);
        ZonedDateTime then = instant.atZone(ZONE);
        LocalDate today = now.atZone(ZONE).toLocalDate();
        String hhmm = then.getHour() + "." + String.format(Locale.ROOT, "%02d", then.getMinute());
        if (minutes < 1) return "nyss";
        if (minutes < 60) return "för " + minutes + " min sedan";
        if (then.toLocalDate().equals(today)) return "i dag " + hhmm;
        if (then.toLocalDate().equals(today.minusDays(1))) return "i går " + hhmm;
        return then.getDayOfMonth() + " " + MONTHS.get(then.getMonthValue() - 1);
    }
}
