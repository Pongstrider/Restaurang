package se.antonsskafferi.koksvy.schedule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import se.antonsskafferi.koksvy.model.Cooldown;
import se.antonsskafferi.koksvy.model.Course;
import se.antonsskafferi.koksvy.model.Dish;
import se.antonsskafferi.koksvy.model.Order;
import se.antonsskafferi.koksvy.model.Ticket;
import se.antonsskafferi.koksvy.model.TicketState;

/**
 * Kölogiken för köket: rättgångsordning per bord + nedkylning + prioritetskö
 * (EDF med åldrande, FIFO vid lika). Ren Java utan Android, så att den går att testa.
 *
 * Flöde för ett bord:
 * <pre>
 *   KOMMANDE --(föregående klar)--> VANTAR --(releaseAt passerad)--> LAGA --(svep)--> KLAR
 * </pre>
 * Ett bord har högst en lapp som är LAGA eller VANTAR åt gången, eftersom rättgångarna kommer
 * strikt i ordning. Det hindrar ett bord från att ta över köket.
 *
 * Ordningen i aktiva kön:
 * <ol>
 *   <li>Rättgångar som släppts från "Väntar" (eller med "Skicka nu") läggs allra överst och blir
 *       låsta (regel 1).</li>
 *   <li>De första N korten är låsta ({@link ScheduleConfig#getPinnedCount()}) – de lagas redan
 *       och flyttas inte. Schemaläggaren kommer ihåg deras id:n.</li>
 *   <li>Resten sorteras med {@link TicketPriorityComparator}.</li>
 * </ol>
 * Flyttar kocken ett kort ({@link #moveTicket(String, int)}) blir hela den nya ordningen låst.
 *
 * Alla tider är absoluta tidsstämplar och kommer från den injicerade {@link KitchenClock}.
 * {@link #tick()} förutsätter inte att den anropas varje sekund – den räknar ikapp utifrån
 * tidsstämplarna. Inte trådsäker: anropa allt från samma tråd (huvudtråden i appen).
 */
public final class CourseScheduler {

    private final KitchenClock clock;
    private final ScheduleConfig config;
    private final TicketPriorityComparator comparator;

    /** Alla lappar, i den ordning de skapades. */
    private final List<Ticket> tickets = new ArrayList<>();
    /** Id:n för de låsta korten överst i aktiva kön, i visningsordning. */
    private final List<String> pinned = new ArrayList<>();

    public CourseScheduler(KitchenClock clock, ScheduleConfig config) {
        this.clock = clock;
        this.config = config;
        this.comparator = new TicketPriorityComparator(config);
    }

    public ScheduleConfig getConfig() {
        return config;
    }

    public KitchenClock getClock() {
        return clock;
    }

    // ---------------------------------------------------------------- Ändringar

    /**
     * Delar upp en beställning i en lapp per rättgång. Den första rättgången bordet faktiskt
     * beställt blir LAGA med firedAt = orderedAt, övriga KOMMANDE. Ingen nedkylning före första
     * rättgången. Returnerar false om beställningen redan finns eller saknar rätter.
     */
    public boolean addOrder(Order order) {
        if (order.getCourses().isEmpty()) return false;
        for (Ticket t : tickets) {
            if (t.getOrderId() == order.getOrderId()) return false;
        }
        boolean first = true;
        for (Course course : order.getCourses()) {
            List<Dish> dishes = order.getDishesByCourse().get(course);
            tickets.add(new Ticket(Ticket.idFor(order.getOrderId(), course), order.getOrderId(),
                    order.getTable(), course, dishes,
                    first ? TicketState.LAGA : TicketState.KOMMANDE, order.getOrderedAt(),
                    first ? Long.valueOf(order.getOrderedAt()) : null, null));
            first = false;
        }
        afterChange();
        return true;
    }

