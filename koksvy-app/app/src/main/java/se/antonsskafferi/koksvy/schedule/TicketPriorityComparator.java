package se.antonsskafferi.koksvy.schedule;

import java.util.Comparator;

import se.antonsskafferi.koksvy.model.Ticket;

/**
 * Ordningen i aktiva kön (för de kort som inte är låsta): EDF med åldrande, FIFO vid lika.
 *
 * För varje LAGA-lapp:
 * <pre>
 *   S        = firedAt                (planerad start)
 *   W        = maxväntetid(rättgång)
 *   deadline = S + W                  (EDF)
 *   väntat   = nu − S
 *   nyckel   = deadline − a × väntat  (lägst först)
 * </pre>
 * Insatt: nyckel = S + W − a × (nu − S) = S × (1 + a) + W − a × nu.
 * Termen −a × nu är densamma för alla lappar vid en given tidpunkt, så den påverkar aldrig
 * ordningen. Vi jämför därför den likvärdiga statiska nyckeln {@code S × (1 + a) + W}:
 * ordningen ändras inte över tid och korten hoppar inte runt medan kocken tittar.
 * Åldrandet (faktorn 1 + a på S) gör att en äldre lapp slår en nyare med kortare W,
 * så ingenting väntar för evigt.
 *
 * Vid lika: orderedAt stigande (FIFO på beställningen), sedan bord, sedan id.
 */
public final class TicketPriorityComparator implements Comparator<Ticket> {

    private final ScheduleConfig config;

    public TicketPriorityComparator(ScheduleConfig config) {
        this.config = config;
    }

    /** Den statiska prioritetsnyckeln S × (1 + a) + W (ms). Lägst först. */
    public double staticKey(Ticket t) {
        long s = t.getFiredAt() != null ? t.getFiredAt() : t.getOrderedAt();
        long w = config.maxWaitMillis(t.getCourse());
        return s * (1.0 + config.getAgingFactor()) + w;
    }

    @Override
    public int compare(Ticket a, Ticket b) {
        int c = Double.compare(staticKey(a), staticKey(b));
        if (c != 0) return c;
        c = Long.compare(a.getOrderedAt(), b.getOrderedAt());
        if (c != 0) return c;
        c = Integer.compare(a.getTable(), b.getTable());
        if (c != 0) return c;
        return a.getId().compareTo(b.getId());
    }
}
