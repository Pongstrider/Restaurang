package se.storgatan.schema.data.fake;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

import se.storgatan.schema.domain.Employee;
import se.storgatan.schema.domain.Notification;
import se.storgatan.schema.domain.NotificationType;
import se.storgatan.schema.domain.ReleaseTarget;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftFormat;
import se.storgatan.schema.domain.ShiftStatus;
import se.storgatan.schema.domain.ShiftType;

public final class FakeData {
    public static final String PASSWORD = "storgatan";
    public static final ZoneId ZONE = ShiftFormat.ZONE;

    public static final Employee ERIK = new Employee("e-erik", "Erik");
    public static final Employee SARA = new Employee("e-sara", "Sara");
    public static final Employee LINA = new Employee("e-lina", "Lina");
    public static final Employee OMAR = new Employee("e-omar", "Omar");
    public static final Employee MAJA = new Employee("e-maja", "Maja");
    public static final Employee JOHAN = new Employee("e-johan", "Johan");
    public static final Employee ELIN = new Employee("e-elin", "Elin");
    public static final String MANAGER_ID = "e-anders";

    public static final List<Employee> EMPLOYEES = Arrays.asList(ERIK, SARA, LINA, OMAR, MAJA, JOHAN, ELIN);

    public static String emailFor(Employee employee) {
        return employee.getName().toLowerCase() + "@storgatan.se";
    }

    private static LocalDate d(int day) { return d(day, 12); }
    private static LocalDate d(int day, int month) { return LocalDate.of(2026, month, day); }
    private static final LocalTime LUNCH_START = LocalTime.of(10, 0);
    private static final LocalTime LUNCH_END = LocalTime.of(15, 0);
    private static final LocalTime DINNER_START = LocalTime.of(16, 0);
    private static final LocalTime DINNER_END = LocalTime.of(23, 0);

    public static Instant at(int day, int month, int hour, int minute) {
        return LocalDateTime.of(2026, month, day, hour, minute).atZone(ZONE).toInstant();
    }

    private static Shift lunch(String id, LocalDate date, Employee who) {
        return new Shift(id, date, ShiftType.LUNCH, LUNCH_START, LUNCH_END, who.getId(), ShiftStatus.ASSIGNED);
    }

    private static Shift dinner(String id, LocalDate date, Employee who) {
        return new Shift(id, date, ShiftType.MIDDAG, DINNER_START, DINNER_END, who.getId(), ShiftStatus.ASSIGNED);
    }

    private static Shift released(Shift shift, String reason, Employee by, Instant at, ReleaseTarget to) {
        return shift.toBuilder()
                .status(ShiftStatus.RELEASED)
                .releaseReason(reason)
                .releasedBy(by)
                .releasedAt(at)
                .releasedTo(to)
                .build();
    }

    public static String swapIdFor(String shiftId) { return "swap-" + shiftId; }

    public static List<Shift> shifts() {
        return Arrays.asList(
                dinner("p-101", d(1), ERIK),
                lunch("p-102", d(2), ERIK),
                dinner("p-103", d(4), ERIK),
                dinner("p-104", d(5), ERIK),

                dinner("p-201", d(1), MAJA), dinner("p-202", d(1), OMAR), dinner("p-203", d(1), ELIN),
                dinner("p-204", d(1), JOHAN),
                lunch("p-211", d(2), SARA), lunch("p-212", d(2), MAJA),
                dinner("p-221", d(4), LINA), dinner("p-222", d(4), OMAR), dinner("p-223", d(4), JOHAN),
                dinner("p-231", d(5), SARA), dinner("p-232", d(5), ELIN), dinner("p-233", d(5), MAJA),
                dinner("p-234", d(5), JOHAN),

                lunch("p-301", d(3), LINA), dinner("p-302", d(3), OMAR), dinner("p-303", d(3), JOHAN),
                lunch("p-311", d(4), LINA), lunch("p-321", d(5), SARA), lunch("p-331", d(6), ELIN),

                released(lunch("p-401", d(5), JOHAN), "Ska på bröllop", JOHAN, at(25, 11, 18, 40), ReleaseTarget.All.INSTANCE),
                released(lunch("p-402", d(4), MAJA), "Tandläkartid", MAJA, at(26, 11, 8, 15), ReleaseTarget.All.INSTANCE),
                released(dinner("p-403", d(3), MAJA), "Min son är sjuk", MAJA, at(26, 11, 7, 30), ReleaseTarget.All.INSTANCE),
                released(lunch("p-404", d(6), MAJA), "Kan du ta min söndag?", MAJA, at(26, 11, 9, 5), new ReleaseTarget.Colleague(ERIK.getId()))
        );
    }

    public static List<FakeNotification> notifications() {
        return Arrays.asList(
                new FakeNotification(ERIK.getId(), new Notification(
                        "n-1", NotificationType.SWAP_REQUEST, "Maja vill ge dig ett pass",
                        "Sön 6 dec, lunch 10–15. \"Kan du ta min söndag?\"",
                        at(26, 11, 9, 5), false, swapIdFor("p-404"))),
                new FakeNotification(ERIK.getId(), new Notification(
                        "n-2", NotificationType.SHIFT_RELEASED, "Nytt ledigt pass",
                        "Maja har lagt ut tor 3 dec, middag 16–23.",
                        at(26, 11, 7, 30), false)),
                new FakeNotification(ERIK.getId(), new Notification(
                        "n-3", NotificationType.INFO, "Schemat för vecka 49 är klart",
                        "Du har fyra pass den här veckan.",
                        at(23, 11, 12, 0), true))
        );
    }

    private FakeData() {}
}
