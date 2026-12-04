package se.antonsskafferi.koksvy.ui.kitchen;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import se.antonsskafferi.koksvy.data.OrderRepository;
import se.antonsskafferi.koksvy.data.RepositoryProvider;
import se.antonsskafferi.koksvy.model.Course;
import se.antonsskafferi.koksvy.model.Order;
import se.antonsskafferi.koksvy.model.Ticket;
import se.antonsskafferi.koksvy.model.TicketState;
import se.antonsskafferi.koksvy.net.NetworkStatusLiveData;
import se.antonsskafferi.koksvy.util.Event;

/**
 * Köksskärmens ViewModel. Det enda UI:t pratar med. Sköter filtrering/sortering
 * ("Alla" = LAGA efter firedAt stigande, "Klara" = KLAR efter doneAt fallande).
 */
public class KitchenViewModel extends AndroidViewModel {

    private final OrderRepository repository;

    private final MutableLiveData<KitchenUiState.Tab> tab = new MutableLiveData<>(KitchenUiState.Tab.ALLA);
    private final MediatorLiveData<KitchenUiState> uiState = new MediatorLiveData<>();
    private final MediatorLiveData<Event<Order>> newOrders = new MediatorLiveData<>();
    private final NetworkStatusLiveData online;

    private long lastUpdated = System.currentTimeMillis();

    public KitchenViewModel(@NonNull Application application, @NonNull OrderRepository repository) {
        super(application);
        this.repository = repository;
        this.online = new NetworkStatusLiveData(application);

        uiState.addSource(repository.getTickets(), tickets -> {
            lastUpdated = System.currentTimeMillis();
            rebuild();
        });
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

    public void selectTab(KitchenUiState.Tab newTab) {
        if (tab.getValue() != newTab) {
            tab.setValue(newTab);
        }
    }

    /** Kocken har svept lappen: rättgången är klar. */
    public void markDone(Ticket ticket) {
        if (ticket.getState() == TicketState.LAGA) {
            repository.markCourseDone(ticket.getId());
        }
    }

    // ---------------------------------------------------------------- Intern logik

    private void rebuild() {
        List<Ticket> all = repository.getTickets().getValue();
        if (all == null) all = Collections.emptyList();
        KitchenUiState.Tab currentTab = tab.getValue() == null ? KitchenUiState.Tab.ALLA : tab.getValue();

        Map<Integer, Map<Course, Ticket>> byOrder = new HashMap<>();
        List<Ticket> active = new ArrayList<>();
        List<Ticket> done = new ArrayList<>();
        for (Ticket t : all) {
            Map<Course, Ticket> courses = byOrder.get(t.getOrderId());
            if (courses == null) {
                courses = new EnumMap<>(Course.class);
                byOrder.put(t.getOrderId(), courses);
            }
            courses.put(t.getCourse(), t);
            if (t.getState() == TicketState.LAGA) active.add(t);
            else if (t.getState() == TicketState.KLAR) done.add(t);
        }

        // Först in, först ut.
        Collections.sort(active, Comparator.comparingLong(KitchenViewModel::firedAtOrZero));
        // Senast klar först.
        Collections.sort(done, (a, b) -> Long.compare(doneAtOrZero(b), doneAtOrZero(a)));

        List<Ticket> visible = currentTab == KitchenUiState.Tab.ALLA ? active : done;
        List<TicketItem> items = new ArrayList<>(visible.size());
        for (Ticket t : visible) {
            items.add(new TicketItem(t, buildSteps(t, byOrder.get(t.getOrderId()))));
        }

        uiState.setValue(new KitchenUiState(currentTab, items, active.size(), done.size(), lastUpdated));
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

    private static long firedAtOrZero(Ticket t) {
        return t.getFiredAt() == null ? 0L : t.getFiredAt();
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
                return (T) new KitchenViewModel(application, RepositoryProvider.get());
            }
            throw new IllegalArgumentException("Okänd ViewModel: " + modelClass.getName());
        }
    }
}
