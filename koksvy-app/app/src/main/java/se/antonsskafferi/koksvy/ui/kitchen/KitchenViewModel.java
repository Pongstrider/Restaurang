package se.antonsskafferi.koksvy.ui.kitchen;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import se.antonsskafferi.koksvy.data.OrderRepository;
import se.antonsskafferi.koksvy.data.RepositoryProvider;
import se.antonsskafferi.koksvy.model.Cooldown;
import se.antonsskafferi.koksvy.model.Course;
import se.antonsskafferi.koksvy.model.Order;
import se.antonsskafferi.koksvy.model.Ticket;
import se.antonsskafferi.koksvy.model.TicketState;
import se.antonsskafferi.koksvy.net.NetworkStatusLiveData;
import se.antonsskafferi.koksvy.schedule.KitchenClock;
import se.antonsskafferi.koksvy.util.Event;

/**
 * Köksskärmens ViewModel. Det enda UI:t pratar med.
 * "Alla" = aktiva kön i exakt den ordning schemaläggaren bestämt (låsta kort överst, sedan
 * prioritet). "Klara" = KLAR efter doneAt fallande. "Väntar" = väntekön till bottenarket.
 */
public class KitchenViewModel extends AndroidViewModel {

    private static final long MINUTE_MS = 60_000L;

    private final OrderRepository repository;
    private final KitchenClock clock;

    private final MutableLiveData<KitchenUiState.Tab> tab = new MutableLiveData<>(KitchenUiState.Tab.ALLA);
    private final MediatorLiveData<KitchenUiState> uiState = new MediatorLiveData<>();
    private final MediatorLiveData<Event<Order>> newOrders = new MediatorLiveData<>();
    /** Uppkopplad = nätverk finns OCH backend svarar. Annars visas offline-bannern. */
    private final MediatorLiveData<Boolean> online = new MediatorLiveData<>();
    private Boolean networkUp;
    private Boolean serverUp;

    private long lastUpdated;
    /** Finns det rader med nedkylning vars "om N min" behöver räknas om varje sekund? */
    private boolean hasCountdown;

    public KitchenViewModel(@NonNull Application application, @NonNull OrderRepository repository,
                            @NonNull KitchenClock clock) {
        super(application);
        this.repository = repository;
        this.clock = clock;
        this.lastUpdated = clock.now();

        online.addSource(new NetworkStatusLiveData(application), up -> {
            networkUp = up;
            updateOnline();
        });
        online.addSource(repository.getServerConnection(), up -> {
            serverUp = up;
            updateOnline();
        });

        uiState.addSource(repository.getTickets(), tickets -> {
            lastUpdated = clock.now();
            rebuild();
        });
        uiState.addSource(repository.getActiveTickets(), tickets -> rebuild());
        uiState.addSource(repository.getWaitingTickets(), tickets -> rebuild());
        uiState.addSource(tab, t -> rebuild());

        // Repositoryts LiveData håller kvar senaste beställningen. Den som redan fanns när
        // ViewModel skapades (t.ex. efter ut- och inloggning) ska inte visas igen.
        final Order alreadySeen = repository.getNewOrderEvents().getValue();
        newOrders.addSource(repository.getNewOrderEvents(), order -> {
            if (order != null && order != alreadySeen) {
                newOrders.setValue(new Event<>(order));
            }
        });
    }

    // ---------------------------------------------------------------- För UI:t

    public LiveData<KitchenUiState> getUiState() {
        return uiState;
    }

    public LiveData<Event<Order>> getNewOrders() {
        return newOrders;
    }

    public LiveData<Boolean> isOnline() {
        return online;
    }

    public long now() {
        return clock.now();
    }

    public void selectTab(KitchenUiState.Tab newTab) {
        if (tab.getValue() != newTab) {
            tab.setValue(newTab);
        }
    }

    /**
     * Kocken har svept lappen: rättgången är klar.
     *
     * @return false om lappen inte längre är LAGA (dubbelsvep o.d.) – då ignoreras svepet.
     */
    public boolean markDone(Ticket ticket) {
        if (ticket.getState() != TicketState.LAGA) return false;
        return repository.markCourseDone(ticket.getId());
    }

    /** "Skicka nu" i bottenarket. */
    public void fireNow(String ticketId) {
        repository.fireNow(ticketId);
    }

    /** "Fördröj 5 min" i bottenarket. */
    public void delay(String ticketId) {
        repository.delay(ticketId);
    }

    /** "Pausa" / "Återuppta" i bottenarket. */
    public void setHeld(String ticketId, boolean held) {
        repository.setHeld(ticketId, held);
    }

    /**
     * Kocken har dragit ett kort i "Alla" till en ny plats. Anropas en gång när kortet släpps.
     *
     * @return false om lappen inte längre är LAGA – då ändras inget.
     */
    public boolean moveTicket(String ticketId, int toIndex) {
        return repository.moveTicket(ticketId, toIndex);
    }

    /** Anropas varje sekund av skärmen så att "om N min" och förloppsstaplarna uppdateras. */
    public void onClockTick() {
        if (hasCountdown) rebuild();
    }

    // ---------------------------------------------------------------- Intern logik

    private void updateOnline() {
        boolean up = !Boolean.FALSE.equals(networkUp) && !Boolean.FALSE.equals(serverUp);
        if (!Boolean.valueOf(up).equals(online.getValue())) online.setValue(up);
    }

