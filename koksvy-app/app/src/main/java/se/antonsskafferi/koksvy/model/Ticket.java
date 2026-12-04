package se.antonsskafferi.koksvy.model;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * En lapp = en rättgång för ett bord. Oföränderlig: statusbyten skapar en ny instans
 * (fired()/completed()), vilket gör att DiffUtil i listan ser ändringarna.
 */
public final class Ticket {

    private final String id;
    private final int orderId;
    private final int table;
    private final Course course;
    private final List<Dish> dishes;
    private final TicketState state;
    private final long orderedAt;
    @Nullable private final Long firedAt;
    @Nullable private final Long doneAt;

    public Ticket(String id, int orderId, int table, Course course, List<Dish> dishes,
                  TicketState state, long orderedAt, @Nullable Long firedAt, @Nullable Long doneAt) {
        this.id = id;
        this.orderId = orderId;
        this.table = table;
        this.course = course;
        this.dishes = Collections.unmodifiableList(new ArrayList<>(dishes));
        this.state = state;
        this.orderedAt = orderedAt;
        this.firedAt = firedAt;
        this.doneAt = doneAt;
    }

    public static String idFor(int orderId, Course course) {
        return orderId + "-" + course.name();
    }

    /** Ny instans med status LAGA och firedAt = time. */
    public Ticket fired(long time) {
        return new Ticket(id, orderId, table, course, dishes, TicketState.LAGA, orderedAt, time, null);
    }

    /** Ny instans med status KLAR och doneAt = time. */
    public Ticket completed(long time) {
        return new Ticket(id, orderId, table, course, dishes, TicketState.KLAR, orderedAt, firedAt, time);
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Ticket)) return false;
        Ticket t = (Ticket) o;
        return orderId == t.orderId && table == t.table && orderedAt == t.orderedAt
                && id.equals(t.id) && course == t.course && state == t.state
                && dishes.equals(t.dishes)
                && Objects.equals(firedAt, t.firedAt) && Objects.equals(doneAt, t.doneAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, state, firedAt, doneAt);
    }
}
