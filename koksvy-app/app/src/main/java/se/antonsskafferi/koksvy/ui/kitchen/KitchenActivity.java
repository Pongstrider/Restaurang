package se.antonsskafferi.koksvy.ui.kitchen;

import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import se.antonsskafferi.koksvy.R;
import se.antonsskafferi.koksvy.data.BackendAddress;
import se.antonsskafferi.koksvy.data.RepositoryProvider;
import se.antonsskafferi.koksvy.model.Order;
import se.antonsskafferi.koksvy.ui.common.SystemBars;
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
    private View tabWaiting;
    private TextView tabAllCount;
    private TextView tabDoneCount;
    private TextView tabWaitingCount;
    private WaitingSheetController waitingSheet;
    private TextView countText;
    private TextView swipeHint;
    private TextView updatedText;
    private TextView clockText;
    private TextView dateText;
    private View offlineBanner;

    private TicketMoveCallback touchCallback;
    /** Senaste läget från ViewModel, så att det kan visas när kocken släpper ett kort. */
    private KitchenUiState latestState;

    private KitchenUiState.Tab shownTab;
    private boolean offlineDismissed;

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            viewModel.onClockTick();
            // Nästa tick precis vid nästa hel sekund
            long delay = 1000 - (RepositoryProvider.clock().now() % 1000);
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

        findViewById(R.id.offline_close).setOnClickListener(v -> {
            offlineDismissed = true;
            offlineBanner.setVisibility(View.GONE);
        });

        // Serveradressen: långtryck på klockan, eller tryck på offline-bannern.
        clockText.setOnLongClickListener(v -> {
            showBackendAddressDialog();
            return true;
        });
        offlineBanner.setOnClickListener(v -> showBackendAddressDialog());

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
        tabWaiting = findViewById(R.id.tab_waiting);
        tabAllCount = findViewById(R.id.tab_all_count);
        tabDoneCount = findViewById(R.id.tab_done_count);
        tabWaitingCount = findViewById(R.id.tab_waiting_count);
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

        touchCallback = new TicketMoveCallback(this, adapter, viewModel, new TicketMoveCallback.Listener() {
            @Override
            public boolean isAllTab() {
                return shownTab == KitchenUiState.Tab.ALLA;
            }

            @Override
            public void onSwipedDone(int position) {
                if (!viewModel.markDone(adapter.itemAt(position).ticket)) {
                    // Lappen var inte längre LAGA (dubbelsvep o.d.): lägg tillbaka kortet.
                    adapter.notifyItemChanged(position);
                }
            }

            @Override
            public void onDragEnded() {
                // Listan väntade under dragningen: visa senaste läget nu.
                if (latestState != null) render(latestState);
            }
        });
        new ItemTouchHelper(touchCallback).attachToRecyclerView(recycler);

        // En rättgång som släpps från "Väntar" läggs överst: visa den om listan redan står överst.
        adapter.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
            @Override
            public void onItemRangeInserted(int positionStart, int itemCount) {
                LinearLayoutManager lm = (LinearLayoutManager) recycler.getLayoutManager();
                if (positionStart == 0 && lm != null && lm.findFirstVisibleItemPosition() <= 0) {
                    recycler.scrollToPosition(0);
                }
            }
        });
    }

    private void setupTabs() {
        tabAll.setOnClickListener(v -> viewModel.selectTab(KitchenUiState.Tab.ALLA));
        tabDone.setOnClickListener(v -> viewModel.selectTab(KitchenUiState.Tab.KLARA));

        waitingSheet = new WaitingSheetController(this, RepositoryProvider.config().getDelayStepMinutes(),
                new WaitingSheetController.Actions() {
                    @Override
                    public void fireNow(String ticketId) {
                        viewModel.fireNow(ticketId);
                    }

                    @Override
                    public void delay(String ticketId) {
                        viewModel.delay(ticketId);
                    }

                    @Override
                    public void setHeld(String ticketId, boolean held) {
                        viewModel.setHeld(ticketId, held);
                    }
                });
        // Byter inte lista – öppnar bottenarket "Väntande rätter".
        tabWaiting.setOnClickListener(v -> waitingSheet.show());
    }

    private void render(KitchenUiState state) {
        latestState = state;
        // Medan kocken drar ett kort får listan inte uppdateras; onDragEnded() visar det senare.
        if (touchCallback != null && touchCallback.isDragging()) return;

        boolean tabChanged = state.tab != shownTab;
        shownTab = state.tab;
        boolean all = state.tab == KitchenUiState.Tab.ALLA;

        tabAll.setSelected(all);
        tabDone.setSelected(!all);
        tabAllCount.setText(String.valueOf(state.activeCount));
        tabDoneCount.setText(String.valueOf(state.doneCount));
        tabWaitingCount.setText(String.valueOf(state.waitingCount));
        waitingSheet.update(state.waiting);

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

    private void showBackendAddressDialog() {
        EditText address = new EditText(this);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setSingleLine(true);
        address.setText(BackendAddress.get(this));
        address.selectAll();

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.backend_address_title)
                .setView(address)
                .setNegativeButton(R.string.backend_address_cancel, null)
                .setPositiveButton(R.string.backend_address_save, null)
                .create();
        dialog.show();
        // Egen lyssnare så att dialogen inte stängs när adressen är ogiltig.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String url = address.getText().toString().trim();
            if (!isValidBackendAddress(url)) {
                address.setError(getString(R.string.backend_address_invalid));
                return;
            }
            BackendAddress.save(this, url);
            RepositoryProvider.setBaseUrl(url);
            dialog.dismiss();
        });
    }

    /** Måste börja med http:// eller https:// och ha en värd. */
    private static boolean isValidBackendAddress(String url) {
        String lower = url.toLowerCase(java.util.Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false;
        return !TextUtils.isEmpty(Uri.parse(url).getHost());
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
        long now = RepositoryProvider.clock().now();
        clockText.setText(TimeFormat.time(now));
        dateText.setText(TimeFormat.date(now));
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
        waitingSheet.dismiss();
        super.onDestroy();
    }
}
