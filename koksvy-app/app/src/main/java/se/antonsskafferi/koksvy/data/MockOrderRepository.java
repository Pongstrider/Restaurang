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
import se.antonsskafferi.koksvy.model.TicketState;

/**
 * Mock som håller alla lappar i minnet och simulerar två nya beställningar (efter 10 s och 20 s).
 * Allt körs på huvudtråden, så setValue() kan användas direkt.
 *
 * När en riktig backend kopplas in ersätts den här klassen helt av en annan
 * {@link OrderRepository}-implementation – kölogiken (första rättgången LAGA, övriga KOMMANDE,
 * nästa blir LAGA när föregående är klar) bör då ligga i backend så att alla enheter är överens.
 */
public class MockOrderRepository implements OrderRepository {

    private static final String TAG = "MockOrderRepository";

    private final List<Ticket> tickets = new ArrayList<>();
    private final MutableLiveData<List<Ticket>> ticketsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Order> newOrderEvents = new MutableLiveData<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    /**
     * Mockens tider (18:05, 18:17 …) gäller dagens datum. Om klockan ännu inte passerat 18:51
     * förskjuts alla tider så att 18:51 motsvarar "nu" – annars skulle de simulerade nya
     * beställningarna (firedAt = nu) hamna före de gamla i kön.
     */
    private final long timeShift;

    MockOrderRepository() {
        long scenarioEnd = clock(18, 51, 0);
        long now = System.currentTimeMillis();
        timeShift = now < scenarioEnd ? now - scenarioEnd : 0;

        seed();
        scheduleSimulatedOrders();
    }

    // ---------------------------------------------------------------- OrderRepository

    @Override
    public LiveData<List<Ticket>> getTickets() {
        return ticketsLiveData;
    }

    @Override
    public LiveData<Order> getNewOrderEvents() {
        return newOrderEvents;
    }

    @Override
    @MainThread
    public void markCourseDone(String ticketId) {
        Ticket done = completeTicket(ticketId, System.currentTimeMillis());
        if (done != null) {
            // Riktig backend: här skickas "rättgång klar" till servitörens app
            // (Firebase-skrivning, POST /tickets/{id}/done eller ett WebSocket-meddelande).
            Log.i(TAG, "Serveringen meddelad: Bord " + done.getTable() + " – "
                    + done.getCourse().getLabel() + " klar (#" + done.getOrderId() + ")");
        }
    }

    // ---------------------------------------------------------------- Hjälpmetoder

    /**
     * Delar upp en beställning i en lapp per rättgång. Första rättgången blir LAGA med
     * firedAt = orderedAt, övriga KOMMANDE.
     */
    @MainThread
    public Order createOrder(int orderId, int table, long orderedAt, Map<Course, List<Dish>> dishesByCourse) {
        Order order = new Order(orderId, table, orderedAt, dishesByCourse);
        boolean first = true;
        for (Course course : order.getCourses()) {
            List<Dish> dishes = order.getDishesByCourse().get(course);
            Ticket ticket = new Ticket(Ticket.idFor(orderId, course), orderId, table, course, dishes,
                    first ? TicketState.LAGA : TicketState.KOMMANDE, orderedAt,
                    first ? orderedAt : null, null);
            tickets.add(ticket);
            first = false;
        }
        publish();
        return order;
    }

    /**
     * Sätter lappen till KLAR (doneAt = time) och startar samma bords nästa rättgång
     * (KOMMANDE -> LAGA med firedAt = time). Returnerar den klara lappen, eller null.
     */
    @MainThread
    public Ticket completeTicket(String id, long time) {
        int index = indexOf(id);
        if (index < 0) return null;
        Ticket ticket = tickets.get(index);
        if (ticket.getState() != TicketState.LAGA) return null;

        Ticket done = ticket.completed(time);
        tickets.set(index, done);

        Ticket next = null;
        int nextIndex = -1;
        for (int i = 0; i < tickets.size(); i++) {
            Ticket t = tickets.get(i);
            if (t.getOrderId() == ticket.getOrderId() && t.getState() == TicketState.KOMMANDE
                    && (next == null || t.getCourse().ordinal() < next.getCourse().ordinal())) {
                next = t;
                nextIndex = i;
            }
        }
        if (next != null) {
            tickets.set(nextIndex, next.fired(time));
        }
        publish();
        return done;
    }

