package com.example.demo1;

import android.content.ClipData;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.demo1.data.MenuDish;
import com.example.demo1.data.PayaraHttpClient;
import com.example.demo1.data.PayaraMenuRepository;
import com.example.demo1.data.PayaraOrderRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;


public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private static final String WAYDROID_API_URL = "http://192.168.240.1:8080/restaurang/api/";
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();

    private View viewBordsOversikt;
    private View viewBestallning;

    private GridLayout gridTables;
    private TextView txtTableSummary;
    private LinearLayout layoutBookings;
    private TextView txtBookingCount;

    private TextView txtActiveTableName;
    private TextView txtActiveTableInfo;
    private TextView btnBackToTables;

    private LinearLayout stepDryck, stepForratt, stepVarmratt, stepEfterratt;
    private TextView txtStatusDryck, txtStatusForratt, txtStatusVarmratt, txtStatusEfterratt;
    private TextView txtStepDryck, txtStepForratt, txtStepVarmratt, txtStepEfterratt;
    private TextView txtNumberDryck, txtNumberForratt, txtNumberVarmratt, txtNumberEfterratt;
    private TextView txtCategoryTitle;
    private LinearLayout layoutMenuItems;
    private ProgressBar progressMenu;
    private TextView btnReloadMenu;

    private LinearLayout layoutCartItems;
    private TextView txtCartTotal;
    private TextView btnSendOrder;
    private TextView btnPay;
    private TextView btnOpenHelaNotan;

    private TextView pillFilterAlla, pillFilterEjPlacerad;
    private String bookingFilter = "Ej placerad";

    private PayaraMenuRepository menuRepository;
    private PayaraOrderRepository orderRepository;

    private final List<TableInfoModel> tables = new ArrayList<>();
    private final List<MenuDish> fetchedMenuDishes = new ArrayList<>();
    private TableInfoModel activeTable;
    private String currentCategory = "Dryck";
    private String menuLoadError;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        String apiUrl = resolveApiUrl();
        Log.i(TAG, "Payara API base URL: " + apiUrl);
        PayaraHttpClient httpClient = new PayaraHttpClient(apiUrl);
        menuRepository = new PayaraMenuRepository(httpClient);
        orderRepository = new PayaraOrderRepository(httpClient);

        initViews();
        renderTablesGrid();
        renderBookings();
        fetchMenu();
    }

    /** Bokningar från servern (dagens). Uppdateras tillsammans med borden. */
    private final List<BookingItemData> bookings = new ArrayList<>();

    /** Hämtar bord, "Needs attention" och bokningar var femte sekund medan appen syns. */
    private static final long REFRESH_MS = 5_000;
    private final Runnable autoRefresh = new Runnable() {
        @Override
        public void run() {
            refreshTables();
            mainHandler.postDelayed(this, REFRESH_MS);
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        mainHandler.removeCallbacks(autoRefresh);
        mainHandler.post(autoRefresh);
    }

    @Override
    protected void onPause() {
        mainHandler.removeCallbacks(autoRefresh);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        ioExecutor.shutdown();
        super.onDestroy();
    }

    private void refreshTables() {
        ioExecutor.execute(() -> {
            try {
                List<com.example.demo1.data.DiningTable> serverTables = orderRepository.tables();
                List<BookingItemData> serverBookings;
                try {
                    serverBookings = orderRepository.bookings();
                } catch (Exception e) {
                    Log.w(TAG, "Kunde inte läsa bokningarna", e);
                    serverBookings = null;
                }
                List<BookingItemData> loadedBookings = serverBookings;
                mainHandler.post(() -> {
                    if (isDestroyed()) return;
                    applyServerTables(serverTables);
                    if (loadedBookings != null) {
                        bookings.clear();
                        bookings.addAll(loadedBookings);
                    }
                    renderTablesGrid();
                    renderBookings();
                });
            } catch (Exception e) {
                Log.e(TAG, "Kunde inte läsa borden från Payara", e);
            }
        });
    }

    /**
     * Uppdaterar borden med serverns läge. Befintliga bordsobjekt behålls (med varukorg m.m.)
     * så att en pågående beställning inte försvinner vid den automatiska uppdateringen.
     */
    private void applyServerTables(List<com.example.demo1.data.DiningTable> serverTables) {
        List<TableInfoModel> updated = new ArrayList<>();
        for (com.example.demo1.data.DiningTable serverTable : serverTables) {
            int number = serverTable.getNumber();
            com.example.demo1.data.Visit visit = serverTable.getVisit();
            TableInfoModel table = null;
            for (TableInfoModel existing : tables) {
                if (existing.getId() == number) {
                    table = existing;
                    break;
                }
            }
            if (table == null) {
                String name = "Bord " + (number < 10 ? "0" + number : number);
                table = new TableInfoModel(number, name, serverTable.getSeats() + " platser", "LEDIGT",
                        TableStatus.Ledig, serverTable.getSeats(), null, new ArrayList<>(), new ArrayList<>(),
                        false, false, null, "Dryck");
            }
            table.setSeats(serverTable.getSeats() + " platser");
            if (visit == null) {
                table.setVisitId(0);
                table.setStatus(TableStatus.Ledig);
                table.setStatusText("LEDIGT");
                table.setGuestCount(serverTable.getSeats());
                table.setBookingName(null);
                table.setAttentionMessage(null);
                table.getCartItems().clear();
                table.getSentOrders().clear();
                table.setDrinksSent(false);
                table.setFoodSent(false);
            } else {
                table.setVisitId(visit.getId());
                table.setGuestCount(visit.getGuests());
                table.setBookingName(visit.getGuestName());
                if (serverTable.getReadyFood().isEmpty()) {
                    table.setStatus(TableStatus.Upptagen);
                    table.setStatusText("UPPTAGET");
                    table.setAttentionMessage(null);
                } else {
                    table.setStatus(TableStatus.Attention);
                    table.setStatusText("NEEDS ATTENTION");
                    table.setAttentionMessage("Klart i köket: " + android.text.TextUtils.join(", ", serverTable.getReadyFood()));
                }
            }
            updated.add(table);
        }
        tables.clear();
        tables.addAll(updated);
    }

    /** Servitrisen har hämtat maten: servern slutar visa bordet som "Needs attention". */
    private void markFoodPickedUp(TableInfoModel table) {
        int visitId = table.getVisitId();
        table.setStatus(TableStatus.Upptagen);
        table.setStatusText("UPPTAGET");
        table.setAttentionMessage(null);
        renderTablesGrid();
        if (visitId == 0) return;
        ioExecutor.execute(() -> {
            try {
                orderRepository.pickedUp(visitId);
            } catch (Exception e) {
                Log.e(TAG, "Kunde inte markera maten som hämtad", e);
                mainHandler.post(() -> Toast.makeText(this,
                        "Kunde inte spara att maten är hämtad: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
            refreshTables();
        });
    }

    private String resolveApiUrl() {
        String configuredUrl = BuildConfig.RESTAURANT_API_URL;
        if (BuildConfig.RESTAURANT_API_URL_CONFIGURED) return configuredUrl;

        String deviceIdentity = (Build.MANUFACTURER + " " + Build.PRODUCT + " " + Build.DEVICE)
                .toLowerCase(java.util.Locale.ROOT);
        return deviceIdentity.contains("waydroid") ? WAYDROID_API_URL : configuredUrl;
    }

    private void initViews() {
        viewBordsOversikt = findViewById(R.id.viewBordsOversikt);
        viewBestallning = findViewById(R.id.viewBestallning);

        gridTables = findViewById(R.id.gridTables);
        txtTableSummary = findViewById(R.id.txtTableSummary);
        layoutBookings = findViewById(R.id.layoutBookings);
        txtBookingCount = findViewById(R.id.txtBookingCount);

        txtActiveTableName = findViewById(R.id.txtActiveTableName);
        txtActiveTableInfo = findViewById(R.id.txtActiveTableInfo);
        btnBackToTables = findViewById(R.id.btnBackToTables);

        stepDryck = findViewById(R.id.stepDryck);
        stepForratt = findViewById(R.id.stepForratt);
        stepVarmratt = findViewById(R.id.stepVarmratt);
        stepEfterratt = findViewById(R.id.stepEfterratt);

        txtStatusDryck = findViewById(R.id.txtStatusDryck);
        txtStatusForratt = findViewById(R.id.txtStatusForratt);
        txtStatusVarmratt = findViewById(R.id.txtStatusVarmratt);
        txtStatusEfterratt = findViewById(R.id.txtStatusEfterratt);

        txtStepDryck = findViewById(R.id.txtStepDryck);
        txtStepForratt = findViewById(R.id.txtStepForratt);
        txtStepVarmratt = findViewById(R.id.txtStepVarmratt);
        txtStepEfterratt = findViewById(R.id.txtStepEfterratt);
        txtNumberDryck = findViewById(R.id.txtNumberDryck);
        txtNumberForratt = findViewById(R.id.txtNumberForratt);
        txtNumberVarmratt = findViewById(R.id.txtNumberVarmratt);
        txtNumberEfterratt = findViewById(R.id.txtNumberEfterratt);

        txtCategoryTitle = findViewById(R.id.txtCategoryTitle);
        layoutMenuItems = findViewById(R.id.layoutMenuItems);
        progressMenu = findViewById(R.id.progressMenu);
        btnReloadMenu = findViewById(R.id.btnReloadMenu);

        layoutCartItems = findViewById(R.id.layoutCartItems);
        txtCartTotal = findViewById(R.id.txtCartTotal);
        btnSendOrder = findViewById(R.id.btnSendOrder);
        btnPay = findViewById(R.id.btnPay);
        btnOpenHelaNotan = findViewById(R.id.btnOpenHelaNotan);

        pillFilterAlla = findViewById(R.id.pillFilterAlla);
        pillFilterEjPlacerad = findViewById(R.id.pillFilterEjPlacerad);

        pillFilterAlla.setOnClickListener(v -> {
            bookingFilter = "Alla";
            pillFilterAlla.setBackgroundResource(R.drawable.bg_pill_dark_green);
            pillFilterAlla.setTextColor(Color.WHITE);
            pillFilterEjPlacerad.setBackgroundResource(R.drawable.bg_pill_gray);
            pillFilterEjPlacerad.setTextColor(Color.parseColor("#1D2421"));
            renderBookings();
        });

        pillFilterEjPlacerad.setOnClickListener(v -> {
            bookingFilter = "Ej placerad";
            pillFilterEjPlacerad.setBackgroundResource(R.drawable.bg_pill_dark_green);
            pillFilterEjPlacerad.setTextColor(Color.WHITE);
            pillFilterAlla.setBackgroundResource(R.drawable.bg_pill_gray);
            pillFilterAlla.setTextColor(Color.parseColor("#1D2421"));
            renderBookings();
        });

        btnBackToTables.setOnClickListener(v -> showBordsOversikt());

        stepDryck.setOnClickListener(v -> setCategory("Dryck"));
        stepForratt.setOnClickListener(v -> setCategory("Förrätt"));
        stepVarmratt.setOnClickListener(v -> setCategory("Varmrätt"));
        stepEfterratt.setOnClickListener(v -> setCategory("Efterrätt"));

        btnReloadMenu.setOnClickListener(v -> fetchMenu());
        btnSendOrder.setOnClickListener(v -> sendOrder());
        btnPay.setOnClickListener(v -> showPaymentDialog());
        btnOpenHelaNotan.setOnClickListener(v -> showHelaNotanDialog());
    }

    private BookingItemData selectedBooking = null;

    private void assignBookingToTable(BookingItemData booking, TableInfoModel table) {
        int tableId = table.getId();
        String name = booking.getName();
        int guests = booking.getGuests();
        ioExecutor.execute(() -> {
            try {
                com.example.demo1.data.Visit visit = orderRepository.openVisit(tableId, name, guests);
                orderRepository.placeBooking(booking.getId(), tableId, visit.getId());
                mainHandler.post(() -> {
                    if (isDestroyed()) return;
                    selectedBooking = null;
                    refreshTables();
                    Toast.makeText(this, booking.getName() + " tilldelades " + table.getName(), Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                Log.e(TAG, "Kunde inte tilldela bokningen till bordet", e);
                mainHandler.post(() -> {
                    if (isDestroyed()) return;
                    selectedBooking = null;
                    Toast.makeText(this, "Kunde inte spara bordsbesöket: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    renderBookings();
                    renderTablesGrid();
                });
            }
        });
    }

    private void renderTablesGrid() {
        gridTables.removeAllViews();
        int totalSeats = 0;
        for (TableInfoModel table : tables) {
            String seatText = table.getSeats();
            if (seatText == null) continue;
            int separator = seatText.indexOf(' ');
            if (separator <= 0) continue;
            try {
                totalSeats += Integer.parseInt(seatText.substring(0, separator));
            } catch (NumberFormatException ignored) {
                // Ignore malformed display values; table data still renders.
            }
        }
        txtTableSummary.setText(getString(R.string.table_summary, tables.size(), totalSeats));
        int px12 = dpToPx(12);
        int px8 = dpToPx(8);

        for (TableInfoModel table : tables) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(px12, px12, px12, px12);
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = dpToPx(110);
            params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1, 1f);
            params.setMargins(px8, px8, px8, px8);
            card.setLayoutParams(params);

            boolean isLedig = table.getStatus() == TableStatus.Ledig;
            boolean isHighlighted = isLedig && selectedBooking != null;

            if (isHighlighted) {
                card.setBackgroundResource(R.drawable.bg_rounded_card_ledig_highlight);
            } else if (isLedig) {
                card.setBackgroundResource(R.drawable.bg_rounded_card_ledig);
            } else if (table.getStatus() == TableStatus.Attention) {
                card.setBackgroundResource(R.drawable.bg_rounded_card_attention);
            } else {
                card.setBackgroundResource(R.drawable.bg_rounded_card_upptagen);
            }

            TextView nameView = new TextView(this);
            nameView.setText(table.getName());
            nameView.setTextSize(15);
            nameView.setTypeface(null, Typeface.BOLD);
            nameView.setTextColor(Color.parseColor("#1D2421"));

            LinearLayout bottomCol = new LinearLayout(this);
            bottomCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams bParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            bParams.topMargin = dpToPx(6);
            bottomCol.setLayoutParams(bParams);

            if (table.getBookingName() != null && !table.getBookingName().isEmpty()) {
                TextView bookingView = new TextView(this);
                bookingView.setText(table.getBookingName());
                bookingView.setTextSize(13);
                bookingView.setTypeface(null, Typeface.BOLD);
                bookingView.setTextColor(Color.parseColor("#2F4F3E"));
                bookingView.setSingleLine(true);
                bookingView.setEllipsize(android.text.TextUtils.TruncateAt.END);
                bottomCol.addView(bookingView);
            }

            TextView seatsView = new TextView(this);
            seatsView.setText(isHighlighted ? selectedBooking.getName() : table.getSeats());
            seatsView.setTextSize(12);
            seatsView.setTextColor(Color.parseColor(isHighlighted ? "#2F4F3E" : "#757575"));
            if (isHighlighted) seatsView.setTypeface(null, Typeface.BOLD);

            TextView statusView = new TextView(this);
            statusView.setText(isHighlighted ? "PLACERA HÄR" : table.getStatusText());
            statusView.setTextSize(11);
            statusView.setTypeface(null, Typeface.BOLD);
            statusView.setTextColor(Color.parseColor(isHighlighted ? "#2F4F3E" : "#1D2421"));

            bottomCol.addView(seatsView);
            bottomCol.addView(statusView);

            card.addView(nameView);
            card.addView(bottomCol);

            if (isLedig) {
                card.setOnDragListener((v, event) -> {
                    switch (event.getAction()) {
                        case DragEvent.ACTION_DRAG_STARTED:
                            card.setBackgroundResource(R.drawable.bg_rounded_card_ledig_highlight);
                            return true;
                        case DragEvent.ACTION_DRAG_ENTERED:
                            card.setBackgroundResource(R.drawable.bg_rounded_card_ledig_hover);
                            return true;
                        case DragEvent.ACTION_DRAG_LOCATION:
                            return true;
                        case DragEvent.ACTION_DRAG_EXITED:
                            card.setBackgroundResource(R.drawable.bg_rounded_card_ledig_highlight);
                            return true;
                        case DragEvent.ACTION_DROP:
                            Object localState = event.getLocalState();
                            if (localState instanceof BookingItemData) {
                                assignBookingToTable((BookingItemData) localState, table);
                            }
                            return true;
                        case DragEvent.ACTION_DRAG_ENDED:
                            card.setBackgroundResource(isHighlighted
                                    ? R.drawable.bg_rounded_card_ledig_highlight
                                    : R.drawable.bg_rounded_card_ledig);
                            return true;
                    }
                    return false;
                });
            }

            card.setOnClickListener(v -> {
                if (selectedBooking != null && isLedig) {
                    assignBookingToTable(selectedBooking, table);
                } else {
                    onTableClick(table);
                }
            });

            gridTables.addView(card);
        }
    }

    private void renderBookings() {
        layoutBookings.removeAllViews();

        int px14 = dpToPx(14);
        int px8 = dpToPx(8);
        int displayedBookingCount = 0;

        for (BookingItemData b : bookings) {
            boolean isAssigned = b.getTableNumber() != null;
            int assignedNumber = isAssigned ? b.getTableNumber() : 0;
            String assignedTableName = "Bord " + (assignedNumber < 10 ? "0" + assignedNumber : assignedNumber);

            if ("Ej placerad".equals(bookingFilter) && isAssigned) {
                continue;
            }
            displayedBookingCount++;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(px14, px14, px14, px14);

            boolean isSelected = (selectedBooking != null && selectedBooking.getId() == b.getId());
            if (isSelected) {
                row.setBackgroundResource(R.drawable.bg_item_border_selected);
            } else {
                row.setBackgroundResource(R.drawable.bg_item_border);
            }

            LinearLayout.LayoutParams rParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rParams.bottomMargin = px8;
            row.setLayoutParams(rParams);

            LinearLayout leftCol = new LinearLayout(this);
            leftCol.setOrientation(LinearLayout.VERTICAL);
            leftCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView name = new TextView(this);
            name.setText(b.getName());
            name.setTypeface(null, Typeface.BOLD);
            name.setTextSize(15);
            name.setTextColor(Color.parseColor("#1D2421"));

            TextView sub = new TextView(this);
            sub.setText(b.getTimeAndGuests());
            sub.setTextSize(12);
            sub.setTextColor(Color.parseColor(isSelected ? "#2F4F3E" : "#757575"));

            leftCol.addView(name);
            leftCol.addView(sub);

            TextView status = new TextView(this);
            status.setText(isAssigned ? assignedTableName : (isSelected ? "Vald ✓" : "Ej placerad"));
            status.setTextSize(12);
            status.setTypeface(null, Typeface.BOLD);
            status.setTextColor(Color.parseColor(isSelected ? "#2F4F3E" : "#1D2421"));

            row.addView(leftCol);
            row.addView(status);

            if (!isAssigned) {
                row.setOnClickListener(v -> {
                    if (selectedBooking != null && selectedBooking.getId() == b.getId()) {
                        selectedBooking = null;
                    } else {
                        selectedBooking = b;
                    }
                    renderBookings();
                    renderTablesGrid();
                });

                row.setLongClickable(true);
                row.setOnLongClickListener(v -> {
                    ClipData clipData = ClipData.newPlainText("booking_name", b.getName());
                    View.DragShadowBuilder shadowBuilder = new View.DragShadowBuilder(v);
                    return v.startDragAndDrop(clipData, shadowBuilder, b, 0);
                });
            }

            layoutBookings.addView(row);
        }
        txtBookingCount.setText(getString(R.string.booking_count, displayedBookingCount));
    }

    private void onTableClick(TableInfoModel table) {
        if (table.getStatus() == TableStatus.Ledig) {
            LinearLayout container = createDialogCard();

            TextView title = createDialogTitle(table.getName() + " är ledigt");
            TextView msg = createDialogSubtitle("Har gästen en befintlig bokning eller är det en drop-in (ej bokat)?");

            TextView btnBokat = createDialogButton("Ja, har bokat (Välj från lista)", true);
            TextView btnDropIn = createDialogButton("Nej, ej bokat (Drop-in)", false);
            TextView btnCancel = createDialogCancelButton("Avbryt");

            container.addView(title);
            container.addView(msg);
            container.addView(btnBokat);
            container.addView(btnDropIn);
            container.addView(btnCancel);

            android.app.Dialog dialog = createCustomDialog(container);

            btnBokat.setOnClickListener(v -> {
                dialog.dismiss();
                showBookingSelectDialog(table);
            });

            btnDropIn.setOnClickListener(v -> {
                dialog.dismiss();
                btnDropIn.setEnabled(false);
                ioExecutor.execute(() -> {
                    try {
                        com.example.demo1.data.Visit visit = orderRepository.openVisit(table.getId(), "Walk-in", 1);
                        mainHandler.post(() -> {
                            if (isDestroyed()) return;
                            table.setStatus(TableStatus.Upptagen);
                            table.setStatusText("UPPTAGET");
                            table.setBookingName(visit.getGuestName());
                            table.setGuestCount(visit.getGuests());
                            openBestallning(table);
                            refreshTables();
                        });
                    } catch (Exception e) {
                        Log.e(TAG, "Kunde inte spara drop-in-besöket", e);
                        mainHandler.post(() -> {
                            if (isDestroyed()) return;
                            Toast.makeText(this, "Kunde inte spara drop-in-besöket: " + e.getMessage(), Toast.LENGTH_LONG).show();
                            refreshTables();
                        });
                    }
                });
            });

            btnCancel.setOnClickListener(v -> dialog.dismiss());

            dialog.show();
        } else if (table.getStatus() == TableStatus.Attention) {
            LinearLayout container = createDialogCard();

            TextView badge = new TextView(this);
            badge.setText("NEEDS ATTENTION");
            badge.setTextSize(12);
            badge.setTypeface(null, Typeface.BOLD);
            badge.setTextColor(Color.parseColor("#8C6D1F"));
            badge.setBackgroundResource(R.drawable.bg_badge_attention);
            badge.setPadding(dpToPx(12), dpToPx(4), dpToPx(12), dpToPx(4));
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            badgeParams.bottomMargin = dpToPx(12);
            badge.setLayoutParams(badgeParams);

            TextView title = createDialogTitle(table.getName());
            TextView msg = createDialogSubtitle(table.getAttentionMessage() != null ? table.getAttentionMessage() : "Order redo att hämtas i köket.");

            TextView btnDone = createDialogButton("Maten är hämtad (Ändra till Upptagen)", true);
            TextView btnOpen = createDialogButton("Öppna bordets beställning", false);
            TextView btnCancel = createDialogCancelButton("Stäng");

            container.addView(badge);
            container.addView(title);
            container.addView(msg);
            container.addView(btnDone);
            container.addView(btnOpen);
            container.addView(btnCancel);

            android.app.Dialog dialog = createCustomDialog(container);

            btnDone.setOnClickListener(v -> {
                dialog.dismiss();
                markFoodPickedUp(table);
            });

            btnOpen.setOnClickListener(v -> {
                dialog.dismiss();
                openBestallning(table);
            });

            btnCancel.setOnClickListener(v -> dialog.dismiss());

            dialog.show();
        } else {
            openBestallning(table);
        }
    }

    private void showBookingSelectDialog(TableInfoModel table) {
        LinearLayout container = createDialogCard();

        TextView title = createDialogTitle("Välj bokning för " + table.getName());
        TextView sub = createDialogSubtitle("Välj gäst från dagens bokningslista:");
        container.addView(title);
        container.addView(sub);

        List<BookingItemData> unplaced = new ArrayList<>();
        for (BookingItemData booking : bookings) {
            if (booking.getTableNumber() == null) unplaced.add(booking);
        }
        if (unplaced.isEmpty()) sub.setText("Inga oplacerade bokningar i dag.");

        LinearLayout listLayout = new LinearLayout(this);
        listLayout.setOrientation(LinearLayout.VERTICAL);

        android.app.Dialog dialog = createCustomDialog(container);

        for (BookingItemData b : unplaced) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dpToPx(14), dpToPx(14), dpToPx(14), dpToPx(14));
            row.setBackgroundResource(R.drawable.bg_item_border);
            LinearLayout.LayoutParams rParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rParams.bottomMargin = dpToPx(8);
            row.setLayoutParams(rParams);

            LinearLayout leftCol = new LinearLayout(this);
            leftCol.setOrientation(LinearLayout.VERTICAL);
            leftCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView name = new TextView(this);
            name.setText(b.getName());
            name.setTypeface(null, Typeface.BOLD);
            name.setTextSize(15);
            name.setTextColor(Color.parseColor("#1D2421"));

            TextView info = new TextView(this);
            info.setText(b.getTimeAndGuests());
            info.setTextSize(12);
            info.setTextColor(Color.parseColor("#757575"));

            leftCol.addView(name);
            leftCol.addView(info);

            TextView btnSelect = new TextView(this);
            btnSelect.setText("Välj");
            btnSelect.setTextSize(13);
            btnSelect.setTypeface(null, Typeface.BOLD);
            btnSelect.setTextColor(Color.WHITE);
            btnSelect.setBackgroundResource(R.drawable.bg_pill_green);
            btnSelect.setPadding(dpToPx(16), dpToPx(6), dpToPx(16), dpToPx(6));

            row.addView(leftCol);
            row.addView(btnSelect);

            row.setOnClickListener(v -> {
                dialog.dismiss();
                assignBookingToTable(b, table);
            });

            listLayout.addView(row);
        }

        container.addView(listLayout);

        TextView btnCancel = createDialogCancelButton("Avbryt");
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        container.addView(btnCancel);

        dialog.show();
    }

    private void openBestallning(TableInfoModel table) {
        activeTable = table;
        viewBordsOversikt.setVisibility(View.GONE);
        viewBestallning.setVisibility(View.VISIBLE);

        txtActiveTableName.setText(table.getName());
        txtActiveTableInfo.setText(table.getGuestCount() + " gäster" + (table.getBookingName() != null ? " · " + table.getBookingName() : ""));

        setCategory("Dryck");
        renderCart();

        ioExecutor.execute(() -> {
            try {
                com.example.demo1.data.Visit visit = orderRepository.activeVisit(table.getId());
                if (visit == null) return;
                com.example.demo1.data.VisitBill bill = orderRepository.bill(visit.getId());
                List<CartItem> savedOrders = new ArrayList<>();
                for (com.example.demo1.data.ConfirmedOrder order : bill.getOrders()) {
                    for (com.example.demo1.data.ConfirmedLine line : order.getLines()) {
                        Map<String, String> options = new HashMap<>();
                        if (line.getTemperature() != null) options.put("Stekgrad", line.getTemperature());
                        if (line.getSide() != null) options.put("Tillbehör", line.getSide());
                        savedOrders.add(new CartItem("server-" + line.getId(), line.getName(), "", line.getPrice(),
                                line.getQuantity(), line.getCategory(), options, line.getComment(), line.getDishId()));
                    }
                }
                mainHandler.post(() -> {
                    if (activeTable == table) {
                        table.getSentOrders().clear();
                        table.getSentOrders().addAll(savedOrders);
                        renderCart();
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Kunde inte läsa sparade beställningar från Payara", e);
                mainHandler.post(() -> Toast.makeText(this, "Kunde inte läsa sparade beställningar: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void showBordsOversikt() {
        viewBestallning.setVisibility(View.GONE);
        viewBordsOversikt.setVisibility(View.VISIBLE);
        renderTablesGrid();
    }

    private void setCategory(String category) {
        currentCategory = category;
        txtCategoryTitle.setText(category);
        updateCategoryCards();
        renderMenuItems();
    }

    private void updateCategoryCards() {
        updateCategoryCard("Dryck", stepDryck, txtStatusDryck, txtStepDryck, txtNumberDryck);
        updateCategoryCard("Förrätt", stepForratt, txtStatusForratt, txtStepForratt, txtNumberForratt);
        updateCategoryCard("Varmrätt", stepVarmratt, txtStatusVarmratt, txtStepVarmratt, txtNumberVarmratt);
        updateCategoryCard("Efterrätt", stepEfterratt, txtStatusEfterratt, txtStepEfterratt, txtNumberEfterratt);
    }

    private void updateCategoryCard(String category, LinearLayout card, TextView statusView, TextView titleView, TextView numberView) {
        boolean isSelected = category.equals(currentCategory);
        resetStepCard(card, statusView, titleView, numberView, isSelected);
        int quantity = categoryQuantity(category);
        if (quantity > 0) {
            statusView.setText(quantity + (quantity == 1 ? " vara" : " varor"));
        }
    }

    private int categoryQuantity(String category) {
        if (activeTable == null) return 0;
        int quantity = 0;
        for (CartItem item : activeTable.getCartItems()) {
            if (category.equals(item.getCategory())) quantity += item.getQuantity();
        }
        for (CartItem item : activeTable.getSentOrders()) {
            if (category.equals(item.getCategory())) quantity += item.getQuantity();
        }
        return quantity;
    }

    private void resetStepCard(LinearLayout card, TextView statusView, TextView titleView, TextView numberView, boolean isSelected) {
        if (isSelected) {
            card.setBackgroundResource(R.drawable.bg_step_card_selected);
            statusView.setText("Pågår");
            statusView.setTextColor(Color.parseColor("#CCFFFFFF"));
            titleView.setTextColor(Color.WHITE);
            numberView.setTextColor(Color.parseColor("#CCFFFFFF"));
        } else {
            card.setBackgroundResource(R.drawable.bg_step_card_unselected);
            statusView.setText("Nästa steg");
            statusView.setTextColor(Color.parseColor("#757575"));
            titleView.setTextColor(Color.parseColor("#1D2421"));
            numberView.setTextColor(Color.parseColor("#757575"));
        }
    }

    private void fetchMenu() {
        progressMenu.setVisibility(View.VISIBLE);
        fetchMenuFromPayaraRepository();
    }

    private void fetchMenuFromPayaraRepository() {
        ioExecutor.execute(() -> {
            try {
                List<MenuDish> menu = menuRepository.getMenu();
                mainHandler.post(() -> {
                    if (isDestroyed()) return;
                    progressMenu.setVisibility(View.GONE);
                    fetchedMenuDishes.clear();
                    fetchedMenuDishes.addAll(menu);
                    menuLoadError = null;
                    renderMenuItems();
                });
            } catch (Exception e) {
                Log.e(TAG, "Kunde inte hämta menyn från Payara", e);
                mainHandler.post(() -> {
                    if (isDestroyed()) return;
                    progressMenu.setVisibility(View.GONE);
                    menuLoadError = e.getMessage();
                    if (fetchedMenuDishes.isEmpty()) renderMenuItems();
                    Toast.makeText(this, "Kunde inte hämta menyn från Payara: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void renderMenuItems() {
        layoutMenuItems.removeAllViews();
        if (fetchedMenuDishes.isEmpty()) {
            TextView emptyState = new TextView(this);
            emptyState.setText(menuLoadError == null ? "Menyn är tom." : "Menyn kunde inte hämtas: " + menuLoadError);
            emptyState.setTextSize(14);
            emptyState.setTextColor(Color.parseColor("#757575"));
            layoutMenuItems.addView(emptyState);
            return;
        }

        List<MenuDish> categoryDishes = new ArrayList<>();
        for (MenuDish d : fetchedMenuDishes) {
            if (currentCategory.equals(d.getCategory())) categoryDishes.add(d);
        }

        int px16 = dpToPx(16);
        int px12 = dpToPx(12);

        for (MenuDish dish : categoryDishes) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setPadding(px16, px16, px16, px16);
            card.setBackgroundResource(R.drawable.bg_rounded_card_white);
            card.setElevation(dpToPx(1));
            LinearLayout.LayoutParams cParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cParams.bottomMargin = px12;
            card.setLayoutParams(cParams);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView title = new TextView(this);
            title.setText(dish.getName());
            title.setTextSize(16);
            title.setTypeface(null, Typeface.BOLD);
            title.setTextColor(Color.parseColor("#1D2421"));

            TextView desc = new TextView(this);
            desc.setText(dish.getDescription());
            desc.setTextSize(13);
            desc.setTextColor(Color.parseColor("#757575"));

            TextView price = new TextView(this);
            price.setText(dish.getPrice() + " kr");
            price.setTextSize(16);
            price.setTypeface(null, Typeface.BOLD);
            price.setTextColor(Color.parseColor("#1D2421"));

            textCol.addView(title);
            textCol.addView(desc);
            textCol.addView(price);

            TextView btnAdd = new TextView(this);
            btnAdd.setText("+");
            btnAdd.setTextSize(20);
            btnAdd.setTypeface(null, Typeface.BOLD);
            btnAdd.setGravity(Gravity.CENTER);
            btnAdd.setTextColor(Color.parseColor("#1D2421"));
            btnAdd.setBackgroundResource(R.drawable.bg_btn_icon_gray);
            LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(dpToPx(40), dpToPx(40));
            addParams.gravity = Gravity.CENTER_VERTICAL;
            btnAdd.setLayoutParams(addParams);

            btnAdd.setOnClickListener(v -> showCustomizeDialog(dish));

            card.addView(textCol);
            card.addView(btnAdd);

            layoutMenuItems.addView(card);
        }
    }

    private void showCustomizeDialog(MenuDish dish) {
        LinearLayout container = createDialogCard();

        TextView title = createDialogTitle("Anpassa: " + dish.getName());
        TextView desc = createDialogSubtitle(dish.getDescription());
        container.addView(title);
        container.addView(desc);

        final String[] selectedStek = {dish.getTemperatures().isEmpty() ? null : dish.getTemperatures().get(0)};
        final String[] selectedTillbehor = {dish.getSides().isEmpty() ? null : dish.getSides().get(0)};

        if (!dish.getTemperatures().isEmpty()) {
            TextView stekTitle = new TextView(this);
            stekTitle.setText("Välj stekgrad");
            stekTitle.setTypeface(null, Typeface.BOLD);
            stekTitle.setTextSize(14);
            stekTitle.setTextColor(Color.parseColor("#1D2421"));
            container.addView(stekTitle);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dpToPx(8), 0, dpToPx(16));
            for (String t : dish.getTemperatures()) {
                TextView pill = new TextView(this);
                pill.setText(t);
                pill.setPadding(dpToPx(14), dpToPx(8), dpToPx(14), dpToPx(8));
                pill.setBackgroundResource(t.equals(selectedStek[0]) ? R.drawable.bg_pill_dark_green : R.drawable.bg_pill_gray);
                pill.setTextColor(t.equals(selectedStek[0]) ? Color.WHITE : Color.parseColor("#1D2421"));
                pill.setTypeface(null, Typeface.BOLD);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                p.setMargins(0, 0, dpToPx(8), 0);
                pill.setLayoutParams(p);
                pill.setOnClickListener(v -> {
                    selectedStek[0] = t;
                    for (int i = 0; i < row.getChildCount(); i++) {
                        TextView child = (TextView) row.getChildAt(i);
                        boolean isIt = t.equals(child.getText().toString());
                        child.setBackgroundResource(isIt ? R.drawable.bg_pill_dark_green : R.drawable.bg_pill_gray);
                        child.setTextColor(isIt ? Color.WHITE : Color.parseColor("#1D2421"));
                    }
                });
                row.addView(pill);
            }
            container.addView(row);
        }

        if (!dish.getSides().isEmpty()) {
            TextView sideTitle = new TextView(this);
            sideTitle.setText("Välj tillbehör");
            sideTitle.setTypeface(null, Typeface.BOLD);
            sideTitle.setTextSize(14);
            sideTitle.setTextColor(Color.parseColor("#1D2421"));
            container.addView(sideTitle);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dpToPx(8), 0, dpToPx(16));
            for (String s : dish.getSides()) {
                TextView pill = new TextView(this);
                pill.setText(s);
                pill.setPadding(dpToPx(14), dpToPx(8), dpToPx(14), dpToPx(8));
                pill.setBackgroundResource(s.equals(selectedTillbehor[0]) ? R.drawable.bg_pill_dark_green : R.drawable.bg_pill_gray);
                pill.setTextColor(s.equals(selectedTillbehor[0]) ? Color.WHITE : Color.parseColor("#1D2421"));
                pill.setTypeface(null, Typeface.BOLD);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                p.setMargins(0, 0, dpToPx(8), 0);
                pill.setLayoutParams(p);
                pill.setOnClickListener(v -> {
                    selectedTillbehor[0] = s;
                    for (int i = 0; i < row.getChildCount(); i++) {
                        TextView child = (TextView) row.getChildAt(i);
                        boolean isIt = s.equals(child.getText().toString());
                        child.setBackgroundResource(isIt ? R.drawable.bg_pill_dark_green : R.drawable.bg_pill_gray);
                        child.setTextColor(isIt ? Color.WHITE : Color.parseColor("#1D2421"));
                    }
                });
                row.addView(pill);
            }
            container.addView(row);
        }

        TextView comTitle = new TextView(this);
        comTitle.setText("Kommentar / Allergier");
        comTitle.setTypeface(null, Typeface.BOLD);
        comTitle.setTextSize(14);
        comTitle.setTextColor(Color.parseColor("#1D2421"));
        container.addView(comTitle);

        EditText input = new EditText(this);
        input.setHint("t.ex. Glutenfri, laktosintolerans...");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setBackgroundResource(R.drawable.bg_input_field);
        input.setPadding(dpToPx(14), dpToPx(12), dpToPx(14), dpToPx(12));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        inputParams.topMargin = dpToPx(8);
        inputParams.bottomMargin = dpToPx(16);
        input.setLayoutParams(inputParams);
        container.addView(input);

        TextView btnAdd = createDialogButton("Lägg till i kvitto", true);
        TextView btnCancel = createDialogCancelButton("Avbryt");

        container.addView(btnAdd);
        container.addView(btnCancel);

        android.app.Dialog dialog = createCustomDialog(container);

        btnAdd.setOnClickListener(v -> {
            dialog.dismiss();
            String comment = input.getText().toString().trim();
            addToCart(dish, selectedStek[0], selectedTillbehor[0], comment);
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private void addToCart(MenuDish dish, String stekgrad, String tillbehor, String comment) {
        if (activeTable == null) return;

        Map<String, String> options = new HashMap<>();
        if (stekgrad != null) options.put("Stekgrad", stekgrad);
        if (tillbehor != null) options.put("Tillbehör", tillbehor);

        CartItem existing = null;
        for (CartItem item : activeTable.getCartItems()) {
            if (item.getDishId() == dish.getId() && item.getOptions().equals(options) && item.getComment().equals(comment)) {
                existing = item;
                break;
            }
        }

        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + 1);
        } else {
            CartItem newItem = new CartItem(
                    UUID.randomUUID().toString(),
                    dish.getName(),
                    dish.getDescription(),
                    dish.getPrice(),
                    1,
                    dish.getCategory(),
                    options,
                    comment,
                    dish.getId()
            );
            activeTable.getCartItems().add(newItem);
        }

        renderCart();
        Toast.makeText(this, dish.getName() + " tillagd", Toast.LENGTH_SHORT).show();
    }

    private void renderCart() {
        layoutCartItems.removeAllViews();
        if (activeTable == null) return;

        int px10 = dpToPx(10);
        int px6 = dpToPx(6);

        int totalSum = 0;
        for (CartItem item : activeTable.getCartItems()) {
            int itemTotal = item.getPrice() * item.getQuantity();
            totalSum += itemTotal;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setPadding(px10, px10, px10, px10);
            card.setBackgroundResource(R.drawable.bg_item_border);
            LinearLayout.LayoutParams cParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cParams.bottomMargin = px6;
            card.setLayoutParams(cParams);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView title = new TextView(this);
            title.setText(item.getTitle());
            title.setTypeface(null, Typeface.BOLD);
            title.setTextSize(14);
            title.setTextColor(Color.parseColor("#1D2421"));
            textCol.addView(title);

            if (!item.getOptions().isEmpty()) {
                StringBuilder optSb = new StringBuilder();
                for (Map.Entry<String, String> entry : item.getOptions().entrySet()) {
                    if (optSb.length() > 0) optSb.append(" · ");
                    optSb.append(entry.getKey()).append(": ").append(entry.getValue());
                }
                TextView optView = new TextView(this);
                optView.setText(optSb.toString());
                optView.setTextSize(11);
                optView.setTextColor(Color.parseColor("#757575"));
                textCol.addView(optView);
            }

            if (!item.getComment().isEmpty()) {
                TextView comView = new TextView(this);
                comView.setText("Obs: " + item.getComment());
                comView.setTextSize(11);
                comView.setTypeface(null, Typeface.BOLD);
                comView.setTextColor(Color.parseColor("#B35900"));
                textCol.addView(comView);
            }

            TextView price = new TextView(this);
            price.setText(itemTotal + " kr");
            price.setTextSize(12);
            price.setTypeface(null, Typeface.BOLD);
            price.setTextColor(Color.parseColor("#1D2421"));
            textCol.addView(price);

            LinearLayout ctrlRow = new LinearLayout(this);
            ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
            ctrlRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView btnMinus = createCartButton("-", R.drawable.bg_btn_icon_gray, Color.parseColor("#1D2421"));
            btnMinus.setOnClickListener(v -> {
                if (item.getQuantity() > 1) {
                    item.setQuantity(item.getQuantity() - 1);
                } else {
                    activeTable.getCartItems().remove(item);
                }
                renderCart();
            });

            TextView qView = new TextView(this);
            qView.setText(String.valueOf(item.getQuantity()));
            qView.setTypeface(null, Typeface.BOLD);
            qView.setTextSize(14);
            qView.setPadding(dpToPx(6), 0, dpToPx(6), 0);

            TextView btnPlus = createCartButton("+", R.drawable.bg_btn_icon_gray, Color.parseColor("#1D2421"));
            btnPlus.setOnClickListener(v -> {
                item.setQuantity(item.getQuantity() + 1);
                renderCart();
            });

            TextView btnRemove = createCartButton("×", R.drawable.bg_btn_icon_red, Color.RED);
            btnRemove.setOnClickListener(v -> {
                activeTable.getCartItems().remove(item);
                renderCart();
            });

            ctrlRow.addView(btnMinus);
            ctrlRow.addView(qView);
            ctrlRow.addView(btnPlus);
            ctrlRow.addView(btnRemove);

            card.addView(textCol);
            card.addView(ctrlRow);

            layoutCartItems.addView(card);
        }

        txtCartTotal.setText(totalSum + " kr");
        updateCategoryCards();
    }

    private TextView createCartButton(String text, int bgRes, int textColor) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextSize(14);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setTextColor(textColor);
        btn.setBackgroundResource(bgRes);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dpToPx(28), dpToPx(28));
        p.setMargins(0, 0, dpToPx(4), 0);
        btn.setLayoutParams(p);
        return btn;
    }

    private void sendOrder() {
        if (activeTable == null || activeTable.getCartItems().isEmpty()) {
            Toast.makeText(this, "Varukorgen är tom", Toast.LENGTH_SHORT).show();
            return;
        }

        TableInfoModel table = activeTable;
        List<CartItem> items = new ArrayList<>(table.getCartItems());
        btnSendOrder.setEnabled(false);
        ioExecutor.execute(() -> {
            try {
                com.example.demo1.data.Visit visit = orderRepository.activeVisit(table.getId());
                if (visit == null) {
                    visit = orderRepository.openVisit(table.getId(), table.getBookingName(), table.getGuestCount());
                }
                JSONArray lines = new JSONArray();
                for (CartItem item : items) {
                    JSONObject line = new JSONObject()
                            .put("rattId", item.getDishId())
                            .put("antal", item.getQuantity())
                            .put("stekgrad", item.getOptions().get("Stekgrad") != null ? item.getOptions().get("Stekgrad") : JSONObject.NULL)
                            .put("tillbehor", item.getOptions().get("Tillbehör") != null ? item.getOptions().get("Tillbehör") : JSONObject.NULL)
                            .put("kommentar", item.getComment());
                    lines.put(line);
                }
                JSONObject payload = new JSONObject()
                        .put("requestId", UUID.randomUUID().toString())
                        .put("rader", lines);
                orderRepository.send(new com.example.demo1.data.PendingOrder(visit.getId(), payload.toString()));
                mainHandler.post(() -> {
                    btnSendOrder.setEnabled(true);
                    if (activeTable == table) {
                        table.getSentOrders().addAll(items);
                        table.getCartItems().removeAll(items);
                        renderCart();
                        Toast.makeText(this, "Beställning sparad och skickad till köket!", Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Beställningen kunde inte sparas till Payara", e);
                mainHandler.post(() -> {
                    btnSendOrder.setEnabled(true);
                    Toast.makeText(this, "Beställningen kunde inte sparas: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void showPaymentDialog() {
        if (activeTable == null) return;

        TableInfoModel table = activeTable;
        List<CartItem> billItems = new ArrayList<>(table.getSentOrders());
        boolean hasUnsentItems = !table.getCartItems().isEmpty();
        if (billItems.isEmpty() && !hasUnsentItems) {
            Toast.makeText(this, "Notan är tom", Toast.LENGTH_SHORT).show();
            return;
        }

        long total = 0;
        List<Integer> remaining = new ArrayList<>();
        List<Integer> selected = new ArrayList<>();
        for (CartItem item : billItems) {
            total += (long) item.getPrice() * item.getQuantity();
            remaining.add(item.getQuantity());
            selected.add(0);
        }
        final long billTotal = total;

        LinearLayout container = createDialogCard();
        container.addView(createDialogTitle("Betala · " + table.getName()));
        String guest = table.getBookingName() != null ? table.getBookingName() : "Gäst";
        container.addView(createDialogSubtitle(guest + " · hela notan"));

        TextView totalView = new TextView(this);
        totalView.setText("Hela notan: " + billTotal + " kr");
        totalView.setTextSize(18);
        totalView.setTypeface(null, Typeface.BOLD);
        totalView.setTextColor(Color.parseColor("#1D2421"));
        container.addView(totalView);

        TextView personLabel = createDialogSubtitle("Person 1: markera varorna som personen betalar");
        container.addView(personLabel);

        android.widget.ScrollView billScroll = new android.widget.ScrollView(this);
        billScroll.setFillViewport(false);
        billScroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(240)));
        LinearLayout billList = new LinearLayout(this);
        billList.setOrientation(LinearLayout.VERTICAL);
        billScroll.addView(billList);
        container.addView(billScroll);

        TextView selectionTotal = new TextView(this);
        selectionTotal.setTextSize(16);
        selectionTotal.setTypeface(null, Typeface.BOLD);
        selectionTotal.setTextColor(Color.parseColor("#2F4F3E"));
        selectionTotal.setPadding(0, dpToPx(8), 0, dpToPx(8));
        container.addView(selectionTotal);

        TextView progress = createDialogSubtitle("");
        container.addView(progress);

        TextView btnPaySelected = createDialogButton("Betala valda varor", true);
        TextView btnFinish = createDialogButton("Alla varor betalda · avsluta besöket", true);
        TextView btnClose = createDialogCancelButton("Stäng");
        container.addView(btnPaySelected);
        container.addView(btnFinish);
        container.addView(btnClose);

        final int[] payerNumber = {1};
        Runnable[] render = new Runnable[1];
        Runnable update = () -> {
            boolean allPaid = true;
            int unitsLeft = 0;
            long amountLeft = 0;
            long selectedAmount = 0;
            int selectedUnits = 0;
            for (int i = 0; i < billItems.size(); i++) {
                CartItem item = billItems.get(i);
                int left = remaining.get(i);
                int picked = selected.get(i);
                if (left > 0) allPaid = false;
                unitsLeft += left;
                amountLeft += (long) left * item.getPrice();
                selectedUnits += picked;
                selectedAmount += (long) picked * item.getPrice();
            }
            selectionTotal.setText("Valda varor: " + selectedUnits + " st · " + selectedAmount + " kr");
            progress.setText(allPaid
                    ? "Hela notan är betald."
                    : "Kvar på notan: " + unitsLeft + " varor · " + amountLeft + " kr");
            personLabel.setText(allPaid
                    ? "Alla varor är betalda"
                    : "Person " + payerNumber[0] + ": markera varorna som personen betalar");
            boolean canPay = selectedUnits > 0 && !allPaid;
            btnPaySelected.setEnabled(canPay);
            btnPaySelected.setAlpha(canPay ? 1f : 0.5f);
            boolean canFinish = allPaid && !hasUnsentItems;
            btnFinish.setEnabled(canFinish);
            btnFinish.setAlpha(canFinish ? 1f : 0.5f);
        };
        render[0] = () -> {
            billList.removeAllViews();
            for (int i = 0; i < billItems.size(); i++) {
                final int index = i;
                CartItem item = billItems.get(i);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dpToPx(8), dpToPx(6), dpToPx(8), dpToPx(6));
                row.setBackgroundResource(R.drawable.bg_item_border);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rowParams.bottomMargin = dpToPx(5);
                row.setLayoutParams(rowParams);

                android.widget.CheckBox checkBox = new android.widget.CheckBox(this);
                int left = remaining.get(i);
                int picked = selected.get(i);
                String state = left == 0 ? " · betald" : " · kvar " + left;
                checkBox.setText(item.getTitle() + " · " + item.getPrice() + " kr/st" + state);
                checkBox.setTextSize(14);
                checkBox.setTypeface(null, Typeface.BOLD);
                checkBox.setTextColor(Color.parseColor("#1D2421"));
                checkBox.setChecked(left > 0 && picked == left);
                checkBox.setEnabled(left > 0);
                checkBox.setOnCheckedChangeListener((button, checked) -> {
                    selected.set(index, checked ? remaining.get(index) : 0);
                    render[0].run();
                });
                row.addView(checkBox);

                StringBuilder details = new StringBuilder(item.getCategory())
                        .append(" · ").append(picked).append(" valda av ").append(item.getQuantity());
                for (Map.Entry<String, String> option : item.getOptions().entrySet()) {
                    details.append(" · ").append(option.getValue());
                }
                if (!item.getComment().isEmpty()) details.append(" · Obs: ").append(item.getComment());
                TextView detail = new TextView(this);
                detail.setText(details.toString());
                detail.setTextSize(12);
                detail.setTextColor(Color.parseColor("#757575"));
                row.addView(detail);

                LinearLayout controls = new LinearLayout(this);
                controls.setOrientation(LinearLayout.HORIZONTAL);
                controls.setGravity(Gravity.CENTER_VERTICAL);
                TextView minus = createSplitControlButton("−");
                TextView quantity = new TextView(this);
                quantity.setText(String.valueOf(picked));
                quantity.setGravity(Gravity.CENTER);
                quantity.setTypeface(null, Typeface.BOLD);
                quantity.setTextColor(Color.parseColor("#1D2421"));
                quantity.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(44), dpToPx(40)));
                TextView plus = createSplitControlButton("+");
                minus.setEnabled(picked > 0);
                plus.setEnabled(picked < left);
                minus.setAlpha(minus.isEnabled() ? 1f : 0.4f);
                plus.setAlpha(plus.isEnabled() ? 1f : 0.4f);
                minus.setOnClickListener(v -> {
                    selected.set(index, Math.max(0, selected.get(index) - 1));
                    render[0].run();
                });
                plus.setOnClickListener(v -> {
                    selected.set(index, Math.min(remaining.get(index), selected.get(index) + 1));
                    render[0].run();
                });
                controls.addView(minus);
                controls.addView(quantity);
                controls.addView(plus);
                row.addView(controls);
                billList.addView(row);
            }
            if (billItems.isEmpty()) {
                billList.addView(createDialogSubtitle("Inga skickade varor finns på notan ännu."));
            }
            update.run();
        };
        render[0].run();

        if (hasUnsentItems) {
            container.addView(createDialogSubtitle(
                    "Varukorgen har oskickade varor. Skicka dem till köket innan besöket kan avslutas."));
        }

        android.app.Dialog dialog = createCustomDialog(container);
        btnPaySelected.setOnClickListener(v -> {
            boolean paidSomething = false;
            for (int i = 0; i < billItems.size(); i++) {
                int count = selected.get(i);
                if (count > 0) {
                    remaining.set(i, remaining.get(i) - count);
                    selected.set(i, 0);
                    paidSomething = true;
                }
            }
            if (!paidSomething) return;
            payerNumber[0]++;
            render[0].run();
        });
        btnFinish.setOnClickListener(v -> {
            boolean allPaid = true;
            for (int count : remaining) if (count > 0) allPaid = false;
            if (!allPaid || hasUnsentItems) return;
            btnFinish.setEnabled(false);
            ioExecutor.execute(() -> {
                try {
                    com.example.demo1.data.Visit visit = orderRepository.activeVisit(table.getId());
                    if (visit == null) throw new IllegalStateException("Det finns inget aktivt besök för bordet.");
                    orderRepository.close(visit.getId());
                    mainHandler.post(() -> {
                        dialog.dismiss();
                        table.setStatus(TableStatus.Ledig);
                        table.setStatusText("LEDIGT");
                        table.setBookingName(null);
                        table.getSentOrders().clear();
                        table.getCartItems().clear();
                        showBordsOversikt();
                        refreshTables();
                        Toast.makeText(this, "Besöket avslutat.", Toast.LENGTH_SHORT).show();
                    });
                } catch (Exception e) {
                    Log.e(TAG, "Kunde inte avsluta besöket i Payara", e);
                    mainHandler.post(() -> {
                        btnFinish.setEnabled(true);
                        String message = e instanceof com.example.demo1.data.HttpStatusException
                                ? ((com.example.demo1.data.HttpStatusException) e).getServerMessage()
                                : e.getMessage();
                        Toast.makeText(this, "Kunde inte avsluta besöket: " + message, Toast.LENGTH_LONG).show();
                    });
                }
            });
        });
        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void showPaymentDialogLegacy() {
        if (activeTable == null) return;

        TableInfoModel table = activeTable;
        List<CartItem> billItems = new ArrayList<>(table.getSentOrders());
        if (billItems.isEmpty() && table.getCartItems().isEmpty()) {
            Toast.makeText(this, "Notan är tom", Toast.LENGTH_SHORT).show();
            return;
        }

        long total = 0;
        for (CartItem item : billItems) {
            total += (long) item.getPrice() * item.getQuantity();
        }
        final long billTotal = total;

        LinearLayout container = createDialogCard();
        container.addView(createDialogTitle("Betala · " + table.getName()));

        String guest = table.getBookingName() != null ? table.getBookingName() : "Gäst";
        container.addView(createDialogSubtitle(guest + " · hela notan"));

        android.widget.ScrollView billScroll = new android.widget.ScrollView(this);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(160));
        billScroll.setLayoutParams(scrollParams);

        LinearLayout billList = new LinearLayout(this);
        billList.setOrientation(LinearLayout.VERTICAL);
        for (CartItem item : billItems) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dpToPx(10), dpToPx(8), dpToPx(10), dpToPx(8));
            row.setBackgroundResource(R.drawable.bg_item_border);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin = dpToPx(6);
            row.setLayoutParams(rowParams);

            TextView title = new TextView(this);
            title.setText(item.getQuantity() + "× " + item.getTitle());
            title.setTextSize(14);
            title.setTypeface(null, Typeface.BOLD);
            title.setTextColor(Color.parseColor("#1D2421"));
            row.addView(title);

            StringBuilder details = new StringBuilder(item.getCategory());
            for (Map.Entry<String, String> option : item.getOptions().entrySet()) {
                details.append(" · ").append(option.getValue());
            }
            if (!item.getComment().isEmpty()) {
                details.append(" · Obs: ").append(item.getComment());
            }
            TextView detail = new TextView(this);
            detail.setText(details.toString());
            detail.setTextSize(12);
            detail.setTextColor(Color.parseColor("#757575"));
            row.addView(detail);

            TextView price = new TextView(this);
            price.setText((long) item.getPrice() * item.getQuantity() + " kr");
            price.setTextSize(13);
            price.setTypeface(null, Typeface.BOLD);
            price.setTextColor(Color.parseColor("#1D2421"));
            row.addView(price);
            billList.addView(row);
        }
        billScroll.addView(billList);
        container.addView(billScroll);

        TextView totalView = new TextView(this);
        totalView.setText("Totalt: " + total + " kr");
        totalView.setTextSize(18);
        totalView.setTypeface(null, Typeface.BOLD);
        totalView.setTextColor(Color.parseColor("#1D2421"));
        LinearLayout.LayoutParams totalParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        totalParams.topMargin = dpToPx(12);
        totalView.setLayoutParams(totalParams);
        container.addView(totalView);

        TextView splitTitle = new TextView(this);
        splitTitle.setText("Fördelning av notan");
        splitTitle.setTextSize(14);
        splitTitle.setTypeface(null, Typeface.BOLD);
        splitTitle.setTextColor(Color.parseColor("#1D2421"));
        LinearLayout.LayoutParams splitTitleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        splitTitleParams.topMargin = dpToPx(14);
        splitTitle.setLayoutParams(splitTitleParams);
        container.addView(splitTitle);

        int[] peopleCount = {Math.max(1, table.getGuestCount())};
        List<int[]> allocations = new ArrayList<>();
        for (CartItem item : billItems) {
            int[] itemAllocation = new int[peopleCount[0]];
            itemAllocation[0] = item.getQuantity();
            allocations.add(itemAllocation);
        }
        boolean[] itemizedMode = {false};
        boolean hasUnsentItems = !table.getCartItems().isEmpty();
        TextView[] confirmPaymentButton = {null};

        TextView equalModeButton = createSplitModeButton("Dela lika", true);
        TextView itemizedModeButton = createSplitModeButton("Betala varor", false);
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.addView(equalModeButton);
        modeRow.addView(itemizedModeButton);
        container.addView(modeRow);

        LinearLayout splitControls = new LinearLayout(this);
        splitControls.setOrientation(LinearLayout.HORIZONTAL);
        splitControls.setGravity(Gravity.CENTER_VERTICAL);
        splitControls.setPadding(0, dpToPx(8), 0, dpToPx(8));

        TextView minus = createSplitControlButton("−");
        TextView peopleValue = new TextView(this);
        peopleValue.setTextSize(18);
        peopleValue.setTypeface(null, Typeface.BOLD);
        peopleValue.setTextColor(Color.parseColor("#1D2421"));
        peopleValue.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams peopleValueParams = new LinearLayout.LayoutParams(dpToPx(100), dpToPx(40));
        peopleValue.setLayoutParams(peopleValueParams);
        TextView plus = createSplitControlButton("+");
        splitControls.addView(minus);
        splitControls.addView(peopleValue);
        splitControls.addView(plus);
        container.addView(splitControls);

        TextView splitPreview = new TextView(this);
        splitPreview.setTextSize(13);
        splitPreview.setTextColor(Color.parseColor("#2F4F3E"));
        splitPreview.setPadding(0, 0, 0, dpToPx(8));
        container.addView(splitPreview);

        android.widget.ScrollView allocationScroll = new android.widget.ScrollView(this);
        allocationScroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(150)));
        LinearLayout allocationList = new LinearLayout(this);
        allocationList.setOrientation(LinearLayout.VERTICAL);
        allocationScroll.addView(allocationList);
        allocationScroll.setVisibility(View.GONE);
        container.addView(allocationScroll);

        Runnable updatePreview = () -> {
            if (itemizedMode[0]) {
                updateItemizedSplitPreview(splitPreview, billTotal, billItems, allocations, peopleCount[0], peopleValue);
            } else {
                updateSplitPreview(splitPreview, billTotal, peopleCount[0], peopleValue);
            }
            if (confirmPaymentButton[0] != null) {
                boolean canConfirm = !hasUnsentItems
                        && (!itemizedMode[0] || allAllocationsAssigned(billItems, allocations));
                confirmPaymentButton[0].setEnabled(canConfirm);
                confirmPaymentButton[0].setAlpha(canConfirm ? 1f : 0.5f);
            }
        };
        Runnable renderAllocations = () -> renderItemizedAssignments(
                allocationList, billItems, allocations, peopleCount[0], updatePreview);
        updatePreview.run();

        equalModeButton.setOnClickListener(v -> {
            itemizedMode[0] = false;
            setSplitModeButtonState(equalModeButton, true);
            setSplitModeButtonState(itemizedModeButton, false);
            allocationScroll.setVisibility(View.GONE);
            updatePreview.run();
        });
        itemizedModeButton.setOnClickListener(v -> {
            itemizedMode[0] = true;
            setSplitModeButtonState(equalModeButton, false);
            setSplitModeButtonState(itemizedModeButton, true);
            allocationScroll.setVisibility(View.VISIBLE);
            renderAllocations.run();
            updatePreview.run();
        });

        minus.setOnClickListener(v -> {
            if (peopleCount[0] <= 1) return;
            int previousCount = peopleCount[0];
            peopleCount[0]--;
            resizeAllocations(allocations, previousCount, peopleCount[0]);
            if (itemizedMode[0]) renderAllocations.run();
            updatePreview.run();
        });
        plus.setOnClickListener(v -> {
            if (peopleCount[0] >= 99) return;
            int previousCount = peopleCount[0];
            peopleCount[0]++;
            resizeAllocations(allocations, previousCount, peopleCount[0]);
            if (itemizedMode[0]) renderAllocations.run();
            updatePreview.run();
        });

        if (hasUnsentItems) {
            TextView unsentWarning = createDialogSubtitle(
                    "Varukorgen innehåller oskickade varor. Skicka dem till köket eller ta bort dem innan besöket kan avslutas.");
            container.addView(unsentWarning);
        }

        TextView btnConfirmPayment = createDialogButton("Markera betald och avsluta besöket", true);
        confirmPaymentButton[0] = btnConfirmPayment;
        updatePreview.run();
        TextView btnClose = createDialogCancelButton("Stäng");
        container.addView(btnConfirmPayment);
        container.addView(btnClose);

        android.app.Dialog dialog = createCustomDialog(container);
        btnConfirmPayment.setOnClickListener(v -> {
            if (hasUnsentItems || (itemizedMode[0] && !allAllocationsAssigned(billItems, allocations))) return;
            btnConfirmPayment.setEnabled(false);
            ioExecutor.execute(() -> {
                try {
                    com.example.demo1.data.Visit visit = orderRepository.activeVisit(table.getId());
                    if (visit == null) throw new IllegalStateException("Det finns inget aktivt besök för bordet.");
                    orderRepository.close(visit.getId());
                    mainHandler.post(() -> {
                        dialog.dismiss();
                        table.setStatus(TableStatus.Ledig);
                        table.setStatusText("LEDIGT");
                        table.setBookingName(null);
                        table.getSentOrders().clear();
                        table.getCartItems().clear();
                        showBordsOversikt();
                        refreshTables();
                        Toast.makeText(this, "Besöket avslutat.", Toast.LENGTH_SHORT).show();
                    });
                } catch (Exception e) {
                    Log.e(TAG, "Kunde inte avsluta besöket i Payara", e);
                    mainHandler.post(() -> {
                        btnConfirmPayment.setEnabled(true);
                        String message = e instanceof com.example.demo1.data.HttpStatusException
                                ? ((com.example.demo1.data.HttpStatusException) e).getServerMessage()
                                : e.getMessage();
                        Toast.makeText(this, "Kunde inte avsluta besöket: " + message, Toast.LENGTH_LONG).show();
                    });
                }
            });
        });
        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private TextView createSplitControlButton(String text) {
        TextView button = new TextView(this);
        button.setText(text);
        button.setTextSize(20);
        button.setTypeface(null, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(Color.parseColor("#1D2421"));
        button.setBackgroundResource(R.drawable.bg_btn_icon_gray);
        button.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(44), dpToPx(40)));
        return button;
    }

    private TextView createSplitModeButton(String text, boolean selected) {
        TextView button = new TextView(this);
        button.setText(text);
        button.setTextSize(14);
        button.setTypeface(null, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dpToPx(12), dpToPx(9), dpToPx(12), dpToPx(9));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(0, dpToPx(4), dpToPx(8), dpToPx(4));
        button.setLayoutParams(params);
        setSplitModeButtonState(button, selected);
        return button;
    }

    private void setSplitModeButtonState(TextView button, boolean selected) {
        button.setBackgroundResource(selected ? R.drawable.bg_pill_dark_green : R.drawable.bg_pill_gray);
        button.setTextColor(selected ? Color.WHITE : Color.parseColor("#1D2421"));
    }

    private boolean allAllocationsAssigned(List<CartItem> items, List<int[]> allocations) {
        for (int itemIndex = 0; itemIndex < items.size(); itemIndex++) {
            int assigned = 0;
            for (int quantity : allocations.get(itemIndex)) assigned += quantity;
            if (assigned != items.get(itemIndex).getQuantity()) return false;
        }
        return true;
    }

    private void resizeAllocations(List<int[]> allocations, int oldPeopleCount, int newPeopleCount) {
        for (int i = 0; i < allocations.size(); i++) {
            int[] current = allocations.get(i);
            int[] resized = new int[newPeopleCount];
            int retainedPeople = Math.min(oldPeopleCount, newPeopleCount);
            for (int person = 0; person < retainedPeople; person++) {
                resized[person] = current[person];
            }
            for (int person = newPeopleCount; person < oldPeopleCount; person++) {
                resized[0] += current[person];
            }
            allocations.set(i, resized);
        }
    }

    private void renderItemizedAssignments(LinearLayout list, List<CartItem> items,
                                           List<int[]> allocations, int people, Runnable onChange) {
        list.removeAllViews();
        for (int itemIndex = 0; itemIndex < items.size(); itemIndex++) {
            CartItem item = items.get(itemIndex);
            TextView itemTitle = new TextView(this);
            itemTitle.setText(item.getQuantity() + "× " + item.getTitle() + " · "
                    + (long) item.getPrice() * item.getQuantity() + " kr");
            itemTitle.setTypeface(null, Typeface.BOLD);
            itemTitle.setTextSize(13);
            itemTitle.setTextColor(Color.parseColor("#1D2421"));
            itemTitle.setPadding(0, dpToPx(8), 0, dpToPx(2));
            list.addView(itemTitle);

            for (int person = 0; person < people; person++) {
                final int currentItem = itemIndex;
                final int currentPerson = person;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);

                TextView personLabel = new TextView(this);
                personLabel.setText("Person " + (person + 1));
                personLabel.setTextSize(12);
                personLabel.setTextColor(Color.parseColor("#757575"));
                personLabel.setLayoutParams(new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                TextView minus = createSplitControlButton("−");
                TextView quantity = new TextView(this);
                quantity.setText(String.valueOf(allocations.get(itemIndex)[person]));
                quantity.setTextSize(13);
                quantity.setTypeface(null, Typeface.BOLD);
                quantity.setGravity(Gravity.CENTER);
                quantity.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(28), dpToPx(36)));
                TextView plus = createSplitControlButton("+");

                int assigned = 0;
                for (int assignedQuantity : allocations.get(itemIndex)) assigned += assignedQuantity;
                minus.setEnabled(allocations.get(itemIndex)[person] > 0);
                plus.setEnabled(assigned < item.getQuantity());
                minus.setAlpha(minus.isEnabled() ? 1f : 0.4f);
                plus.setAlpha(plus.isEnabled() ? 1f : 0.4f);

                minus.setOnClickListener(v -> {
                    if (allocations.get(currentItem)[currentPerson] > 0) {
                        allocations.get(currentItem)[currentPerson]--;
                        renderItemizedAssignments(list, items, allocations, people, onChange);
                        onChange.run();
                    }
                });
                plus.setOnClickListener(v -> {
                    int currentTotal = 0;
                    for (int assignedQuantity : allocations.get(currentItem)) currentTotal += assignedQuantity;
                    if (currentTotal < items.get(currentItem).getQuantity()) {
                        allocations.get(currentItem)[currentPerson]++;
                        renderItemizedAssignments(list, items, allocations, people, onChange);
                        onChange.run();
                    }
                });

                row.addView(personLabel);
                row.addView(minus);
                row.addView(quantity);
                row.addView(plus);
                list.addView(row);
            }
        }
    }

    private void updateItemizedSplitPreview(TextView preview, long total, List<CartItem> items,
                                            List<int[]> allocations, int people, TextView peopleValue) {
        peopleValue.setText(people + (people == 1 ? " person" : " personer"));
        long[] shares = new long[people];
        int[] quantities = new int[people];
        for (int itemIndex = 0; itemIndex < items.size(); itemIndex++) {
            CartItem item = items.get(itemIndex);
            int[] itemAllocation = allocations.get(itemIndex);
            for (int person = 0; person < people; person++) {
                shares[person] += (long) item.getPrice() * itemAllocation[person];
                quantities[person] += itemAllocation[person];
            }
        }
        StringBuilder result = new StringBuilder();
        long allocatedTotal = 0;
        for (int person = 0; person < people; person++) {
            if (person > 0) result.append("\n");
            result.append("Person ").append(person + 1).append(": ")
                    .append(shares[person]).append(" kr (")
                    .append(quantities[person]).append(quantities[person] == 1 ? " vara)" : " varor)");
            allocatedTotal += shares[person];
        }
        if (allocatedTotal < total) {
            result.append("\nKvar att fördela: ").append(total - allocatedTotal).append(" kr");
        }
        preview.setText(result.toString());
    }

    private void updateSplitPreview(TextView preview, long total, int people, TextView peopleValue) {
        peopleValue.setText(people + (people == 1 ? " person" : " personer"));
        long baseShare = total / people;
        long remainder = total % people;
        StringBuilder shares = new StringBuilder();
        for (int i = 1; i <= people; i++) {
            if (i > 1) shares.append("\n");
            shares.append("Person ").append(i).append(": ")
                    .append(baseShare + (i <= remainder ? 1 : 0)).append(" kr");
        }
        preview.setText(shares.toString());
    }

    private void showHelaNotanDialog() {
        if (activeTable == null) return;

        LinearLayout container = createDialogCard();

        TextView title = createDialogTitle("Hela notan (" + activeTable.getName() + " - " + (activeTable.getBookingName() != null ? activeTable.getBookingName() : "Gäst") + ")");
        container.addView(title);

        int totalSum = 0;
        LinearLayout listLayout = new LinearLayout(this);
        listLayout.setOrientation(LinearLayout.VERTICAL);

        for (CartItem item : activeTable.getSentOrders()) {
            int itemTotal = item.getPrice() * item.getQuantity();
            totalSum += itemTotal;

            LinearLayout itemCard = new LinearLayout(this);
            itemCard.setOrientation(LinearLayout.VERTICAL);
            itemCard.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
            itemCard.setBackgroundResource(R.drawable.bg_item_border);
            LinearLayout.LayoutParams icParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            icParams.bottomMargin = dpToPx(8);
            itemCard.setLayoutParams(icParams);

            TextView itemTitle = new TextView(this);
            itemTitle.setText(item.getQuantity() + "x " + item.getTitle());
            itemTitle.setTypeface(null, Typeface.BOLD);
            itemTitle.setTextSize(14);
            itemTitle.setTextColor(Color.parseColor("#1D2421"));
            itemCard.addView(itemTitle);

            if (!item.getOptions().isEmpty()) {
                StringBuilder optSb = new StringBuilder();
                for (Map.Entry<String, String> entry : item.getOptions().entrySet()) {
                    if (optSb.length() > 0) optSb.append(" · ");
                    optSb.append(entry.getKey()).append(": ").append(entry.getValue());
                }
                TextView optView = new TextView(this);
                optView.setText(optSb.toString());
                optView.setTextSize(11);
                optView.setTextColor(Color.parseColor("#757575"));
                itemCard.addView(optView);
            }

            if (!item.getComment().isEmpty()) {
                TextView comView = new TextView(this);
                comView.setText("Obs: " + item.getComment());
                comView.setTextSize(11);
                comView.setTypeface(null, Typeface.BOLD);
                comView.setTextColor(Color.parseColor("#B35900"));
                itemCard.addView(comView);
            }

            TextView itemPrice = new TextView(this);
            itemPrice.setText(itemTotal + " kr");
            itemPrice.setTypeface(null, Typeface.BOLD);
            itemPrice.setTextSize(12);
            itemPrice.setTextColor(Color.parseColor("#1D2421"));
            itemCard.addView(itemPrice);

            listLayout.addView(itemCard);
        }

        if (activeTable.getSentOrders().isEmpty()) {
            TextView emptyText = createDialogSubtitle("Inga beställda varor på notan ännu.");
            container.addView(emptyText);
        } else {
            android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
            LinearLayout.LayoutParams svParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(240));
            scrollView.setLayoutParams(svParams);
            scrollView.addView(listLayout);
            container.addView(scrollView);
        }

        TextView totalView = new TextView(this);
        totalView.setText("Total summa: " + totalSum + " kr");
        totalView.setTextSize(18);
        totalView.setTypeface(null, Typeface.BOLD);
        totalView.setTextColor(Color.parseColor("#1D2421"));
        LinearLayout.LayoutParams tParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tParams.topMargin = dpToPx(12);
        tParams.bottomMargin = dpToPx(16);
        totalView.setLayoutParams(tParams);
        container.addView(totalView);

        TextView btnCloseVisit = createDialogButton("Avsluta besök", true);
        TextView btnDismiss = createDialogCancelButton("Stäng");

        container.addView(btnCloseVisit);
        container.addView(btnDismiss);

        android.app.Dialog dialog = createCustomDialog(container);

        btnCloseVisit.setOnClickListener(v -> {
            TableInfoModel table = activeTable;
            btnCloseVisit.setEnabled(false);
            ioExecutor.execute(() -> {
                try {
                    com.example.demo1.data.Visit visit = orderRepository.activeVisit(table.getId());
                    if (visit != null) orderRepository.close(visit.getId());
                    mainHandler.post(() -> {
                        dialog.dismiss();
                        table.setStatus(TableStatus.Ledig);
                        table.setStatusText("LEDIGT");
                        table.setBookingName(null);
                        table.getSentOrders().clear();
                        table.getCartItems().clear();
                        showBordsOversikt();
                        refreshTables();
                        Toast.makeText(this, "Besöket avslutat!", Toast.LENGTH_SHORT).show();
                    });
                } catch (Exception e) {
                    Log.e(TAG, "Kunde inte avsluta besöket i Payara", e);
                    mainHandler.post(() -> {
                        btnCloseVisit.setEnabled(true);
                        Toast.makeText(this, "Besöket kunde inte avslutas: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
                }
            });
        });

        btnDismiss.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private android.app.Dialog createCustomDialog(View contentView) {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(contentView);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(dpToPx(480), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        return dialog;
    }

    private LinearLayout createDialogCard() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24));
        layout.setBackgroundResource(R.drawable.bg_rounded_card_white);
        return layout;
    }

    private TextView createDialogTitle(String titleText) {
        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#1D2421"));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dpToPx(8);
        title.setLayoutParams(params);
        return title;
    }

    private TextView createDialogSubtitle(String subText) {
        TextView sub = new TextView(this);
        sub.setText(subText);
        sub.setTextSize(13);
        sub.setTextColor(Color.parseColor("#757575"));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dpToPx(16);
        sub.setLayoutParams(params);
        return sub;
    }

    private TextView createDialogButton(String text, boolean isPrimary) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextSize(15);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setTextColor(isPrimary ? Color.WHITE : Color.parseColor("#1D2421"));
        btn.setBackgroundResource(isPrimary ? R.drawable.bg_pill_green : R.drawable.bg_pill_outline);
        btn.setPadding(dpToPx(16), dpToPx(14), dpToPx(16), dpToPx(14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dpToPx(8);
        btn.setLayoutParams(params);
        return btn;
    }

    private TextView createDialogCancelButton(String text) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextSize(14);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setTextColor(Color.parseColor("#757575"));
        btn.setBackgroundResource(R.drawable.bg_pill_gray);
        btn.setPadding(dpToPx(16), dpToPx(10), dpToPx(16), dpToPx(10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dpToPx(4);
        btn.setLayoutParams(params);
        return btn;
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}