    /**
     * Lägger till EN rättgång i en befintlig (eller ny) beställningsgrupp, t.ex. när servitören
     * skickar varmrätten i en egen beställning efter förrätten. Rättgången blir:
     * <ul>
     *   <li>LAGA direkt om gruppen inte har något i kön och ingen rättgång är klar än;</li>
     *   <li>VANTAR med nedkylning från föregående rättgångs doneAt om en rättgång redan är klar;</li>
     *   <li>KOMMANDE om en annan rättgång redan är LAGA eller VANTAR.</li>
     * </ul>
     * Kommer en tidigare rättgång (t.ex. förrätt) efter en senare som redan står i kön, får den
     * senare vänta (KOMMANDE) så att rättgångsordningen hålls.
     *
     * @return false om rättgången redan finns i gruppen eller saknar rätter.
     */
    public boolean addCourse(int orderId, int table, Course course, List<Dish> dishes, long orderedAt) {
        if (dishes == null || dishes.isEmpty()) return false;
        String id = Ticket.idFor(orderId, course);
        if (indexOf(id) >= 0) return false;

        for (int i = 0; i < tickets.size(); i++) {
            Ticket t = tickets.get(i);
            if (t.getOrderId() == orderId && t.getCourse().ordinal() > course.ordinal()
                    && (t.getState() == TicketState.LAGA || t.getState() == TicketState.VANTAR)) {
                tickets.set(i, t.coming());
                pinned.remove(t.getId());
            }
        }
        tickets.add(new Ticket(id, orderId, table, course, dishes, TicketState.KOMMANDE,
                orderedAt, null, null));
        if (!hasActiveOrWaiting(orderId)) startNextCourse(orderId);
        afterChange();
        return true;
    }

    /** Startar gruppens närmaste KOMMANDE-rättgång: LAGA om inget är klart, annars nedkylning. */
    private void startNextCourse(int orderId) {
        int nextIndex = nextComingIndex(orderId);
        if (nextIndex < 0) return;
        Ticket next = tickets.get(nextIndex);

        Ticket previous = null;
        for (Ticket t : tickets) {
            if (t.getOrderId() == orderId && t.getState() == TicketState.KLAR && t.getDoneAt() != null
                    && (previous == null || t.getDoneAt() > previous.getDoneAt())) {
                previous = t;
            }
        }
        if (previous == null) {
            tickets.set(nextIndex, next.fired(next.getOrderedAt()));
            return;
        }
        int interval = config.intervalMinutes(previous.getCourse(), next.getCourse());
        int prep = config.prepMinutes(next.getCourse(), next.getDishes());
        Cooldown cooldown = new Cooldown(previous.getCourse(), interval, prep);
        long releaseAt = TimeAndDate.plusMinutes(previous.getDoneAt(), cooldown.getCooldownMinutes());
        Ticket waiting = next.waiting(releaseAt, cooldown);
        if (cooldown.getCooldownMinutes() == 0) {
            tickets.set(nextIndex, waiting.fired(Math.max(previous.getDoneAt(), next.getOrderedAt())));
            pinned.add(0, next.getId());
        } else {
            // Har releaseAt redan passerat släpps den vid nästa tick(), överst i kön.
            tickets.set(nextIndex, waiting);
        }
    }

    /** Kocken har svept lappen. Se {@link #markDone(String, long)}. */
    public boolean markDone(String ticketId) {
        return markDone(ticketId, clock.now());
    }

    /**
     * Sätter en LAGA-lapp till KLAR med doneAt och startar nedkylningen för bordets nästa
     * rättgång: releaseAt = doneAt + max(0, avstånd(föregående → nästa) − tillagningstid(nästa)).
     * Servitörens app är inte tillgänglig, så doneAt används som ungefärlig serveringstid.
     * Är nedkylningen 0 går nästa rättgång direkt till LAGA och läggs överst.
     *
     * Tiden kan anges uttryckligen för att läsa in historik (mockdata eller en framtida backend).
     *
     * @return false om lappen inte finns eller inte är LAGA (t.ex. dubbelsvep) – då ändras inget.
     */
    public boolean markDone(String ticketId, long doneAt) {
        int index = indexOf(ticketId);
        if (index < 0) return false;
        Ticket ticket = tickets.get(index);
        if (ticket.getState() != TicketState.LAGA) return false;

        tickets.set(index, ticket.completed(doneAt));
        pinned.remove(ticketId);

        int nextIndex = nextComingIndex(ticket.getOrderId());
        if (nextIndex >= 0 && !hasActiveOrWaiting(ticket.getOrderId())) {
            Ticket next = tickets.get(nextIndex);
            int interval = config.intervalMinutes(ticket.getCourse(), next.getCourse());
            int prep = config.prepMinutes(next.getCourse(), next.getDishes());
            Cooldown cooldown = new Cooldown(ticket.getCourse(), interval, prep);
            long releaseAt = TimeAndDate.plusMinutes(doneAt, cooldown.getCooldownMinutes());

            Ticket waiting = next.waiting(releaseAt, cooldown);
            if (cooldown.getCooldownMinutes() == 0) {
                // Ingen nedkylning: direkt till LAGA, allra överst (regel 1).
                tickets.set(nextIndex, waiting.fired(doneAt));
                pinned.add(0, next.getId());
            } else {
                tickets.set(nextIndex, waiting);
            }
        }
        afterChange();
        return true;
    }

