package se.antonsskafferi.koksvy.ui.kitchen;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import se.antonsskafferi.koksvy.R;
import se.antonsskafferi.koksvy.model.Order;
import se.antonsskafferi.koksvy.ui.common.SystemBars;
import se.antonsskafferi.koksvy.ui.login.LoginActivity;
import se.antonsskafferi.koksvy.util.TimeFormat;

/**
 * Köksskärmen på väggen. Pratar bara med {@link KitchenViewModel}.
 */
public class KitchenActivity extends AppCompatActivity {

    private KitchenViewModel viewModel;
    private TicketAdapter adapter;
    private NewOrderToastController toasts;

    private RecyclerView recycler;
    private TextView emptyText;
    private View tabAll;
    private View tabDone;
    private TextView tabAllCount;
    private TextView tabDoneCount;
    private TextView countText;
    private TextView swipeHint;
    private TextView updatedText;
    private TextView clockText;
    private TextView dateText;
    private View offlineBanner;

    private KitchenUiState.Tab shownTab;
    private boolean offlineDismissed;

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            // Nästa tick precis vid nästa hel sekund
            long delay = 1000 - (System.currentTimeMillis() % 1000);
            clockHandler.postAtTime(this, SystemClock.uptimeMillis() + delay);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_kitchen);
        SystemBars.setupKiosk(this, findViewById(android.R.id.content));

        bindViews();

        viewModel = new ViewModelProvider(this, new KitchenViewModel.Factory(getApplication()))
                .get(KitchenViewModel.class);

        setupList();
        setupTabs();

        toasts = new NewOrderToastController((LinearLayout) findViewById(R.id.toast_container));

        findViewById(R.id.button_logout).setOnClickListener(v -> logout());
        findViewById(R.id.offline_close).setOnClickListener(v -> {
            offlineDismissed = true;
            offlineBanner.setVisibility(View.GONE);
        });

        viewModel.getUiState().observe(this, this::render);
        viewModel.isOnline().observe(this, this::renderOnline);
        viewModel.getNewOrders().observe(this, event -> {
            Order order = event.getContentIfNotHandled();
            if (order != null) toasts.show(order);
        });
    }

    private void bindViews() {
        recycler = findViewById(R.id.recycler_tickets);
        emptyText = findViewById(R.id.text_empty);
        tabAll = findViewById(R.id.tab_all);
        tabDone = findViewById(R.id.tab_done);
        tabAllCount = findViewById(R.id.tab_all_count);
        tabDoneCount = findViewById(R.id.tab_done_count);
        countText = findViewById(R.id.text_count);
        swipeHint = findViewById(R.id.text_swipe_hint);
        updatedText = findViewById(R.id.text_updated);
        clockText = findViewById(R.id.text_clock);
        dateText = findViewById(R.id.text_date);
        offlineBanner = findViewById(R.id.offline_banner);
    }

    private void setupList() {
        adapter = new TicketAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);

        SwipeToDoneCallback callback = new SwipeToDoneCallback(this, new SwipeToDoneCallback.Listener() {
            @Override
            public boolean isSwipeEnabled() {
                return shownTab == KitchenUiState.Tab.ALLA;
            }

            @Override
            public String labelFor(int position) {
                return adapter.swipeLabel(KitchenActivity.this, position);
            }

            @Override
            public void onSwipedDone(int position) {
                viewModel.markDone(adapter.itemAt(position).ticket);
            }
        });
        new ItemTouchHelper(callback).attachToRecyclerView(recycler);
    }

    private void setupTabs() {
        tabAll.setOnClickListener(v -> viewModel.selectTab(KitchenUiState.Tab.ALLA));
        tabDone.setOnClickListener(v -> viewModel.selectTab(KitchenUiState.Tab.KLARA));
    }

    private void render(KitchenUiState state) {
        boolean tabChanged = state.tab != shownTab;
        shownTab = state.tab;
        boolean all = state.tab == KitchenUiState.Tab.ALLA;

        tabAll.setSelected(all);
        tabDone.setSelected(!all);
        tabAllCount.setText(String.valueOf(state.activeCount));
        tabDoneCount.setText(String.valueOf(state.doneCount));

        countText.setText(all
                ? getString(R.string.count_to_cook, state.activeCount)
                : getString(R.string.count_done, state.doneCount));
        swipeHint.setVisibility(all ? View.VISIBLE : View.GONE);
        updatedText.setText(getString(R.string.last_updated, TimeFormat.time(state.lastUpdated)));

        emptyText.setText(all ? R.string.empty_all : R.string.empty_done);
        emptyText.setVisibility(state.items.isEmpty() ? View.VISIBLE : View.GONE);

        if (tabChanged) {
            // Byte av flik: ny lista utan animation, börja överst.
            adapter.submitList(null);
            adapter.submitList(state.items, () -> recycler.scrollToPosition(0));
        } else {
            adapter.submitList(state.items);
        }
    }

    private void renderOnline(Boolean online) {
        if (Boolean.TRUE.equals(online)) {
            offlineDismissed = false;
            offlineBanner.setVisibility(View.GONE);
        } else {
            offlineBanner.setVisibility(offlineDismissed ? View.GONE : View.VISIBLE);
        }
    }

    private void updateClock() {
        long now = System.currentTimeMillis();
        clockText.setText(TimeFormat.time(now));
        dateText.setText(TimeFormat.date(now));
    }

    private void logout() {
        // Riktig backend: logga ut här (t.ex. FirebaseAuth.getInstance().signOut()).
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onStart() {
        super.onStart();
        clockHandler.removeCallbacks(clockTick);
        clockTick.run();
    }

    @Override
    protected void onStop() {
        clockHandler.removeCallbacks(clockTick);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        toasts.clear();
        super.onDestroy();
    }
}
