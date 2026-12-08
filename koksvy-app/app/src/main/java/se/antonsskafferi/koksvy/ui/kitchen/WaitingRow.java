package se.antonsskafferi.koksvy.ui.kitchen;

import androidx.annotation.Nullable;

import java.util.Objects;

import se.antonsskafferi.koksvy.model.Cooldown;
import se.antonsskafferi.koksvy.model.Course;

/** En rad i bottenarket "Väntande rätter": en VANTAR-lapp (nedkylning pågår till releaseAt). */
public final class WaitingRow {

    public final String ticketId;
    public final int table;
    public final Course course;
    /** När lappen släpps (epoch ms). */
    public final long releaseAt;
    /** När nedkylningen började (föregående rättgång klar), för förloppsstapeln. */
    public final long startAt;
    /** Tid kvar till releaseAt (ms, aldrig negativ). */
    public final long remainingMs;
    public final boolean held;
    @Nullable public final Cooldown cooldown;

    public WaitingRow(String ticketId, int table, Course course, long releaseAt, long startAt,
                      long remainingMs, boolean held, @Nullable Cooldown cooldown) {
        this.ticketId = ticketId;
        this.table = table;
        this.course = course;
        this.releaseAt = releaseAt;
        this.startAt = startAt;
        this.remainingMs = Math.max(0, remainingMs);
        this.held = held;
        this.cooldown = cooldown;
    }

    /** Andel av nedkylningen som har gått, 0..1. */
    public float progress() {
        long total = releaseAt - startAt;
        if (total <= 0) return 1f;
        float p = 1f - (float) remainingMs / total;
        return Math.max(0f, Math.min(1f, p));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WaitingRow)) return false;
        WaitingRow r = (WaitingRow) o;
        return table == r.table && releaseAt == r.releaseAt && startAt == r.startAt
                && remainingMs == r.remainingMs && held == r.held
                && ticketId.equals(r.ticketId) && course == r.course
                && Objects.equals(cooldown, r.cooldown);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ticketId, releaseAt, remainingMs, held);
    }
}