    /**
     * Lappen är klar enligt backend (doneAt från servern). Är den KOMMANDE/VANTAR lokalt (klar på
     * en annan enhet) hoppar den direkt till klar; i övrigt som {@link #markDone(String, long)}.
     *
     * @return false om lappen inte finns eller redan är KLAR.
     */
    public boolean applyDone(String ticketId, long doneAt) {
        int index = indexOf(ticketId);
        if (index < 0) return false;
        Ticket t = tickets.get(index);
        if (t.getState() == TicketState.KLAR) return false;
        if (t.getState() != TicketState.LAGA) {
            tickets.set(index, t.fired(doneAt)); // markDone sätter KLAR direkt efter
        }
        return markDone(ticketId, doneAt);
    }

    /**
     * Ångrar ett svep: KLAR -> LAGA, allra överst. Bordets nästa rättgång som startades av svepet
     * (VANTAR, eller LAGA vid 0 min nedkylning) går tillbaka till KOMMANDE.
     *
     * @return false om lappen inte finns eller inte är KLAR.
     */
    public boolean reopen(String ticketId) {
        int index = indexOf(ticketId);
        if (index < 0) return false;
        Ticket ticket = tickets.get(index);
        if (ticket.getState() != TicketState.KLAR) return false;

        for (int i = 0; i < tickets.size(); i++) {
            Ticket next = tickets.get(i);
            if (next.getOrderId() == ticket.getOrderId() && next.getCooldown() != null
                    && next.getCooldown().getAfter() == ticket.getCourse()
                    && (next.getState() == TicketState.VANTAR || next.getState() == TicketState.LAGA)) {
                tickets.set(i, next.coming());
                pinned.remove(next.getId());
            }
        }
        tickets.set(index, ticket.reopened());
        pinned.remove(ticketId);
        pinned.add(0, ticketId);
        afterChange();
        return true;
    }

    /** Anropas varje sekund. Se {@link #tick(long)}. */
    public boolean tick() {
        return tick(clock.now());
    }

    /**
     * Släpper varje VANTAR-lapp som inte är pausad och vars releaseAt &lt;= now: den blir LAGA
     * med firedAt = releaseAt (inte now, så att ett sent tick eller en återupptagning inte
     * straffar den) och läggs allra överst i aktiva kön (regel 1). Släpps flera samtidigt hamnar
     * den med tidigast releaseAt först. Räknar ikapp utifrån tidsstämplarna, så det gör inget
     * om tick uteblivit en stund.
     *
     * @return true om något ändrades.
     */
    public boolean tick(long now) {
        List<Ticket> released = new ArrayList<>();
        for (Ticket t : tickets) {
            if (t.getState() == TicketState.VANTAR && !t.isHeld()
                    && t.getReleaseAt() != null && t.getReleaseAt() <= now) {
                released.add(t);
            }
        }
        if (released.isEmpty()) return false;

        Collections.sort(released, RELEASE_ORDER);
        List<String> ids = new ArrayList<>(released.size());
        for (Ticket t : released) {
            tickets.set(indexOf(t.getId()), t.fired(t.getReleaseAt()));
            ids.add(t.getId());
        }
        pinned.addAll(0, ids);
        afterChange();
        return true;
    }

