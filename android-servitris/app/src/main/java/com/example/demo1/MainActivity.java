package com.example.demo1;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.demo1.data.BackendAddress;
import com.example.demo1.data.ConfirmedLine;
import com.example.demo1.data.ConfirmedOrder;
import com.example.demo1.data.DiningTable;
import com.example.demo1.data.DraftItem;
import com.example.demo1.data.HttpStatusException;
import com.example.demo1.data.LocalOrderState;
import com.example.demo1.data.LocalOrderStore;
import com.example.demo1.data.MenuDish;
import com.example.demo1.data.Visit;
import com.example.demo1.data.VisitBill;
import com.example.demo1.data.PayaraHttpClient;
import com.example.demo1.data.PayaraMenuRepository;
import com.example.demo1.data.PayaraOrderRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Consumer;


public class MainActivity extends AppCompatActivity {

    private View viewBordsOversikt;
    private View viewBestallning;

    private GridLayout gridTables;
    private boolean showFloorPlan;
    private LinearLayout layoutBookings;

    private TextView txtActiveTableName;
    private TextView txtActiveTableInfo;
    private TextView btnBackToTables;

    private LinearLayout stepDryck, stepForratt, stepVarmratt, stepEfterratt;
    private TextView txtStatusDryck, txtStatusForratt, txtStatusVarmratt, txtStatusEfterratt;
    private TextView txtCategoryTitle;
    private LinearLayout layoutMenuItems;
    private ProgressBar progressMenu;
    private TextView btnReloadMenu;

    private LinearLayout layoutCartItems;
    private TextView txtCartTotal;
    private TextView btnSendOrder;
    private TextView btnOpenHelaNotan;

    private TextView pillFilterAlla, pillFilterEjPlacerad;
    private String bookingFilter = "Alla";

    private boolean menuLoading;
    private boolean menuLoadFailed;
    private PayaraMenuRepository menuRepository;
    private PayaraOrderRepository orderRepository;
    private LocalOrderStore orderStore;
    private boolean orderBusy;
    private Visit activeVisit;
    private LocalOrderState orderState;

    private final List<TableInfoModel> tables = new ArrayList<>();
    private final List<BookingItemData> bookings = Arrays.asList(
            new BookingItemData("Anna Andersson", "17:30 · 2 gäster", 2),
            new BookingItemData("Erik Johansson", "18:00 · 4 gäster", 4),
            new BookingItemData("Sara Nilsson", "18:30 · 6 gäster", 6),
            new BookingItemData("Johan Svensson", "19:00 · 3 gäster", 3)
    );
    private final Map<String, String> assignedBookingTables = new HashMap<>();
    private final List<MenuDish> fetchedMenuDishes = new ArrayList<>();
    private TableInfoModel activeTable;
    private String currentCategory = "Dryck";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        configureRepositories(new PayaraHttpClient(BackendAddress.get(this)));

        initViews();
        refreshTables();

