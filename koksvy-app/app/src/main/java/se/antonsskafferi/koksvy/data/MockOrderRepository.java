package se.antonsskafferi.koksvy.data;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.MainThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import se.antonsskafferi.koksvy.model.Course;
import se.antonsskafferi.koksvy.model.Dish;
import se.antonsskafferi.koksvy.model.Order;
import se.antonsskafferi.koksvy.model.Portion;
import se.antonsskafferi.koksvy.model.Ticket;
import se.antonsskafferi.koksvy.schedule.CourseScheduler;
import se.antonsskafferi.koksvy.schedule.KitchenClock;
import se.antonsskafferi.koksvy.schedule.ScheduleConfig;

/**
 * Mock som håller alla lappar i minnet och simulerar två nya beställningar (efter 10 s och 20 s).
 * All kölogik (nedkylning, prioritet, låsta kort) ligger i {@link CourseScheduler}; den här
 * klassen kör bara en Handler-loop som anropar {@code tick()} varje sekund och publicerar
 * listorna när något har ändrats. Allt körs på huvudtråden, så setValue() kan användas direkt.
 *
 * När en riktig backend kopplas in ersätts den här klassen helt av en annan
 * {@link OrderRepository}-implementation – kölogiken bör då ligga i backend så att alla enheter
 * är överens.
 */
public class MockOrderRepository implements OrderRepository {

    private static final String TAG = "MockOrderRepository";
    private static final long TICK_MS = 1_000;

    private final KitchenClock clock;
    private final CourseScheduler scheduler;