    /** "Skicka nu": VANTAR -> LAGA direkt med firedAt = nu, allra överst. Annars ignoreras. */
    public boolean fireNow(String ticketId) {
        int index = indexOf(ticketId);
        if (index < 0) return false;
        Ticket t = tickets.get(index);
        if (t.getState() != TicketState.VANTAR) return false;
        tickets.set(index, t.fired(clock.now()));
        pinned.add(0, ticketId);
        afterChange();
        return true;
    }

    /** "Fördröj 5 min": releaseAt = max(releaseAt, nu) + fördröjsteg. Bara på VANTAR. */
    public boolean delay(String ticketId) {
        int index = indexOf(ticketId);
        if (index < 0) return false;
        Ticket t = tickets.get(index);
        if (t.getState() != TicketState.VANTAR) return false;
        long base = Math.max(t.getReleaseAt() != null ? t.getReleaseAt() : 0L, clock.now());
        tickets.set(index, t.withReleaseAt(base + config.getDelayStepMillis()));
        afterChange();
        return true;
    }

    /**
     * "Pausa / Återuppta". En pausad VANTAR-lapp släpps aldrig automatiskt; när den återupptas
     * släpps den vid nästa {@link #tick()} om releaseAt har passerat.
     */
    public boolean setHeld(String ticketId, boolean held) {
        int index = indexOf(ticketId);
        if (index < 0) return false;
        Ticket t = tickets.get(index);
        if (t.getState() != TicketState.VANTAR || t.isHeld() == held) return false;
        tickets.set(index, t.withHeld(held));
        afterChange();
        return true;
    }