    private int indexOf(String id) {
        for (int i = 0; i < tickets.size(); i++) {
            if (tickets.get(i).getId().equals(id)) return i;
        }
        return -1;
    }

    private void publish() {
        ticketsLiveData.setValue(Collections.unmodifiableList(new ArrayList<>(tickets)));
    }

    /** Tid i dag (med ev. förskjutning, se {@link #timeShift}). */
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

    private void seed() {
        Map<Course, List<Dish>> o1019 = courses();
        o1019.put(Course.FORRATT, dishes(Dish.of(2, "Svampsoppa")));
        o1019.put(Course.HUVUDRATT, dishes(Dish.of(2, "Bakad röding")));
        o1019.put(Course.EFTERRATT, dishes(Dish.of(1, "Chokladmousse")));
        createOrder(1019, 8, at(18, 5, 0), o1019);
        completeTicket(Ticket.idFor(1019, Course.FORRATT), at(18, 17, 0));
        completeTicket(Ticket.idFor(1019, Course.HUVUDRATT), at(18, 38, 0));
        completeTicket(Ticket.idFor(1019, Course.EFTERRATT), at(18, 50, 0));

        Map<Course, List<Dish>> o1020 = courses();
        o1020.put(Course.HUVUDRATT, dishes(
                Dish.of(1, "Svamprisotto", new Portion("Ingen parmesan", "mjölkprotein")),
                Dish.of(1, "Grönsallad")));
        o1020.put(Course.EFTERRATT, dishes(Dish.of(2, "Chokladmousse")));
        createOrder(1020, 6, at(18, 20, 0), o1020);
        completeTicket(Ticket.idFor(1020, Course.HUVUDRATT), at(18, 46, 0));

        Map<Course, List<Dish>> o1021 = courses();
        o1021.put(Course.FORRATT, dishes(Dish.of(1, "Svampsoppa", Portion.allergy("nötter"))));
        o1021.put(Course.HUVUDRATT, dishes(Dish.of(2, "Oxfilé med rödvinssås",
                Portion.note("Utan lök"), Portion.note("Medium, extra sås"))));
        createOrder(1021, 4, at(18, 30, 0), o1021);
        completeTicket(Ticket.idFor(1021, Course.FORRATT), at(18, 44, 45));

        Map<Course, List<Dish>> o1022 = courses();
        o1022.put(Course.FORRATT, dishes(Dish.of(1, "Löjromstoast")));
        o1022.put(Course.HUVUDRATT, dishes(
                Dish.of(1, "Hjortytterfilé", Portion.note("Köttet välstekt")),
                Dish.of(1, "Grillad spetskål")));
        o1022.put(Course.EFTERRATT, dishes(Dish.of(1, "Vaniljpannacotta")));
        createOrder(1022, 3, at(18, 35, 0), o1022);
        completeTicket(Ticket.idFor(1022, Course.FORRATT), at(18, 45, 0));

        Map<Course, List<Dish>> o1023 = courses();
        o1023.put(Course.FORRATT, dishes(Dish.of(2, "Råbiff på innanlår",
                new Portion("Utan äggula", "ägg"))));
        o1023.put(Course.HUVUDRATT, dishes(Dish.of(2, "Hjortytterfilé")));
        o1023.put(Course.EFTERRATT, dishes(Dish.of(2, "Chokladmousse")));
        createOrder(1023, 7, at(18, 39, 0), o1023);

        Map<Course, List<Dish>> o1024 = courses();
        o1024.put(Course.HUVUDRATT, dishes(
                Dish.of(1, "Bakad röding"),
                Dish.of(1, "Barnpasta", Portion.note("Utan ost"))));
        createOrder(1024, 1, at(18, 47, 0), o1024);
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
        Order order = createOrder(orderId, table, System.currentTimeMillis(), dishesByCourse);
        Log.i(TAG, "Ny beställning #" + orderId + " från bord " + table);
        newOrderEvents.setValue(order);
    }
}
