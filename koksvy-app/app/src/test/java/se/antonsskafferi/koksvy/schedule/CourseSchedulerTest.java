package se.antonsskafferi.koksvy.schedule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static se.antonsskafferi.koksvy.schedule.FakeKitchenClock.at;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import se.antonsskafferi.koksvy.model.Cooldown;
import se.antonsskafferi.koksvy.model.Course;
import se.antonsskafferi.koksvy.model.Dish;
import se.antonsskafferi.koksvy.model.Order;
import se.antonsskafferi.koksvy.model.Ticket;
import se.antonsskafferi.koksvy.model.TicketState;

public class CourseSchedulerTest {

    private static final long MIN = 60_000L;

    private FakeKitchenClock clock;
    private CourseScheduler scheduler;

    @Before
    public void setUp() {
        clock = new FakeKitchenClock(at(11, 0));
        scheduler = new CourseScheduler(clock, ScheduleConfig.defaults());
    }

    // ---------------------------------------------------------------- 1–4: nedkylning

    /** 1. Förrätten klar 12:00, avstånd 25, huvudrättens tillagning 15 -> släpps 12:10. */
    @Test
    public void exampleAt1200_mainCourseReleasedAt1210() {
        scheduler.addOrder(order(1, 4, at(11, 40))
                .with(Course.FORRATT, "Svampsoppa")
                .with(Course.HUVUDRATT, "Svamprisotto") // inte i listan -> standard 15
                .build());

        clock.set(at(12, 0));
        assertTrue(scheduler.markDone(id(1, Course.FORRATT)));

        Ticket main = ticket(1, Course.HUVUDRATT);
        assertEquals(TicketState.VANTAR, main.getState());
        assertEquals(Long.valueOf(at(12, 10)), main.getReleaseAt());
        assertEquals(new Cooldown(Course.FORRATT, 25, 15), main.getCooldown());
        assertEquals(10, main.getCooldown().getCooldownMinutes());

        clock.set(at(12, 9, 59));
        assertFalse(scheduler.tick());
        assertEquals(TicketState.VANTAR, ticket(1, Course.HUVUDRATT).getState());

        clock.set(at(12, 10));
        assertTrue(scheduler.tick());
        main = ticket(1, Course.HUVUDRATT);
        assertEquals(TicketState.LAGA, main.getState());
        assertEquals(Long.valueOf(at(12, 10)), main.getFiredAt());
    }

    /** 2. Längsta rätten avgör: 12 och 18 min -> 25 − 18 = 7 min. */
    @Test
    public void longestDishDecidesPrepTime() {
        scheduler.addOrder(order(1, 4, at(11, 40))
                .with(Course.FORRATT, "Svampsoppa")
                .with(Course.HUVUDRATT, "Bakad röding", "Oxfilé med rödvinssås")
                .build());
        clock.set(at(12, 0));
        scheduler.markDone(id(1, Course.FORRATT));

        Ticket main = ticket(1, Course.HUVUDRATT);
        assertEquals(18, main.getCooldown().getPrepMinutes());
        assertEquals(7, main.getCooldown().getCooldownMinutes());
        assertEquals(Long.valueOf(at(12, 7)), main.getReleaseAt());
    }

    /** Antalet portioner påverkar inte tiden, och okänd rätt använder rättgångens standard. */
    @Test
    public void prepTimeIgnoresQuantityAndFallsBackToCourseDefault() {
        ScheduleConfig config = ScheduleConfig.defaults();
        List<Dish> dishes = new ArrayList<>();
        dishes.add(Dish.of(6, "Bakad röding"));
        assertEquals(12, config.prepMinutes(Course.HUVUDRATT, dishes));
        dishes.add(Dish.of(1, "Okänd rätt"));
        assertEquals(15, config.prepMinutes(Course.HUVUDRATT, dishes));
        assertEquals(6, config.prepMinutes(Course.EFTERRATT, listOf(Dish.of(1, "Okänd dessert"))));
    }