        fetchMenu();
    }

    private void initViews() {
        viewBordsOversikt = findViewById(R.id.viewBordsOversikt);
        viewBestallning = findViewById(R.id.viewBestallning);

        gridTables = findViewById(R.id.gridTables);
        android.widget.RadioGroup tableViewMode = findViewById(R.id.tableViewMode);
        tableViewMode.setOnCheckedChangeListener((group, checkedId) -> {
            showFloorPlan = checkedId == R.id.viewModePlan;
            renderTablesGrid();
        });
        layoutBookings = findViewById(R.id.layoutBookings);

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

        txtCategoryTitle = findViewById(R.id.txtCategoryTitle);
        layoutMenuItems = findViewById(R.id.layoutMenuItems);
        progressMenu = findViewById(R.id.progressMenu);
        btnReloadMenu = findViewById(R.id.btnReloadMenu);

        layoutCartItems = findViewById(R.id.layoutCartItems);
        txtCartTotal = findViewById(R.id.txtCartTotal);
        btnSendOrder = findViewById(R.id.btnSendOrder);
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
        btnReloadMenu.setOnLongClickListener(v -> {
            showBackendAddressDialog();
            return true;
        });
        btnSendOrder.setOnClickListener(v -> sendOrder());
        btnOpenHelaNotan.setOnClickListener(v -> showHelaNotanDialog());
    }

    private void refreshTables() {
        runOrderTask(() -> orderRepository.tables(), serverTables -> {
            tables.clear();
            assignedBookingTables.clear();
            for (DiningTable serverTable : serverTables) {
                int number = serverTable.getNumber();
                Visit visit = serverTable.getVisit();
                String name = getString(R.string.table_number, number);
                String guest = visit == null ? null : visit.getGuestName();
                tables.add(new TableInfoModel(number, name, serverTable.getSeats() + " platser",
                        visit == null ? "LEDIGT" : "UPPTAGET",
                        visit == null ? TableStatus.Ledig : TableStatus.Upptagen,
                        visit == null ? serverTable.getSeats() : visit.getGuests(), guest,
                        new ArrayList<>(), new ArrayList<>(), false, false, null, "Dryck"));
                if (guest != null) assignedBookingTables.put(guest, name);
            }
            renderTablesGrid();
            renderBookings();
        }, error -> showOrderError("Kunde inte hämta borden. Försök igen.", error, this::refreshTables));
    }

    private <T> void runOrderTask(Callable<T> work, Consumer<T> success, Consumer<Exception> failure) {
        if (orderBusy) return;
        orderBusy = true;
        new Thread(() -> {
            try {
                T result = work.call();
                mainHandler.post(() -> {
                    if (isDestroyed()) return;
                    orderBusy = false;
                    success.accept(result);
                });
            } catch (Exception error) {
                mainHandler.post(() -> {
                    if (isDestroyed()) return;
                    orderBusy = false;
                    failure.accept(error);
                });
            }
        }, "restaurant-orders").start();
    }

    private void showOrderError(String message, Exception error, Runnable retry) {
        android.util.Log.w("MainActivity", message, error);
        if (error instanceof HttpStatusException http && http.getServerMessage() != null
                && !http.getServerMessage().isEmpty()) {
            message += "\n" + http.getServerMessage();
        }
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setMessage(message)
                .setNegativeButton("Stäng", null);
        if (retry != null) dialog.setPositiveButton("Försök igen", (d, w) -> retry.run());
        if (activeTable == null) {
            dialog.setNeutralButton(R.string.backend_address_title, (d, w) -> showBackendAddressDialog());
        }
        dialog.show();
    }

    private void renderTablesGrid() {
        gridTables.removeAllViews();
        gridTables.setBackgroundColor(showFloorPlan ? 0xFFF7F8F3 : Color.TRANSPARENT);
        if (showFloorPlan) {
            for (TableInfoModel table : tables) {
                gridTables.addView(createPlanTable(table));
            }
            return;
        }
        int px12 = dpToPx(12);
        int px8 = dpToPx(8);

        for (TableInfoModel table : tables) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(px12, px12, px12, px12);
            card.setMinimumHeight(dpToPx(100));
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = GridLayout.LayoutParams.WRAP_CONTENT;
            params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1, 1f);
            params.setMargins(px8, px8, px8, px8);
            card.setLayoutParams(params);

            if (table.getStatus() == TableStatus.Ledig) {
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
            bParams.topMargin = dpToPx(16);
            bottomCol.setLayoutParams(bParams);

            TextView seatsView = new TextView(this);
            seatsView.setText(table.getSeats());
            seatsView.setTextSize(12);
            seatsView.setTextColor(Color.parseColor("#757575"));

            TextView statusView = new TextView(this);
            statusView.setText(table.getStatusText());
            statusView.setTextSize(11);
            statusView.setTypeface(null, Typeface.BOLD);
            statusView.setTextColor(Color.parseColor("#1D2421"));

            bottomCol.addView(seatsView);
            bottomCol.addView(statusView);

            card.addView(nameView);
            card.addView(bottomCol);

            card.setOnClickListener(v -> onTableClick(table));
            gridTables.addView(card);
        }
    }

    private View createPlanTable(TableInfoModel table) {
        android.widget.FrameLayout tile = new android.widget.FrameLayout(this);
        GridLayout.LayoutParams cell = new GridLayout.LayoutParams();
        cell.width = 0;
        cell.height = dpToPx(104);
        cell.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1, 1f);
        tile.setLayoutParams(cell);
        int seats = Integer.parseInt(table.getSeats().split(" ", 2)[0]);
        int width = seats == 6 ? 64 : seats == 4 ? 50 : 44;
        int height = seats == 2 ? 44 : 40;

        if (seats != 6) {
            addPlanChair(tile, 7, 16, -width / 2 - 7, 0);
            addPlanChair(tile, 7, 16, width / 2 + 7, 0);
        }
        if (seats != 2) {
            for (int side : new int[]{-1, 1}) {
                int y = side * (height / 2 + 7);
                addPlanChair(tile, 13, 7, 0, y);
                if (seats == 6) {
                    addPlanChair(tile, 13, 7, -16, y);
                    addPlanChair(tile, 13, 7, 16, y);
                }
            }
        }

        int color = switch (table.getStatus()) {
            case Ledig -> 0xFFE5EEE2;
            case Attention -> 0xFFF4E8C9;
            default -> 0xFFEAE8E4;
        };
        TextView top = new TextView(this);
        top.setText(table.getName().replace("Bord ", "") + "\n" + table.getSeats());
        top.setTextColor(0xFF1D2421);
        top.setTextSize(11);
        top.setGravity(Gravity.CENTER);
        top.setBackground(planShape(color, seats == 2 ? 22 : 9));
        tile.addView(top, new android.widget.FrameLayout.LayoutParams(dpToPx(width), dpToPx(height), Gravity.CENTER));
        tile.setContentDescription(table.getName() + ", " + table.getSeats() + ", " + table.getStatusText());
        tile.setFocusable(true);
        tile.setOnClickListener(v -> onTableClick(table));
        return tile;
    }

    private void addPlanChair(android.widget.FrameLayout tile, int width, int height, int x, int y) {
        View chair = new View(this);
        chair.setBackground(planShape(0xFFF2F2EC, 4));
        chair.setTranslationX(dpToPx(x));
        chair.setTranslationY(dpToPx(y));
        tile.addView(chair, new android.widget.FrameLayout.LayoutParams(dpToPx(width), dpToPx(height), Gravity.CENTER));
    }

    private android.graphics.drawable.GradientDrawable planShape(int color, int radius) {
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dpToPx(radius));
        shape.setStroke(dpToPx(1), 0xFFD4DCCE);
        return shape;
    }

    private void renderBookings() {
        layoutBookings.removeAllViews();


        int px14 = dpToPx(14);
        int px8 = dpToPx(8);

        for (BookingItemData b : bookings) {
            String assignedTable = assignedBookingTables.get(b.getName());
            if ("Ej placerad".equals(bookingFilter) && assignedTable != null) {
                continue;
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(px14, px14, px14, px14);
            row.setBackgroundResource(R.drawable.bg_item_border);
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
            sub.setTextColor(Color.parseColor("#757575"));

            leftCol.addView(name);
            leftCol.addView(sub);

            TextView status = new TextView(this);
            status.setText(assignedTable == null ? "Ej placerad" : assignedTable);
            status.setTextSize(12);
            status.setTypeface(null, Typeface.BOLD);
            status.setTextColor(Color.parseColor("#1D2421"));

            row.addView(leftCol);
            row.addView(status);

            layoutBookings.addView(row);
        }
    }

    private void onTableClick(TableInfoModel table) {
        if (orderBusy) return;
        if (table.getStatus() == TableStatus.Ledig) {
            new AlertDialog.Builder(this)
                    .setTitle(table.getName() + " är ledigt")
                    .setMessage("Har gästen en befintlig bokning eller är det en drop-in (ej bokat)?")
                    .setPositiveButton("Bokning", (dialog, which) -> {
                        showBookingSelectDialog(table);
                    })
                    .setNeutralButton("Drop-in", (dialog, which) ->
                            openBestallning(table, "Walk-in", table.getGuestCount()))
                    .setNegativeButton("Avbryt", null)
                    .show();
        } else if (table.getStatus() == TableStatus.Attention) {
            new AlertDialog.Builder(this)
                    .setTitle(table.getName())
                    .setMessage(table.getAttentionMessage() != null ? table.getAttentionMessage() : "Order redo att hämtas i köket.")
                    .setPositiveButton("Öppna bordets beställning", (dialog, which) -> openBestallning(table))
                    .setNeutralButton("Maten är hämtad", (dialog, which) -> {
                        table.setStatus(TableStatus.Upptagen);
                        table.setStatusText("UPPTAGET");
                        table.setAttentionMessage(null);
                        renderTablesGrid();
                    })
                    .setNegativeButton("Stäng", null)
                    .show();
        } else {
            openBestallning(table);
        }
    }

    private void showBookingSelectDialog(TableInfoModel table) {
        List<BookingItemData> available = new ArrayList<>();
        List<String> options = new ArrayList<>();
        for (BookingItemData booking : bookings) {
            if (!assignedBookingTables.containsKey(booking.getName())) {
                available.add(booking);
                options.add(booking.getName() + " (" + booking.getTimeAndGuests() + ")");
            }
        }

        AlertDialog.Builder picker = new AlertDialog.Builder(this)
                .setTitle("Välj bokning för " + table.getName())
                .setNegativeButton("Avbryt", null);
        if (available.isEmpty()) {
            picker.setMessage("Alla bokningar har tilldelats ett bord.");
        } else {
            picker.setItems(options.toArray(new String[0]), (dialog, which) -> {
                BookingItemData booking = available.get(which);
                openBestallning(table, booking.getName(), booking.getGuests());
            });
        }
        picker.show();
    }

    private void openBestallning(TableInfoModel table) {
        openBestallning(table, null, table.getGuestCount());
    }

    private void openBestallning(TableInfoModel table, String guest, int guests) {
        int tableId = table.getId();
        runOrderTask(() -> {
            Visit visit = orderRepository.activeVisit(tableId);
            if (visit == null && guest != null) visit = orderRepository.openVisit(tableId, guest, guests);
            return visit == null ? null : orderRepository.bill(visit.getId());
        }, bill -> {
            if (bill == null || bill.getVisit().isClosed()) {
                refreshTables();
                return;
            }

            activeTable = table;
            activeVisit = bill.getVisit();
            orderState = orderStore.load(tableId);
            if (orderState == null || orderState.getCart().isEmpty()) {
                orderState = new LocalOrderState(activeVisit.getId());
            }
            table.setCartItems(new ArrayList<>());
            for (DraftItem draft : orderState.getCart()) {
                table.getCartItems().add(new CartItem(draft.getLocalId(), draft.getName(),
                        draft.getDescription(), draft.getPrice(), draft.getQuantity(), draft.getCategory(),
                        orderOptions(draft.getTemperature(), draft.getSide()), draft.getComment(), draft.getDishId()));
            }
            applyBill(bill);
            table.setBookingName(activeVisit.getGuestName());
            table.setGuestCount(activeVisit.getGuests());
            viewBordsOversikt.setVisibility(View.GONE);
            viewBestallning.setVisibility(View.VISIBLE);

            txtActiveTableName.setText(table.getName());
            txtActiveTableInfo.setText(table.getGuestCount() + " gäster"
                    + (table.getBookingName() != null ? " · " + table.getBookingName() : ""));
            setCategory(orderState.getPending() == null ? table.getCurrentCategory() : pendingCategory());
        }, error -> showOrderError("Kunde inte öppna bordets beställning.", error,
                () -> openBestallning(table, guest, guests)));
    }

    private void showBordsOversikt() {
        if (orderBusy) return;
        activeTable = null;
        activeVisit = null;
        orderState = null;
        viewBestallning.setVisibility(View.GONE);
        viewBordsOversikt.setVisibility(View.VISIBLE);
        refreshTables();
    }

    private void setCategory(String category) {
        currentCategory = category;
        if (activeTable != null) activeTable.setCurrentCategory(category);
        txtCategoryTitle.setText(category);
        btnSendOrder.setText(orderState != null && orderState.getPending() != null ? "Försök skicka igen"
                : "Dryck".equals(category) ? "Lägg till notan" : "Skicka till köket");

        resetStepCard(stepDryck, txtStatusDryck, "Dryck");
        resetStepCard(stepForratt, txtStatusForratt, "Förrätt");
        resetStepCard(stepVarmratt, txtStatusVarmratt, "Varmrätt");
        resetStepCard(stepEfterratt, txtStatusEfterratt, "Efterrätt");

        renderMenuItems();
        renderCart();
    }

    private void resetStepCard(LinearLayout card, TextView statusView, String category) {
        boolean isSelected = category.equals(currentCategory);
        card.setSelected(isSelected);
        card.setBackgroundResource(isSelected ? R.drawable.bg_step_card_selected
                : R.drawable.bg_step_card_unselected);
        statusView.setTextColor(Color.parseColor(isSelected ? "#CCFFFFFF" : "#757575"));

        for (CartItem item : activeTable.getSentOrders()) {
            if (category.equals(item.getCategory())) {
                statusView.setText("Dryck".equals(category) ? "På notan ✓" : "Skickad ✓");
                return;
            }
        }
        statusView.setText(isSelected ? "Pågår" : "Nästa steg");
    }

    private void configureRepositories(PayaraHttpClient client) {
        menuRepository = new PayaraMenuRepository(client);
        orderRepository = new PayaraOrderRepository(client);
        orderStore = new LocalOrderStore(this, client.getBaseUrl());
    }

    private void showBackendAddressDialog() {
        if (orderBusy) return;
        EditText address = new EditText(this);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setSingleLine(true);
        address.setText(BackendAddress.get(this));
        address.selectAll();

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.backend_address_title)
                .setView(address)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.backend_address_save, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            PayaraHttpClient client;
            try {
                client = new PayaraHttpClient(address.getText().toString());
            } catch (IllegalArgumentException e) {
                address.setError(getString(R.string.backend_address_invalid));
                return;
            }

            BackendAddress.save(this, client.getBaseUrl());
            configureRepositories(client);
            fetchedMenuDishes.clear();
            menuLoading = false;
            dialog.dismiss();
            gridTables.removeAllViews();
            showBordsOversikt();
            fetchMenu();
        });
    }

    private void fetchMenu() {
        if (menuLoading) return;

        menuLoading = true;
        menuLoadFailed = false;
        progressMenu.setVisibility(View.VISIBLE);
        renderMenuItems();

        PayaraMenuRepository source = menuRepository;
        new Thread(() -> {
            List<MenuDish> menu;
            try {
                menu = source.getMenu();
            } catch (Exception e) {
                android.util.Log.w("MainActivity", "Kunde inte hämta menyn från Payara", e);
                menu = null;
            }
            List<MenuDish> result = menu;
            mainHandler.post(() -> {
                if (isDestroyed() || source != menuRepository) return;

                menuLoading = false;
                menuLoadFailed = result == null;
                progressMenu.setVisibility(View.GONE);
                fetchedMenuDishes.clear();
                if (result != null) {
                    fetchedMenuDishes.addAll(result);
                }
                renderMenuItems();
            });
        }, "menu-loader").start();
    }

    private void renderMenuItems() {
        layoutMenuItems.removeAllViews();
        if (menuLoadFailed) {
            TextView error = new TextView(this);
            error.setText(R.string.menu_load_error);
            layoutMenuItems.addView(error);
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
            card.setOnTouchListener(new AddOrderSwipeListener(btnAdd));

            card.addView(textCol);
            card.addView(btnAdd);

            layoutMenuItems.addView(card);
        }
    }

    private final class AddOrderSwipeListener implements View.OnTouchListener {
        private final View addButton;
        private final int touchSlop = android.view.ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
        private float startX;
        private float startY;
        private boolean dragging;
        private boolean completing;

        private AddOrderSwipeListener(View addButton) {
            this.addButton = addButton;
        }

        @Override
        public boolean onTouch(View view, MotionEvent event) {
            if (completing) return true;

            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.animate().cancel();
                    view.setTranslationX(0);
                    startX = event.getRawX();
                    startY = event.getRawY();
                    dragging = false;
                    return true;

                case MotionEvent.ACTION_MOVE:
                    float distance = startX - event.getRawX();
                    float verticalDistance = Math.abs(event.getRawY() - startY);
                    if (!dragging && distance > touchSlop && distance > verticalDistance * 1.5f) {
                        dragging = true;
                        view.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (dragging) {
                        view.setTranslationX(-Math.min(dpToPx(96), Math.max(0, distance)));
                    }
                    return true;

                case MotionEvent.ACTION_UP:
                    boolean accepted = dragging && startX - event.getRawX() >= dpToPx(64);
                    resetSwipe(view, accepted);
                    return true;

                case MotionEvent.ACTION_CANCEL:
                    resetSwipe(view, false);
                    return true;

                default:
                    return true;
            }
        }

        private void resetSwipe(View view, boolean accepted) {
            if (!dragging) return;

            dragging = false;
            view.getParent().requestDisallowInterceptTouchEvent(false);
            completing = accepted;
            view.animate()
                    .translationX(0)
                    .setDuration(180)
                    .withEndAction(() -> {
                        completing = false;
                        if (accepted && view.isShown()) addButton.performClick();
                    })
                    .start();
        }
    }

    private void showCustomizeDialog(MenuDish dish) {
        if (dish.getTemperatures().isEmpty() && dish.getSides().isEmpty()) {
            addToCart(dish, null, null, "");
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dpToPx(24), dpToPx(16), dpToPx(24), dpToPx(16));

        final String[] selectedStek = {dish.getTemperatures().isEmpty() ? null : dish.getTemperatures().get(0)};
        final String[] selectedTillbehor = {dish.getSides().isEmpty() ? null : dish.getSides().get(0)};

        if (!dish.getTemperatures().isEmpty()) {
            TextView title = new TextView(this);
            title.setText("Välj stekgrad");
            title.setTypeface(null, Typeface.BOLD);
            title.setTextColor(Color.parseColor("#1D2421"));
            layout.addView(title);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dpToPx(8), 0, dpToPx(16));
            for (String t : dish.getTemperatures()) {
                TextView pill = new TextView(this);
                pill.setText(t);
                pill.setPadding(dpToPx(14), dpToPx(6), dpToPx(14), dpToPx(6));
                pill.setBackgroundResource(t.equals(selectedStek[0]) ? R.drawable.bg_pill_dark_green : R.drawable.bg_pill_gray);
                pill.setTextColor(t.equals(selectedStek[0]) ? Color.WHITE : Color.parseColor("#1D2421"));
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
            layout.addView(row);
        }

        if (!dish.getSides().isEmpty()) {
            TextView title = new TextView(this);
            title.setText("Välj tillbehör");
            title.setTypeface(null, Typeface.BOLD);
            title.setTextColor(Color.parseColor("#1D2421"));
            layout.addView(title);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dpToPx(8), 0, dpToPx(16));
            for (String s : dish.getSides()) {
                TextView pill = new TextView(this);
                pill.setText(s);
                pill.setPadding(dpToPx(14), dpToPx(6), dpToPx(14), dpToPx(6));
                pill.setBackgroundResource(s.equals(selectedTillbehor[0]) ? R.drawable.bg_pill_dark_green : R.drawable.bg_pill_gray);
                pill.setTextColor(s.equals(selectedTillbehor[0]) ? Color.WHITE : Color.parseColor("#1D2421"));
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
            layout.addView(row);
        }

        TextView comTitle = new TextView(this);
        comTitle.setText("Kommentar / Allergier");
        comTitle.setTypeface(null, Typeface.BOLD);
        comTitle.setTextColor(Color.parseColor("#1D2421"));
        layout.addView(comTitle);

        EditText input = new EditText(this);
        input.setHint("t.ex. Glutenfri, laktosintolerans...");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        layout.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Anpassa: " + dish.getName())
                .setView(layout)
                .setPositiveButton("Lägg till i kvitto", (dialog, which) -> {
                    String comment = input.getText().toString().trim();
                    addToCart(dish, selectedStek[0], selectedTillbehor[0], comment);
                })
                .setNegativeButton("Avbryt", null)
                .show();
    }

    private void addToCart(MenuDish dish, String stekgrad, String tillbehor, String comment) {
        if (!canEditCart()) return;
        if (orderState.getVisitId() != activeVisit.getId() || orderState.isRejectedBecauseVisitClosed()) {
            Toast.makeText(this, "Ta bort raderna för det avslutade besöket först.", Toast.LENGTH_LONG).show();
            return;
        }

        Map<String, String> options = orderOptions(stekgrad, tillbehor);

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

        saveCart();
        renderCart();
        Toast.makeText(this, dish.getName() + " tillagd", Toast.LENGTH_SHORT).show();
    }

    private void renderCart() {
        layoutCartItems.removeAllViews();
        if (activeTable == null) return;

        int totalSum = 0;
        for (CartItem item : activeTable.getCartItems()) {
            int itemTotal = item.getPrice() * item.getQuantity();
            totalSum += itemTotal;
            layoutCartItems.addView(createReceiptRow(item, itemTotal));
        }
        txtCartTotal.setText(totalSum + " kr");
    }

    private View createReceiptRow(CartItem item, int itemTotal) {
        int px10 = dpToPx(10);
        int px6 = dpToPx(6);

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

        card.addView(textCol);

        LinearLayout ctrlRow = new LinearLayout(this);
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        ctrlRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView btnMinus = createCartButton("-", R.drawable.bg_btn_icon_gray, Color.parseColor("#1D2421"));
        btnMinus.setOnClickListener(v -> {
            if (!canEditCart()) return;
            if (item.getQuantity() > 1) {
                item.setQuantity(item.getQuantity() - 1);
            } else {
                activeTable.getCartItems().remove(item);
            }
            saveCart();
            renderCart();
        });

        TextView qView = new TextView(this);
        qView.setText(String.valueOf(item.getQuantity()));
        qView.setTypeface(null, Typeface.BOLD);
        qView.setTextSize(14);
        qView.setPadding(dpToPx(6), 0, dpToPx(6), 0);

        TextView btnPlus = createCartButton("+", R.drawable.bg_btn_icon_gray, Color.parseColor("#1D2421"));
        btnPlus.setOnClickListener(v -> {
            if (!canEditCart()) return;
            item.setQuantity(item.getQuantity() + 1);
            saveCart();
            renderCart();
        });

        TextView btnRemove = createCartButton("×", R.drawable.bg_btn_icon_red, Color.RED);
        btnRemove.setOnClickListener(v -> {
            if (!canEditCart()) return;
            activeTable.getCartItems().remove(item);
            saveCart();
            renderCart();
        });

        ctrlRow.addView(btnMinus);
        ctrlRow.addView(qView);
        ctrlRow.addView(btnPlus);
        ctrlRow.addView(btnRemove);

        card.addView(ctrlRow);
        return card;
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

    private Map<String, String> orderOptions(String temperature, String side) {
        Map<String, String> options = new HashMap<>();
        if (temperature != null) options.put("Stekgrad", temperature);
        if (side != null) options.put("Tillbehör", side);
        return options;
    }

    private DraftItem toDraft(CartItem item) {
        return new DraftItem(item.getId(), item.getDishId(), item.getTitle(), item.getDescription(),
                item.getCategory(), item.getPrice(), item.getQuantity(), item.getOptions().get("Stekgrad"),
                item.getOptions().get("Tillbehör"), item.getComment());
    }

    private boolean canEditCart() {
        if (activeTable == null || orderBusy) return false;
        if (orderState.getPending() == null) return true;
        Toast.makeText(this, "Försök skicka den väntande beställningen först.", Toast.LENGTH_SHORT).show();
        return false;
    }

    private void saveCart() {
        List<DraftItem> drafts = new ArrayList<>();
        for (CartItem item : activeTable.getCartItems()) drafts.add(toDraft(item));
        int visitId = drafts.isEmpty() ? activeVisit.getId() : orderState.getVisitId();
        orderState = new LocalOrderState(visitId, drafts, null, !drafts.isEmpty() && orderState.isRejectedBecauseVisitClosed());
        try {
            orderStore.save(activeTable.getId(), orderState);
        } catch (java.io.IOException error) {
            showOrderError("Kunde inte spara varukorgen på enheten.", error, null);
        }
    }

    private String pendingCategory() {
        for (DraftItem draft : orderState.getCart()) {
            if (orderState.getPendingItemIds().contains(draft.getLocalId())) return draft.getCategory();
        }
        return currentCategory;
    }

    private void sendOrder() {
        if (activeTable == null || orderBusy) return;

        int tableNumber = activeTable.getId();
        int visitId = activeVisit.getId();
        String category = orderState.getPending() == null ? currentCategory : pendingCategory();
        if (orderState.getPending() == null) {
            if (orderState.getVisitId() != visitId || orderState.isRejectedBecauseVisitClosed()) {
                Toast.makeText(this, "Varukorgen hör till ett avslutat besök. Ta bort de gamla raderna först.",
                        Toast.LENGTH_LONG).show();
                return;
            }

            List<DraftItem> drafts = new ArrayList<>();
            List<DraftItem> selection = new ArrayList<>();
            for (CartItem item : activeTable.getCartItems()) {
                DraftItem draft = toDraft(item);
                drafts.add(draft);
                if (category.equals(draft.getCategory())) selection.add(draft);
            }
            if (selection.isEmpty()) {
                Toast.makeText(this, "Inga artiklar tillagda för " + category, Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                orderState = new LocalOrderState(visitId, drafts, null, false).prepareOrder(selection);
            } catch (Exception error) {
                showOrderError("Kunde inte förbereda beställningen.", error, null);
                return;
            }
        }

        LocalOrderState sending = orderState;
        List<DraftItem> remaining = new ArrayList<>();
        for (DraftItem draft : sending.getCart()) {
            if (!sending.getPendingItemIds().contains(draft.getLocalId())) remaining.add(draft);
        }
        int remainingVisit = remaining.isEmpty() ? visitId : sending.getVisitId();
        LocalOrderState afterSend = new LocalOrderState(remainingVisit, remaining, null, false);
        setCategory(currentCategory);

        runOrderTask(() -> {
            orderStore.save(tableNumber, sending);
            ConfirmedOrder confirmed = orderRepository.send(sending.getPending());
            orderStore.save(tableNumber, afterSend);
            return confirmed;
        }, confirmed -> {
            orderState = afterSend;
            activeTable.getCartItems().removeIf(item -> sending.getPendingItemIds().contains(item.getId()));
            if (confirmed.getVisitId() == visitId) addConfirmedOrder(confirmed);
            Toast.makeText(this, "Dryck".equals(category) ? "Tillagt på notan" : "Beställning skickad till köket!",
                    Toast.LENGTH_LONG).show();

            String nextCategory = switch (category) {
                case "Dryck" -> "Förrätt";
                case "Förrätt" -> "Varmrätt";
                case "Varmrätt" -> "Efterrätt";
                default -> category;
            };
            setCategory(category.equals(currentCategory) ? nextCategory : currentCategory);
        }, error -> {
            if (error instanceof HttpStatusException http) {
                boolean closed = "VISIT_CLOSED".equals(http.getServerCode());
                if (http.getStatusCode() == 400 || closed) {
                    LocalOrderState rejected = new LocalOrderState(sending.getVisitId(), sending.getCart(), null, closed);
                    try {
                        orderStore.save(tableNumber, rejected);
                        orderState = rejected;
                    } catch (java.io.IOException storageError) {
                        showOrderError("Kunde inte spara varukorgen på enheten.", storageError, null);
                        return;
                    }
                    setCategory(currentCategory);
                    showOrderError("Beställningen avvisades. Varorna ligger kvar i varukorgen.", error, null);
                    return;
                }
            }
            showOrderError("Kunde inte bekräfta beställningen. Varorna ligger kvar i varukorgen.",
                    error, this::sendOrder);
        });
    }

    private void addConfirmedOrder(ConfirmedOrder order) {
        for (ConfirmedLine line : order.getLines()) {
            String lineId = String.valueOf(line.getId());
            if (activeTable.getSentOrders().stream().anyMatch(item -> lineId.equals(item.getId()))) continue;
            activeTable.getSentOrders().add(new CartItem(lineId, line.getName(), "",
                    line.getPrice(), line.getQuantity(), line.getCategory(),
                    orderOptions(line.getTemperature(), line.getSide()), line.getComment(), line.getDishId()));
        }
    }

    private void applyBill(VisitBill bill) {
        activeTable.getSentOrders().clear();
        for (ConfirmedOrder order : bill.getOrders()) addConfirmedOrder(order);
    }

    private void showHelaNotanDialog() {
        if (activeVisit == null) return;
        int visitId = activeVisit.getId();
        runOrderTask(() -> orderRepository.bill(visitId), bill -> {
            applyBill(bill);
            setCategory(currentCategory);

            StringBuilder details = new StringBuilder();
            for (CartItem item : activeTable.getSentOrders()) {
                long lineTotal = (long) item.getPrice() * item.getQuantity();
                details.append(item.getQuantity()).append("x ").append(item.getTitle())
                        .append(" - ").append(lineTotal).append(" kr\n");
                if (!item.getOptions().isEmpty()) details.append("   (").append(item.getOptions()).append(")\n");
                if (!item.getComment().isEmpty()) details.append("   Obs: ").append(item.getComment()).append("\n");
            }

            new AlertDialog.Builder(this)
                    .setTitle("Hela notan (" + activeTable.getName() + " - "
                            + (activeTable.getBookingName() != null ? activeTable.getBookingName() : "Gäst") + ")")
                    .setMessage(details.length() > 0 ? details + "\nTotal summa: " + bill.getTotal() + " kr"
                            : "Inga beställda varor på notan ännu.")
                    .setPositiveButton("Avsluta besök", (dialog, which) -> closeVisit())
                    .setNegativeButton("Stäng", null)
                    .show();
        }, error -> showOrderError("Kunde inte hämta notan.", error, this::showHelaNotanDialog));
    }

    private void closeVisit() {
        if (activeVisit == null || orderBusy) return;
        if (!activeTable.getCartItems().isEmpty()) {
            Toast.makeText(this, "Hantera varukorgen innan besöket avslutas.", Toast.LENGTH_LONG).show();
            return;
        }

        int tableNumber = activeTable.getId();
        int visitId = activeVisit.getId();
        runOrderTask(() -> {
            orderRepository.close(visitId);
            orderStore.clear(tableNumber);
            return null;
        }, ignored -> {
            showBordsOversikt();
            Toast.makeText(this, "Besöket avslutat!", Toast.LENGTH_SHORT).show();
        }, error -> showOrderError("Kunde inte avsluta besöket.", error, this::closeVisit));
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}