    private void rebuild() {
        List<Ticket> all = valueOrEmpty(repository.getTickets());
        List<Ticket> activeQueue = valueOrEmpty(repository.getActiveTickets());
        List<Ticket> waitingQueue = valueOrEmpty(repository.getWaitingTickets());
        KitchenUiState.Tab currentTab = tab.getValue() == null ? KitchenUiState.Tab.ALLA : tab.getValue();

        Map<String, Ticket> byId = new HashMap<>();
        Map<Integer, Map<Course, Ticket>> byOrder = new HashMap<>();
        List<Ticket> done = new ArrayList<>();
        for (Ticket t : all) {
            byId.put(t.getId(), t);
            Map<Course, Ticket> courses = byOrder.get(t.getOrderId());
            if (courses == null) {
                courses = new EnumMap<>(Course.class);
                byOrder.put(t.getOrderId(), courses);
            }
            courses.put(t.getCourse(), t);
            if (t.getState() == TicketState.KLAR) done.add(t);
        }

        // Köordningen kommer från aktiva kön, men status från hela listan: repositoryt
        // publicerar listorna efter varandra, så en lapp som just blivit klar ska inte visas.
        List<Ticket> active = new ArrayList<>(activeQueue.size());
        for (Ticket t : activeQueue) {
            Ticket current = byId.get(t.getId());
            if (current != null && current.getState() == TicketState.LAGA) active.add(current);
        }

        // Senast klar först.
        Collections.sort(done, (a, b) -> Long.compare(doneAtOrZero(b), doneAtOrZero(a)));

        // "Alla" visas i exakt schemaläggarens ordning.
        List<Ticket> visible = currentTab == KitchenUiState.Tab.ALLA ? active : done;
        List<TicketItem> items = new ArrayList<>(visible.size());
        for (Ticket t : visible) {
            Map<Course, Ticket> orderTickets = byOrder.get(t.getOrderId());
            if (orderTickets == null) continue;
            items.add(new TicketItem(t, buildSteps(t, orderTickets)));
        }

        List<WaitingRow> waiting = buildWaitingRows(waitingQueue, byOrder, clock.now());
        uiState.setValue(new KitchenUiState(currentTab, items, active.size(), done.size(),
                waiting, lastUpdated));
    }

    private List<WaitingRow> buildWaitingRows(List<Ticket> queue, Map<Integer, Map<Course, Ticket>> byOrder,
                                              long now) {
        List<WaitingRow> rows = new ArrayList<>(queue.size());
        for (Ticket queued : queue) {
            // Aktuell status från hela listan (se kommentaren i rebuild()). Bara VANTAR visas.
            Map<Course, Ticket> orderTickets = byOrder.get(queued.getOrderId());
            Ticket t = orderTickets == null ? null : orderTickets.get(queued.getCourse());
            if (t == null || t.getState() != TicketState.VANTAR || t.getReleaseAt() == null) continue;
            long releaseAt = t.getReleaseAt();
            rows.add(new WaitingRow(t.getId(), t.getTable(), t.getCourse(), releaseAt,
                    cooldownStart(t, orderTickets), releaseAt - now, t.isHeld(), t.getCooldown()));
        }
        hasCountdown = !rows.isEmpty();
        return rows;
    }

    /** När nedkylningen började: föregående rättgångs doneAt (annars bakåt från releaseAt). */
    private static long cooldownStart(Ticket t, @Nullable Map<Course, Ticket> orderTickets) {
        Cooldown c = t.getCooldown();
        if (c != null && orderTickets != null) {
            Ticket prev = orderTickets.get(c.getAfter());
            if (prev != null && prev.getDoneAt() != null) return prev.getDoneAt();
        }
        long minutes = c == null ? 0 : c.getCooldownMinutes();
        return t.getReleaseAt() == null ? 0 : t.getReleaseAt() - minutes * MINUTE_MS;
    }

    private static List<TicketItem.Step> buildSteps(Ticket ticket, Map<Course, Ticket> orderTickets) {
        List<TicketItem.Step> steps = new ArrayList<>();
        for (Map.Entry<Course, Ticket> e : orderTickets.entrySet()) {
            Ticket t = e.getValue();
            TicketItem.StepStatus status;
            if (t.getId().equals(ticket.getId())) {
                status = ticket.getState() == TicketState.KLAR
                        ? TicketItem.StepStatus.CURRENT_DONE
                        : TicketItem.StepStatus.CURRENT;
            } else if (t.getState() == TicketState.KLAR) {
                status = TicketItem.StepStatus.DONE;
            } else {
                status = TicketItem.StepStatus.LATER;
            }
            steps.add(new TicketItem.Step(e.getKey(), status));
        }
        return steps;
    }

    private static List<Ticket> valueOrEmpty(LiveData<List<Ticket>> data) {
        List<Ticket> v = data.getValue();
        return v == null ? Collections.emptyList() : v;
    }

    private static long doneAtOrZero(Ticket t) {
        return t.getDoneAt() == null ? 0L : t.getDoneAt();
    }

    // ---------------------------------------------------------------- Factory

    public static class Factory implements ViewModelProvider.Factory {
        private final Application application;

        public Factory(Application application) {
            this.application = application;
        }

        @NonNull
        @Override
        @SuppressWarnings("unchecked")
        public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
            if (modelClass.isAssignableFrom(KitchenViewModel.class)) {
                return (T) new KitchenViewModel(application, RepositoryProvider.get(), RepositoryProvider.clock());
            }
            throw new IllegalArgumentException("Okänd ViewModel: " + modelClass.getName());
        }
    }
}
