package se.antonsskafferi.koksvy.model;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * En lapp = en rättgång för ett bord. Oföränderlig: statusbyten skapar en ny instans
 * (waiting()/fired()/completed()/withReleaseAt()/withHeld()), vilket gör att DiffUtil i listan
 * ser ändringarna.
 *
 * Alla tider är absoluta tidsstämplar (epoch ms), så att kön kan återskapas efter en omstart.
 */
public final class Ticket {

    private final String id;
    private final int orderId;
    private final int table;
    private final Course course;
    private final List<Dish> dishes;
    private final TicketState state;
    private final long orderedAt;
    /**
     * När lappen kom in i aktiva kön (LAGA). Det är den planerade starttiden S som används
     * för prioriteten i kön.
     */
    @Nullable private final Long firedAt;
    @Nullable private final Long doneAt;
    /** När nedkylningen tar slut (VANTAR -> LAGA). */
    @Nullable private final Long releaseAt;
    /** Manuellt pausad: släpps aldrig automatiskt. */
    private final boolean held;
    /** Hur väntetiden räknades ut. */
    @Nullable private final Cooldown cooldown;

    public Ticket(String id, int orderId, int table, Course course, List<Dish> dishes,
                  TicketState state, long orderedAt, @Nullable Long firedAt, @Nullable Long doneAt) {
        this(id, orderId, table, course, dishes, state, orderedAt, firedAt, doneAt, null, false, null);
    }

    public Ticket(String id, int orderId, int table, Course course, List<Dish> dishes,
                  TicketState state, long orderedAt, @Nullable Long firedAt, @Nullable Long doneAt,
                  @Nullable Long releaseAt, boolean held, @Nullable Cooldown cooldown) {
        this.id = id;
        this.orderId = orderId;
        this.table = table;
        this.course = course;
        this.dishes = Collections.unmodifiableList(new ArrayList<>(dishes));
        this.state = state;
        this.orderedAt = orderedAt;
        this.firedAt = firedAt;
        this.doneAt = doneAt;
        this.releaseAt = releaseAt;
        this.held = held;
        this.cooldown = cooldown;
    }

    public static String idFor(int orderId, Course course) {
        return orderId + "-" + course.name();
    }

    /** Ny instans med status VANTAR (nedkylning) till releaseAt. */
    public Ticket waiting(long releaseAt, Cooldown c) {
        return new Ticket(id, orderId, table, course, dishes, TicketState.VANTAR, orderedAt,
                null, null, releaseAt, false, c);
    }

    /** Ny instans med status LAGA och firedAt = time. Uträkningen (cooldown) behålls. */
    public Ticket fired(long time) {
        return new Ticket(id, orderId, table, course, dishes, TicketState.LAGA, orderedAt,
                time, null, releaseAt, false, cooldown);
    }

    /** Ny instans med status KLAR och doneAt = time. */
    public Ticket completed(long time) {
        return new Ticket(id, orderId, table, course, dishes, TicketState.KLAR, orderedAt,
                firedAt, time, releaseAt, false, cooldown);
    }

    /** KLAR -> LAGA igen (t.ex. när servern inte tog emot "klar"). firedAt behålls. */
    public Ticket reopened() {
        return new Ticket(id, orderId, table, course, dishes, TicketState.LAGA, orderedAt,
                firedAt, null, releaseAt, false, cooldown);
    }

    /** Tillbaka till KOMMANDE (föregående rättgång är inte klar ändå). */
    public Ticket coming() {
        return new Ticket(id, orderId, table, course, dishes, TicketState.KOMMANDE, orderedAt,
                null, null);
    }

    /** Ny instans med en annan releaseAt (t.ex. "Fördröj 5 min"). */
    public Ticket withReleaseAt(long newReleaseAt) {
        return new Ticket(id, orderId, table, course, dishes, state, orderedAt,
                firedAt, doneAt, newReleaseAt, held, cooldown);
    }

    /** Ny instans som är pausad / återupptagen. */
    public Ticket withHeld(boolean newHeld) {
        return new Ticket(id, orderId, table, course, dishes, state, orderedAt,
                firedAt, doneAt, releaseAt, newHeld, cooldown);
    }

    public String getId() { return id; }
    public int getOrderId() { return orderId; }
    public int getTable() { return table; }
    public Course getCourse() { return course; }
    public List<Dish> getDishes() { return dishes; }
    public TicketState getState() { return state; }
    public long getOrderedAt() { return orderedAt; }
    @Nullable public Long getFiredAt() { return firedAt; }
    @Nullable public Long getDoneAt() { return doneAt; }
    @Nullable public Long getReleaseAt() { return releaseAt; }
    public boolean isHeld() { return held; }
    @Nullable public Cooldown getCooldown() { return cooldown; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Ticket)) return false;
        Ticket t = (Ticket) o;
        return orderId == t.orderId && table == t.table && orderedAt == t.orderedAt
                && held == t.held
                && id.equals(t.id) && course == t.course && state == t.state
                && dishes.equals(t.dishes)
                && Objects.equals(firedAt, t.firedAt) && Objects.equals(doneAt, t.doneAt)
                && Objects.equals(releaseAt, t.releaseAt) && Objects.equals(cooldown, t.cooldown);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, state, firedAt, doneAt, releaseAt, held);
    }
}