    /**
     * Kocken har hållit in ett kort i "Alla" och dragit det till en ny plats.
     *
     * Hela den nya ordningen i aktiva kön sparas som listan med låsta id:n (samma lista som
     * håller de låsta korten överst). Det betyder att:
     * <ul>
     *   <li>de flyttade korten inte sorteras om efter prioritet – kockens ordning gäller;</li>
     *   <li>en rättgång som släpps från "Väntar" eller med "Skicka nu" ändå läggs allra först
     *       (regel 1);</li>
     *   <li>nya beställningar hamnar under de låsta korten, i prioritetsordning sinsemellan, som
     *       vanligt – efter en flytt alltså sist;</li>
     *   <li>ett kort som sveps bort tas bort ur listan och resten behåller sin ordning.</li>
     * </ul>
     *
     * @param toIndex önskad plats i aktiva kön; begränsas till 0..storlek−1.
     * @return false om lappen inte finns eller inte är LAGA – då ändras inget.
     */
    public boolean moveTicket(String ticketId, int toIndex) {
        Ticket ticket = find(ticketId);
        if (ticket == null || ticket.getState() != TicketState.LAGA) return false;

        List<Ticket> queue = getActiveQueue();
        int from = -1;
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).getId().equals(ticketId)) {
                from = i;
                break;
            }
        }
        if (from < 0) return false;

        int to = Math.max(0, Math.min(queue.size() - 1, toIndex));
        queue.add(to, queue.remove(from));

        pinned.clear();
        for (Ticket t : queue) pinned.add(t.getId());
        afterChange();
        return true;
    }

    /**
     * Tar bort beställningens KOMMANDE-, VANTAR- och LAGA-lappar. KLAR-lapparna behålls som
     * historik. Inget UI än – finns för en framtida backend och för testerna.
     */
    public boolean cancelOrder(int orderId) {
        boolean changed = false;
        Iterator<Ticket> it = tickets.iterator();
        while (it.hasNext()) {
            Ticket t = it.next();
            if (t.getOrderId() == orderId && t.getState() != TicketState.KLAR) {
                it.remove();
                pinned.remove(t.getId());
                changed = true;
            }
        }
        if (changed) afterChange();
        return changed;
    }

    // ---------------------------------------------------------------- Läsning

    /** Alla lappar (alla statusar), i den ordning de skapades. */
    public List<Ticket> getTickets() {
        return Collections.unmodifiableList(new ArrayList<>(tickets));
    }

    /** Lappen med givet id, eller null. */
    public Ticket find(String ticketId) {
        int index = indexOf(ticketId);
        return index < 0 ? null : tickets.get(index);
    }

    /** LAGA-lapparna i köordning: låsta kort överst, resten efter prioritet. */
    public List<Ticket> getActiveQueue() {
        List<Ticket> result = new ArrayList<>();
        for (String id : pinned) {
            Ticket t = find(id);
            if (t != null && t.getState() == TicketState.LAGA) result.add(t);
        }
        List<Ticket> rest = unpinnedActive();
        Collections.sort(rest, comparator);
        result.addAll(rest);
        return result;
    }

    /** VANTAR-lappar (nedkylning) sorterade på releaseAt. KOMMANDE-lappar ingår inte. */
    public List<Ticket> getWaitingQueue() {
        List<Ticket> waiting = new ArrayList<>();
        for (Ticket t : tickets) {
            if (t.getState() == TicketState.VANTAR) waiting.add(t);
        }
        Collections.sort(waiting, RELEASE_ORDER);
        return waiting;
    }

    // ---------------------------------------------------------------- Intern logik

    private static final Comparator<Ticket> RELEASE_ORDER = (a, b) -> {
        int c = Long.compare(releaseAtOrMax(a), releaseAtOrMax(b));
        return c != 0 ? c : a.getId().compareTo(b.getId());
    };

    private static long releaseAtOrMax(Ticket t) {
        return t.getReleaseAt() == null ? Long.MAX_VALUE : t.getReleaseAt();
    }

    private void afterChange() {
        refillPinned();
        checkOneActivePerOrder();
    }

    /**
     * Rensar bort låsta id:n som inte längre är LAGA och fyller på upp till N låsta kort med
     * nästa kort i prioritetsordning. Kort som släppts från "Väntar" kan göra listan längre än N;
     * de är också låsta tills kocken sveper bort dem.
     */
    private void refillPinned() {
        Iterator<String> it = pinned.iterator();
        while (it.hasNext()) {
            Ticket t = find(it.next());
            if (t == null || t.getState() != TicketState.LAGA) it.remove();
        }
        while (pinned.size() < config.getPinnedCount()) {
            List<Ticket> rest = unpinnedActive();
            if (rest.isEmpty()) break;
            pinned.add(Collections.min(rest, comparator).getId());
        }
    }

    private List<Ticket> unpinnedActive() {
        List<Ticket> rest = new ArrayList<>();
        for (Ticket t : tickets) {
            if (t.getState() == TicketState.LAGA && !pinned.contains(t.getId())) rest.add(t);
        }
        return rest;
    }

    /** Rättvisa: högst en LAGA- eller VANTAR-lapp per beställning. Fel = programmeringsfel. */
    private void checkOneActivePerOrder() {
        Map<Integer, Integer> count = new HashMap<>();
        for (Ticket t : tickets) {
            if (t.getState() == TicketState.LAGA || t.getState() == TicketState.VANTAR) {
                Integer n = count.get(t.getOrderId());
                int next = n == null ? 1 : n + 1;
                if (next > 1) {
                    throw new IllegalStateException("Beställning #" + t.getOrderId()
                            + " har mer än en aktiv eller väntande rättgång");
                }
                count.put(t.getOrderId(), next);
            }
        }
    }

    private boolean hasActiveOrWaiting(int orderId) {
        for (Ticket t : tickets) {
            if (t.getOrderId() == orderId
                    && (t.getState() == TicketState.LAGA || t.getState() == TicketState.VANTAR)) {
                return true;
            }
        }
        return false;
    }

    /** Index för beställningens närmaste KOMMANDE-rättgång (lägst ordinal), eller -1. */
    private int nextComingIndex(int orderId) {
        int best = -1;
        for (int i = 0; i < tickets.size(); i++) {
            Ticket t = tickets.get(i);
            if (t.getOrderId() == orderId && t.getState() == TicketState.KOMMANDE
                    && (best < 0 || t.getCourse().ordinal() < tickets.get(best).getCourse().ordinal())) {
                best = i;
            }
        }
        return best;
    }

    private int indexOf(String id) {
        for (int i = 0; i < tickets.size(); i++) {
            if (tickets.get(i).getId().equals(id)) return i;
        }
        return -1;
    }
}