    /** 3. Tillagning 30 > avstånd 25 -> ingen nedkylning, direkt LAGA överst. */
    @Test
    public void negativeCooldownFiresImmediatelyOnTop() {
        scheduler = new CourseScheduler(clock, ScheduleConfig.builder().dishPrep("Långkok", 30).build());
        scheduler.addOrder(order(1, 1, at(11, 0)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(2, 2, at(11, 1)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(3, 3, at(11, 30))
                .with(Course.FORRATT, "Svampsoppa")
                .with(Course.HUVUDRATT, "Långkok")
                .build());

        clock.set(at(12, 0));
        scheduler.markDone(id(3, Course.FORRATT));

        Ticket main = ticket(3, Course.HUVUDRATT);
        assertEquals(TicketState.LAGA, main.getState());
        assertEquals(Long.valueOf(at(12, 0)), main.getFiredAt());
        assertEquals(0, main.getCooldown().getCooldownMinutes());
        assertEquals(id(3, Course.HUVUDRATT), scheduler.getActiveQueue().get(0).getId());
    }

    /** 4. Ingen förrätt: huvudrätten är LAGA direkt, efterrätten KOMMANDE. */
    @Test
    public void orderWithoutStarterStartsWithMainCourse() {
        scheduler.addOrder(order(1, 6, at(11, 0))
                .with(Course.HUVUDRATT, "Svamprisotto")
                .with(Course.EFTERRATT, "Chokladmousse")
                .build());

        Ticket main = ticket(1, Course.HUVUDRATT);
        assertEquals(TicketState.LAGA, main.getState());
        assertEquals(Long.valueOf(at(11, 0)), main.getFiredAt());
        assertNull(main.getCooldown());
        assertEquals(TicketState.KOMMANDE, ticket(1, Course.EFTERRATT).getState());
    }

    /** Förrätt -> efterrätt utan huvudrätt använder avståndet 25. */
    @Test
    public void starterToDessertUsesItsOwnInterval() {
        scheduler.addOrder(order(1, 6, at(11, 0))
                .with(Course.FORRATT, "Svampsoppa")
                .with(Course.EFTERRATT, "Chokladmousse")
                .build());
        clock.set(at(12, 0));
        scheduler.markDone(id(1, Course.FORRATT));
        assertEquals(Long.valueOf(at(12, 22)), ticket(1, Course.EFTERRATT).getReleaseAt()); // 25 − 3
    }

    // ---------------------------------------------------------------- 5–6: prioritet

    /** 5. FIFO vid lika S och W: tidigast orderedAt först. */
    @Test
    public void fifoOnEqualKey() {
        TicketPriorityComparator cmp = new TicketPriorityComparator(ScheduleConfig.defaults());
        Ticket late = laga("10-HUVUDRATT", 10, 1, Course.HUVUDRATT, at(11, 30), at(12, 0));
        Ticket early = laga("11-HUVUDRATT", 11, 9, Course.HUVUDRATT, at(11, 20), at(12, 0));
        assertTrue(cmp.compare(early, late) < 0);

        // Via schemaläggaren (utan låsta kort): samma orderedAt -> lägst bord först.
        scheduler = new CourseScheduler(clock, ScheduleConfig.builder().pinnedCount(0).build());
        scheduler.addOrder(order(1, 9, at(12, 0)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(2, 3, at(12, 0)).with(Course.FORRATT, "Svampsoppa").build());
        assertEquals(3, scheduler.getActiveQueue().get(0).getTable());
    }

    /** 6. Åldrande: A (huvudrätt, W 15, S 12:00) slår B (förrätt, W 10, S 12:04) när a = 1. */
    @Test
    public void agingBeatsShortDeadline() {
        Ticket a = laga("A", 1, 1, Course.HUVUDRATT, at(12, 0), at(12, 0));
        Ticket b = laga("B", 2, 2, Course.FORRATT, at(12, 4), at(12, 4));

        TicketPriorityComparator withAging = new TicketPriorityComparator(ScheduleConfig.defaults());
        assertTrue(withAging.compare(a, b) < 0);
        // Nyckel S × 2 + W: 24:00 + 15 min mot 24:08 + 10 min.
        assertEquals(3 * MIN, withAging.staticKey(b) - withAging.staticKey(a), 0.0);

        TicketPriorityComparator noAging =
                new TicketPriorityComparator(ScheduleConfig.builder().agingFactor(0).build());
        assertTrue(noAging.compare(b, a) < 0);

        // Samma sak genom schemaläggaren, utan låsta kort.
        scheduler = new CourseScheduler(clock, ScheduleConfig.builder().pinnedCount(0).build());
        scheduler.addOrder(order(2, 2, at(12, 4)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(1, 1, at(12, 0)).with(Course.HUVUDRATT, "Svamprisotto").build());
        assertEquals(1, scheduler.getActiveQueue().get(0).getOrderId());

        scheduler = new CourseScheduler(clock, ScheduleConfig.builder().pinnedCount(0).agingFactor(0).build());
        scheduler.addOrder(order(2, 2, at(12, 4)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(1, 1, at(12, 0)).with(Course.HUVUDRATT, "Svamprisotto").build());
        assertEquals(2, scheduler.getActiveQueue().get(0).getOrderId());
    }

    // ---------------------------------------------------------------- 7: rättvisa

    /** 7. Efter valfri följd av operationer har ingen beställning mer än en LAGA/VANTAR-lapp. */
    @Test
    public void atMostOneActiveOrWaitingTicketPerOrder() {
        Random random = new Random(42);
        String[] mains = {"Bakad röding", "Oxfilé med rödvinssås", "Hjortytterfilé", "Svamprisotto"};
        int nextOrderId = 1;
        clock.set(at(17, 0));

        for (int step = 0; step < 3000; step++) {
            int op = random.nextInt(10);
            if (op < 2) {
                OrderBuilder b = order(nextOrderId++, 1 + random.nextInt(12), clock.now());
                if (random.nextBoolean()) b.with(Course.FORRATT, "Svampsoppa");
                if (random.nextBoolean()) b.with(Course.HUVUDRATT, mains[random.nextInt(mains.length)]);
                if (random.nextBoolean()) b.with(Course.EFTERRATT, "Chokladmousse");
                scheduler.addOrder(b.build());
            } else if (op < 5) {
                List<Ticket> active = scheduler.getActiveQueue();
                if (!active.isEmpty()) {
                    scheduler.markDone(active.get(random.nextInt(active.size())).getId());
                }
            } else if (op < 8) {
                clock.advanceMinutes(random.nextInt(4));
                scheduler.tick();
            } else {
                Ticket any = randomTicket(random);
                if (any != null) {
                    switch (random.nextInt(5)) {
                        case 0: scheduler.fireNow(any.getId()); break;
                        case 1: scheduler.delay(any.getId()); break;
                        case 2: scheduler.setHeld(any.getId(), random.nextBoolean()); break;
                        case 3: scheduler.markDone(any.getId()); break;
                        default: if (random.nextInt(10) == 0) scheduler.cancelOrder(any.getOrderId());
                    }
                }
            }
            assertOneActivePerOrder();
            assertActiveQueueIsExactlyLaga();
        }
    }

    // ---------------------------------------------------------------- 8–9: låsta kort och regel 1

    /** 8. Med 2 låsta kort hamnar en ny beställning med bäst prioritet på plats 3. */
    @Test
    public void newOrderGoesBelowPinnedCards() {
        scheduler.addOrder(order(1, 1, at(12, 5)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(2, 2, at(12, 6)).with(Course.FORRATT, "Svampsoppa").build());
        // Beställd tidigare (bättre nyckel) men kommer in sist.
        scheduler.addOrder(order(3, 3, at(12, 0)).with(Course.FORRATT, "Svampsoppa").build());

        List<Ticket> queue = scheduler.getActiveQueue();
        assertEquals(3, queue.size());
        assertEquals(1, queue.get(0).getOrderId());
        assertEquals(2, queue.get(1).getOrderId());
        assertEquals(3, queue.get(2).getOrderId());

        // När ett låst kort sveps bort flyttas nästa i prioritetsordning upp och blir låst.
        scheduler.addOrder(order(4, 4, at(12, 1)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.markDone(id(1, Course.FORRATT));
        queue = scheduler.getActiveQueue();
        assertEquals(2, queue.get(0).getOrderId());
        assertEquals(3, queue.get(1).getOrderId());
        assertEquals(4, queue.get(2).getOrderId());

        // Ännu en ny beställning med bättre nyckel går inte förbi det nya låsta kortet.
        scheduler.addOrder(order(5, 5, at(11, 0)).with(Course.FORRATT, "Svampsoppa").build());
        queue = scheduler.getActiveQueue();
        assertEquals(2, queue.get(0).getOrderId());
        assertEquals(3, queue.get(1).getOrderId());
        assertEquals(5, queue.get(2).getOrderId());
    }

    /** 9. En rättgång som släpps från Väntar hamnar på plats 1, före de låsta korten. */
    @Test
    public void releasedCourseGoesFirst() {
        scheduler.addOrder(order(1, 1, at(11, 50)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(2, 2, at(11, 51)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(3, 3, at(11, 40))
                .with(Course.FORRATT, "Svampsoppa").with(Course.HUVUDRATT, "Svamprisotto").build());
        scheduler.addOrder(order(4, 4, at(11, 41))
                .with(Course.FORRATT, "Svampsoppa").with(Course.HUVUDRATT, "Bakad röding").build());

        clock.set(at(12, 0));
        scheduler.markDone(id(3, Course.FORRATT)); // 25 − 15 = 10 -> 12:10
        clock.set(at(12, 1));
        scheduler.markDone(id(4, Course.FORRATT)); // 25 − 12 = 13 -> 12:14

        // Låsta kort just nu: 1 och 2.
        assertEquals(1, scheduler.getActiveQueue().get(0).getOrderId());
        assertEquals(2, scheduler.getActiveQueue().get(1).getOrderId());

        clock.set(at(12, 10));
        scheduler.tick();
        List<Ticket> queue = scheduler.getActiveQueue();
        assertEquals(id(3, Course.HUVUDRATT), queue.get(0).getId());
        assertEquals(1, queue.get(1).getOrderId());
        assertEquals(2, queue.get(2).getOrderId());
    }

    /** 9b. Två som släpps i samma tick ordnas efter releaseAt. */
    @Test
    public void releasedInSameTickOrderedByReleaseAt() {
        scheduler.addOrder(order(1, 1, at(11, 50)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(2, 2, at(11, 51)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(3, 3, at(11, 40))
                .with(Course.FORRATT, "Svampsoppa").with(Course.HUVUDRATT, "Bakad röding").build());
        scheduler.addOrder(order(4, 4, at(11, 41))
                .with(Course.FORRATT, "Svampsoppa").with(Course.HUVUDRATT, "Svamprisotto").build());

        clock.set(at(12, 0));
        scheduler.markDone(id(3, Course.FORRATT)); // 13 min -> 12:13
        scheduler.markDone(id(4, Course.FORRATT)); // 10 min -> 12:10

        // Sent tick: båda har passerat.
        clock.set(at(12, 30));
        scheduler.tick();
        List<Ticket> queue = scheduler.getActiveQueue();
        assertEquals(id(4, Course.HUVUDRATT), queue.get(0).getId());
        assertEquals(id(3, Course.HUVUDRATT), queue.get(1).getId());
        assertEquals(1, queue.get(2).getOrderId());
        assertEquals(2, queue.get(3).getOrderId());
        // firedAt = releaseAt, inte tiden för ticket (räknar ikapp).
        assertEquals(Long.valueOf(at(12, 10)), queue.get(0).getFiredAt());
        assertEquals(Long.valueOf(at(12, 13)), queue.get(1).getFiredAt());
    }

    // ---------------------------------------------------------------- 10–11: manuella kontroller

    /** 10. Pausad lapp släpps inte; efter Återuppta blir den LAGA vid nästa tick med firedAt = releaseAt. */
    @Test
    public void heldTicketIsNotReleasedUntilResumed() {
        startMainCourseCooldown(); // huvudrätten släpps 12:10
        String main = id(1, Course.HUVUDRATT);

        assertTrue(scheduler.setHeld(main, true));
        clock.set(at(12, 20));
        assertFalse(scheduler.tick());
        assertEquals(TicketState.VANTAR, scheduler.find(main).getState());
        assertTrue(scheduler.find(main).isHeld());

        assertTrue(scheduler.setHeld(main, false));
        assertEquals(TicketState.VANTAR, scheduler.find(main).getState());
        assertTrue(scheduler.tick());
        assertEquals(TicketState.LAGA, scheduler.find(main).getState());
        assertEquals(Long.valueOf(at(12, 10)), scheduler.find(main).getFiredAt());
        assertEquals(main, scheduler.getActiveQueue().get(0).getId());
    }

    /** 11a. Fördröj lägger 5 min på releaseAt (från nu om releaseAt redan passerat). */
    @Test
    public void delayAddsFiveMinutes() {
        startMainCourseCooldown();
        String main = id(1, Course.HUVUDRATT);

        assertTrue(scheduler.delay(main));
        assertEquals(Long.valueOf(at(12, 15)), scheduler.find(main).getReleaseAt());

        scheduler.setHeld(main, true);
        clock.set(at(12, 30));
        assertTrue(scheduler.delay(main));
        assertEquals(Long.valueOf(at(12, 35)), scheduler.find(main).getReleaseAt());
    }

    /** 11b. Skicka nu släpper direkt med firedAt = nu, på plats 1. */
    @Test
    public void fireNowReleasesImmediatelyOnTop() {
        scheduler.addOrder(order(5, 5, at(11, 50)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(6, 6, at(11, 51)).with(Course.FORRATT, "Svampsoppa").build());
        startMainCourseCooldown();
        String main = id(1, Course.HUVUDRATT);

        clock.set(at(12, 3));
        assertTrue(scheduler.fireNow(main));
        Ticket t = scheduler.find(main);
        assertEquals(TicketState.LAGA, t.getState());
        assertEquals(Long.valueOf(at(12, 3)), t.getFiredAt());
        assertEquals(main, scheduler.getActiveQueue().get(0).getId());
    }

    /** Kontroller på en lapp som redan släppts ignoreras. */
    @Test
    public void controlsOnReleasedTicketAreIgnored() {
        startMainCourseCooldown();
        String main = id(1, Course.HUVUDRATT);
        clock.set(at(12, 10));
        scheduler.tick();
        Ticket before = scheduler.find(main);

        assertFalse(scheduler.fireNow(main));
        assertFalse(scheduler.delay(main));
        assertFalse(scheduler.setHeld(main, true));
        assertEquals(before, scheduler.find(main));
    }

    /** Svep på en lapp som inte är LAGA (dubbelsvep, VANTAR, KOMMANDE) ignoreras. */
    @Test
    public void markDoneOnlyOnLaga() {
        scheduler.addOrder(order(1, 4, at(11, 40))
                .with(Course.FORRATT, "Svampsoppa")
                .with(Course.HUVUDRATT, "Svamprisotto")
                .with(Course.EFTERRATT, "Chokladmousse")
                .build());
        assertFalse(scheduler.markDone(id(1, Course.HUVUDRATT))); // KOMMANDE
        clock.set(at(12, 0));
        assertTrue(scheduler.markDone(id(1, Course.FORRATT)));
        assertFalse(scheduler.markDone(id(1, Course.FORRATT)));   // dubbelsvep
        assertFalse(scheduler.markDone(id(1, Course.HUVUDRATT))); // VANTAR
        assertFalse(scheduler.markDone("finns-inte"));
        assertEquals(TicketState.KOMMANDE, ticket(1, Course.EFTERRATT).getState());
    }

    // ---------------------------------------------------------------- 12: avbeställning

    /** 12. cancelOrder tar bort lappar som inte är klara och behåller KLAR. */
    @Test
    public void cancelOrderKeepsDoneTickets() {
        scheduler.addOrder(order(1, 4, at(11, 40))
                .with(Course.FORRATT, "Svampsoppa")
                .with(Course.HUVUDRATT, "Svamprisotto")
                .with(Course.EFTERRATT, "Chokladmousse")
                .build());
        scheduler.addOrder(order(2, 5, at(11, 45)).with(Course.FORRATT, "Svampsoppa").build());
        clock.set(at(12, 0));
        scheduler.markDone(id(1, Course.FORRATT)); // huvudrätten VANTAR

        assertTrue(scheduler.cancelOrder(1));

        assertEquals(TicketState.KLAR, ticket(1, Course.FORRATT).getState());
        assertNull(scheduler.find(id(1, Course.HUVUDRATT)));
        assertNull(scheduler.find(id(1, Course.EFTERRATT)));
        assertTrue(scheduler.getWaitingQueue().isEmpty());
        assertEquals(1, scheduler.getActiveQueue().size());
        assertEquals(2, scheduler.getActiveQueue().get(0).getOrderId());

        // Ingenting kvar att släppa, och en ny avbeställning ändrar inget.
        clock.set(at(13, 0));
        assertFalse(scheduler.tick());
        assertFalse(scheduler.cancelOrder(1));
    }

    /** Väntekön: bara VANTAR, sorterade på releaseAt. KOMMANDE ingår inte. */
    @Test
    public void waitingQueueOrder() {
        scheduler.addOrder(order(1, 1, at(11, 0))
                .with(Course.FORRATT, "Svampsoppa").with(Course.HUVUDRATT, "Bakad röding").build());
        scheduler.addOrder(order(2, 2, at(11, 1))
                .with(Course.FORRATT, "Svampsoppa").with(Course.HUVUDRATT, "Svamprisotto").build());
        scheduler.addOrder(order(3, 3, at(11, 2))
                .with(Course.FORRATT, "Svampsoppa").with(Course.HUVUDRATT, "Svamprisotto").build());
        clock.set(at(12, 0));
        scheduler.markDone(id(1, Course.FORRATT)); // 12:13
        scheduler.markDone(id(2, Course.FORRATT)); // 12:10

        List<Ticket> waiting = scheduler.getWaitingQueue();
        assertEquals(2, waiting.size());
        assertEquals(id(2, Course.HUVUDRATT), waiting.get(0).getId());
        assertEquals(id(1, Course.HUVUDRATT), waiting.get(1).getId());
        // Bord 3:s huvudrätt är fortfarande KOMMANDE men syns inte i väntekön.
        assertEquals(TicketState.KOMMANDE, ticket(3, Course.HUVUDRATT).getState());
        for (Ticket t : waiting) assertEquals(TicketState.VANTAR, t.getState());
    }

    // ---------------------------------------------------------------- 13: kocken flyttar kort

    /** 13a. Kortet på plats 3 flyttas till plats 1; aktiva kön får den nya ordningen. */
    @Test
    public void moveTicketFromThirdToFirst() {
        fourStarters();
        assertEquals(listOf(1, 2, 3, 4), orderIds(scheduler.getActiveQueue()));

        assertTrue(scheduler.moveTicket(id(3, Course.FORRATT), 0));
        assertEquals(listOf(3, 1, 2, 4), orderIds(scheduler.getActiveQueue()));

        // Plats utanför listan begränsas till sista platsen.
        assertTrue(scheduler.moveTicket(id(3, Course.FORRATT), 99));
        assertEquals(listOf(1, 2, 4, 3), orderIds(scheduler.getActiveQueue()));
    }

    /** 13b. En ny beställning efter en flytt ändrar inte de flyttade korten; den läggs sist. */
    @Test
    public void newOrderAfterMoveGoesLast() {
        fourStarters();
        scheduler.moveTicket(id(3, Course.FORRATT), 0);

        // Beställd tidigast av alla (bäst nyckel), men kocken har bestämt ordningen.
        scheduler.addOrder(order(5, 5, at(11, 0)).with(Course.FORRATT, "Svampsoppa").build());
        assertEquals(listOf(3, 1, 2, 4, 5), orderIds(scheduler.getActiveQueue()));
    }

    /** 13c. En rättgång som släpps från Väntar efter en flytt hamnar ändå först. */
    @Test
    public void releasedCourseAfterMoveStillGoesFirst() {
        startMainCourseCooldown(); // beställning 1: huvudrätten släpps 12:10
        scheduler.addOrder(order(2, 2, at(12, 1)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(3, 3, at(12, 2)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(4, 4, at(12, 3)).with(Course.FORRATT, "Svampsoppa").build());
        assertTrue(scheduler.moveTicket(id(4, Course.FORRATT), 0));
        assertEquals(listOf(4, 2, 3), orderIds(scheduler.getActiveQueue()));

        clock.set(at(12, 10));
        assertTrue(scheduler.tick());
        List<Ticket> queue = scheduler.getActiveQueue();
        assertEquals(id(1, Course.HUVUDRATT), queue.get(0).getId());
        assertEquals(listOf(1, 4, 2, 3), orderIds(queue));
    }

    /** 13d. moveTicket på en KLAR- eller VANTAR-lapp returnerar false och ändrar ingenting. */
    @Test
    public void moveTicketOnlyOnLaga() {
        startMainCourseCooldown(); // 1-FORRATT KLAR, 1-HUVUDRATT VANTAR
        scheduler.addOrder(order(2, 2, at(12, 1)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(3, 3, at(12, 2)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(4, 4, at(12, 3)).with(Course.FORRATT, "Svampsoppa").build());

        List<Ticket> ticketsBefore = scheduler.getTickets();
        List<Ticket> queueBefore = scheduler.getActiveQueue();
        List<Ticket> waitingBefore = scheduler.getWaitingQueue();

        assertFalse(scheduler.moveTicket(id(1, Course.FORRATT), 0));   // KLAR
        assertFalse(scheduler.moveTicket(id(1, Course.HUVUDRATT), 0)); // VANTAR
        assertFalse(scheduler.moveTicket("finns-inte", 0));

        assertEquals(ticketsBefore, scheduler.getTickets());
        assertEquals(queueBefore, scheduler.getActiveQueue());
        assertEquals(waitingBefore, scheduler.getWaitingQueue());

        // Ordningen är fortfarande prioritetsordning: en ny beställning med bäst nyckel
        // hamnar direkt under de två låsta korten, inte sist.
        scheduler.addOrder(order(5, 5, at(11, 0)).with(Course.FORRATT, "Svampsoppa").build());
        assertEquals(listOf(2, 3, 5, 4), orderIds(scheduler.getActiveQueue()));
    }

    /** 13e. Ett flyttat kort som sveps bort försvinner; resten behåller ordningen. */
    @Test
    public void swipingMovedTicketKeepsRestInOrder() {
        fourStarters();
        scheduler.moveTicket(id(3, Course.FORRATT), 0);
        scheduler.moveTicket(id(4, Course.FORRATT), 1);
        assertEquals(listOf(3, 4, 1, 2), orderIds(scheduler.getActiveQueue()));

        assertTrue(scheduler.markDone(id(4, Course.FORRATT)));
        assertEquals(listOf(3, 1, 2), orderIds(scheduler.getActiveQueue()));
        assertEquals(TicketState.KLAR, ticket(4, Course.FORRATT).getState());
    }

    // ---------------------------------------------------------------- Hjälpmetoder

    /** Fyra beställningar med bara förrätt, i prioritetsordning 1, 2, 3, 4. */
    private void fourStarters() {
        scheduler.addOrder(order(1, 1, at(11, 50)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(2, 2, at(11, 51)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(3, 3, at(11, 52)).with(Course.FORRATT, "Svampsoppa").build());
        scheduler.addOrder(order(4, 4, at(11, 53)).with(Course.FORRATT, "Svampsoppa").build());
    }

    private static List<Integer> orderIds(List<Ticket> queue) {
        List<Integer> ids = new ArrayList<>();
        for (Ticket t : queue) ids.add(t.getOrderId());
        return ids;
    }

    private static List<Integer> listOf(Integer... values) {
        List<Integer> list = new ArrayList<>();
        for (Integer v : values) list.add(v);
        return list;
    }

    /** Beställning 1: förrätt + huvudrätt (15 min); förrätten klar 12:00 -> huvudrätten släpps 12:10. */
    private void startMainCourseCooldown() {
        scheduler.addOrder(order(1, 4, at(11, 40))
                .with(Course.FORRATT, "Svampsoppa")
                .with(Course.HUVUDRATT, "Svamprisotto")
                .build());
        clock.set(at(12, 0));
        scheduler.markDone(id(1, Course.FORRATT));
        Ticket main = ticket(1, Course.HUVUDRATT);
        assertEquals(TicketState.VANTAR, main.getState());
        assertEquals(Long.valueOf(at(12, 10)), main.getReleaseAt());
    }

    private void assertOneActivePerOrder() {
        Map<Integer, Integer> count = new HashMap<>();
        for (Ticket t : scheduler.getTickets()) {
            if (t.getState() == TicketState.LAGA || t.getState() == TicketState.VANTAR) {
                Integer n = count.get(t.getOrderId());
                count.put(t.getOrderId(), n == null ? 1 : n + 1);
            }
        }
        for (Map.Entry<Integer, Integer> e : count.entrySet()) {
            assertTrue("Beställning #" + e.getKey() + " har " + e.getValue() + " aktiva", e.getValue() <= 1);
        }
    }

    private void assertActiveQueueIsExactlyLaga() {
        int laga = 0;
        for (Ticket t : scheduler.getTickets()) {
            if (t.getState() == TicketState.LAGA) laga++;
        }
        List<Ticket> queue = scheduler.getActiveQueue();
        assertEquals(laga, queue.size());
        for (Ticket t : queue) assertEquals(TicketState.LAGA, t.getState());
    }

    private Ticket randomTicket(Random random) {
        List<Ticket> all = scheduler.getTickets();
        return all.isEmpty() ? null : all.get(random.nextInt(all.size()));
    }

    private Ticket ticket(int orderId, Course course) {
        Ticket t = scheduler.find(id(orderId, course));
        assertNotNull(t);
        return t;
    }

    private static String id(int orderId, Course course) {
        return Ticket.idFor(orderId, course);
    }

    private static Ticket laga(String id, int orderId, int table, Course course, long orderedAt, long firedAt) {
        return new Ticket(id, orderId, table, course, listOf(Dish.of(1, "Rätt")),
                TicketState.LAGA, orderedAt, firedAt, null);
    }

    private static List<Dish> listOf(Dish... dishes) {
        List<Dish> list = new ArrayList<>();
        for (Dish d : dishes) list.add(d);
        return list;
    }

    private static OrderBuilder order(int orderId, int table, long orderedAt) {
        return new OrderBuilder(orderId, table, orderedAt);
    }

    private static final class OrderBuilder {
        private final int orderId;
        private final int table;
        private final long orderedAt;
        private final Map<Course, List<Dish>> courses = new EnumMap<>(Course.class);

        OrderBuilder(int orderId, int table, long orderedAt) {
            this.orderId = orderId;
            this.table = table;
            this.orderedAt = orderedAt;
        }

        OrderBuilder with(Course course, String... dishNames) {
            List<Dish> dishes = new ArrayList<>();
            for (String name : dishNames) dishes.add(Dish.of(1, name));
            courses.put(course, dishes);
            return this;
        }

        Order build() {
            return new Order(orderId, table, orderedAt, courses);
        }
    }
}