    private final MutableLiveData<List<Ticket>> ticketsLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<Ticket>> activeLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<Ticket>> waitingLiveData = new MutableLiveData<>();
    private final MutableLiveData<Order> newOrderEvents = new MutableLiveData<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    /**
     * Mockens tider (18:05, 18:17 …) är skrivna som om klockan nu var 18:51. Alla tider
     * förskjuts så att 18:51 motsvarar "nu", så att nedkylningarna i mockdatan löper ut i
     * riktig tid en stund efter att appen startat.
     */
    private final long timeShift;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (scheduler.tick()) publish();
            handler.postDelayed(this, TICK_MS);
        }
    };

    MockOrderRepository(KitchenClock clock, ScheduleConfig config) {
        this.clock = clock;
        this.scheduler = new CourseScheduler(clock, config);
        timeShift = clock.now() - clock(18, 51, 0);

        seed();
        scheduler.tick();
        publish();
        scheduleSimulatedOrders();
        handler.postDelayed(tick, TICK_MS);
    }

    // ---------------------------------------------------------------- OrderRepository

    @Override
    public LiveData<List<Ticket>> getTickets() {
        return ticketsLiveData;
    }

    @Override
    public LiveData<List<Ticket>> getActiveTickets() {
        return activeLiveData;
    }

    @Override
    public LiveData<List<Ticket>> getWaitingTickets() {
        return waitingLiveData;
    }

    @Override
    public LiveData<Order> getNewOrderEvents() {
        return newOrderEvents;
    }

    @Override
    @MainThread
    public boolean markCourseDone(String ticketId) {
        if (!scheduler.markDone(ticketId)) return false;
        publish();
        Ticket done = scheduler.find(ticketId);
        if (done != null) {
            // Riktig backend: här skickas "rättgång klar" till servitörens app
            // (Firebase-skrivning, POST /tickets/{id}/done eller ett WebSocket-meddelande).
            Log.i(TAG, "Serveringen meddelad: Bord " + done.getTable() + " – "
                    + done.getCourse().getLabel() + " klar (#" + done.getOrderId() + ")");
        }
        return true;
    }

    @Override
    @MainThread
    public void fireNow(String ticketId) {
        if (scheduler.fireNow(ticketId)) publish();
    }

    @Override
    @MainThread
    public void delay(String ticketId) {
        if (scheduler.delay(ticketId)) publish();
    }

    @Override
    @MainThread
    public void setHeld(String ticketId, boolean held) {
        if (scheduler.setHeld(ticketId, held)) publish();
    }

    @Override
    @MainThread
    public boolean moveTicket(String ticketId, int toIndex) {
        if (!scheduler.moveTicket(ticketId, toIndex)) return false;
        publish();
        return true;
    }

    // ---------------------------------------------------------------- Hjälpmetoder

    /** Köerna först och hela listan sist, så att den sista uppdateringen alltid är komplett. */
    private void publish() {
        activeLiveData.setValue(Collections.unmodifiableList(scheduler.getActiveQueue()));
        waitingLiveData.setValue(Collections.unmodifiableList(scheduler.getWaitingQueue()));
        ticketsLiveData.setValue(scheduler.getTickets());
    }

    /** Tid i dag, förskjuten så att 18:51 = nu (se {@link #timeShift}). */
    private long at(int hour, int minute, int second) {
        return clock(hour, minute, second) + timeShift;
    }

    private static long clock(int hour, int minute, int second) {
        return LocalDate.now().atTime(hour, minute, second)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static Map<Course, List<Dish>> courses() {
        return new EnumMap<>(Course.class);
    }

    private static List<Dish> dishes(Dish... dishes) {
        List<Dish> list = new ArrayList<>();
        Collections.addAll(list, dishes);
        return list;
    }

    // ---------------------------------------------------------------- Mockdata

    /**
     * Kvällen fram till 18:51, uppspelad i tidsordning genom schemaläggaren så att nedkylningar
     * och kö blir som de skulle ha blivit. Läget vid start:
     *  - Alla: Bord 7 förrätt, Bord 1 huvudrätt (sedan kommer de simulerade beställningarna).
     *  - Nedkylning: Bord 4 huvudrätt (≈1 min), Bord 3 huvudrätt (≈3 min), Bord 6 efterrätt (≈12 min).
     *  - KOMMANDE (visas inte): Bord 7 huvudrätt och efterrätt.
     */
    private void seed() {
        Map<Course, List<Dish>> o1019 = courses();
        o1019.put(Course.FORRATT, dishes(Dish.of(2, "Svampsoppa")));
        o1019.put(Course.HUVUDRATT, dishes(Dish.of(2, "Bakad röding")));
        o1019.put(Course.EFTERRATT, dishes(Dish.of(1, "Chokladmousse")));
        scheduler.addOrder(new Order(1019, 8, at(17, 50, 0), o1019));
        scheduler.markDone(Ticket.idFor(1019, Course.FORRATT), at(18, 0, 0));   // huvudrätt släpps 18:13
        scheduler.tick(at(18, 13, 0));

        Map<Course, List<Dish>> o1020 = courses();
        o1020.put(Course.HUVUDRATT, dishes(
                Dish.of(1, "Svamprisotto", new Portion("Ingen parmesan", "mjölkprotein")),
                Dish.of(1, "Grönsallad")));
        o1020.put(Course.EFTERRATT, dishes(Dish.of(2, "Chokladmousse")));
        scheduler.addOrder(new Order(1020, 6, at(18, 20, 0), o1020));

        scheduler.markDone(Ticket.idFor(1019, Course.HUVUDRATT), at(18, 25, 0)); // efterrätt släpps 18:42

        Map<Course, List<Dish>> o1021 = courses();
        o1021.put(Course.FORRATT, dishes(Dish.of(1, "Svampsoppa", Portion.allergy("nötter"))));
        o1021.put(Course.HUVUDRATT, dishes(Dish.of(2, "Oxfilé med rödvinssås",
                Portion.note("Utan lök"), Portion.note("Medium, extra sås"))));
        scheduler.addOrder(new Order(1021, 4, at(18, 30, 0), o1021));

        Map<Course, List<Dish>> o1022 = courses();
        o1022.put(Course.FORRATT, dishes(Dish.of(1, "Löjromstoast")));
        o1022.put(Course.HUVUDRATT, dishes(
                Dish.of(1, "Hjortytterfilé", Portion.note("Köttet välstekt")),
                Dish.of(1, "Grillad spetskål")));
        o1022.put(Course.EFTERRATT, dishes(Dish.of(1, "Vaniljpannacotta")));
        scheduler.addOrder(new Order(1022, 3, at(18, 35, 0), o1022));

        Map<Course, List<Dish>> o1023 = courses();
        o1023.put(Course.FORRATT, dishes(Dish.of(2, "Råbiff på innanlår",
                new Portion("Utan äggula", "ägg"))));
        o1023.put(Course.HUVUDRATT, dishes(Dish.of(2, "Hjortytterfilé")));
        o1023.put(Course.EFTERRATT, dishes(Dish.of(2, "Chokladmousse")));
        scheduler.addOrder(new Order(1023, 7, at(18, 39, 0), o1023));

        scheduler.tick(at(18, 42, 0));
        scheduler.markDone(Ticket.idFor(1021, Course.FORRATT), at(18, 44, 45)); // 25 − 18 = 7 min
        scheduler.markDone(Ticket.idFor(1022, Course.FORRATT), at(18, 45, 0));  // 25 − 16 = 9 min
        scheduler.markDone(Ticket.idFor(1020, Course.HUVUDRATT), at(18, 46, 0)); // 20 − 3 = 17 min

        Map<Course, List<Dish>> o1024 = courses();
        o1024.put(Course.HUVUDRATT, dishes(
                Dish.of(1, "Bakad röding"),
                Dish.of(1, "Barnpasta", Portion.note("Utan ost"))));
        scheduler.addOrder(new Order(1024, 1, at(18, 47, 0), o1024));

        scheduler.markDone(Ticket.idFor(1019, Course.EFTERRATT), at(18, 50, 0));
    }

    /**
     * Simulerar att servitörens app skickar nya beställningar.
     * Riktig backend: här registreras istället lyssnaren (Firebase snapshot listener,
     * WebSocket onMessage "order_created" o.s.v.) som anropar receiveOrder(...).
     */
    private void scheduleSimulatedOrders() {
        handler.postDelayed(() -> {
            Map<Course, List<Dish>> o1025 = courses();
            o1025.put(Course.FORRATT, dishes(Dish.of(2, "Löjromstoast",
                    new Portion("Glutenfritt bröd", "gluten"))));
            o1025.put(Course.HUVUDRATT, dishes(Dish.of(2, "Oxfilé med rödvinssås")));
            o1025.put(Course.EFTERRATT, dishes(Dish.of(2, "Vaniljpannacotta")));
            receiveOrder(1025, 2, o1025);
        }, 10_000);

        handler.postDelayed(() -> {
            Map<Course, List<Dish>> o1026 = courses();
            o1026.put(Course.HUVUDRATT, dishes(Dish.of(1, "Bakad röding", Portion.note("Extra citron"))));
            receiveOrder(1026, 5, o1026);
        }, 20_000);
    }

    @MainThread
    private void receiveOrder(int orderId, int table, Map<Course, List<Dish>> dishesByCourse) {
        Order order = new Order(orderId, table, clock.now(), dishesByCourse);
        if (!scheduler.addOrder(order)) return;
        publish();
        Log.i(TAG, "Ny beställning #" + orderId + " från bord " + table);
        newOrderEvents.setValue(order);
    }
}
