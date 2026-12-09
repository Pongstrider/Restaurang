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

import com.example.demo1.api.ApiClient;
import com.example.demo1.api.ApiService;
import com.example.demo1.data.MenuDish;
import com.example.demo1.data.PayaraHttpClient;
import com.example.demo1.data.PayaraMenuRepository;
import com.example.demo1.data.PayaraOrderRepository;
import com.example.demo1.model.Meny;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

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

    private PayaraHttpClient httpClient;
    private PayaraMenuRepository menuRepository;
    private PayaraOrderRepository orderRepository;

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

        String apiUrl = BuildConfig.RESTAURANT_API_URL;
        httpClient = new PayaraHttpClient(apiUrl);
        menuRepository = new PayaraMenuRepository(httpClient);
        orderRepository = new PayaraOrderRepository(httpClient);

        initViews();
        initDefaultTables();
        for (TableInfoModel table : tables) {
            for (BookingItemData booking : bookings) {
                if (booking.getName().equals(table.getBookingName())) {
                    assignedBookingTables.put(booking.getName(), table.getName());
                    break;
                }
            }
        }
        renderTablesGrid();
        renderBookings();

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
        btnSendOrder.setOnClickListener(v -> sendOrder());
        btnOpenHelaNotan.setOnClickListener(v -> showHelaNotanDialog());
    }

    private void initDefaultTables() {
        tables.clear();
        tables.add(new TableInfoModel(1, "Bord 01", "2 platser", "LEDIGT", TableStatus.Ledig, 2, null, new ArrayList<>(), new ArrayList<>(), false, false, null, "Dryck"));
        tables.add(new TableInfoModel(2, "Bord 02", "4 platser", "UPPTAGET", TableStatus.Upptagen, 4, "Erik Johansson", new ArrayList<>(), new ArrayList<>(), true, true, null, "Dryck"));
        tables.add(new TableInfoModel(3, "Bord 03", "2 platser", "LEDIGT", TableStatus.Ledig, 2, null, new ArrayList<>(), new ArrayList<>(), false, false, null, "Dryck"));
        tables.add(new TableInfoModel(4, "Bord 04", "4 platser", "NEEDS ATTENTION", TableStatus.Attention, 4, null, new ArrayList<>(), new ArrayList<>(), true, true, "Förrätt och varmrätt är klara att hämtas i köket!", "Varmrätt"));
        tables.add(new TableInfoModel(5, "Bord 05", "4 platser", "UPPTAGET", TableStatus.Upptagen, 4, "Johan Svensson", new ArrayList<>(), new ArrayList<>(), true, false, null, "Dryck"));
        tables.add(new TableInfoModel(6, "Bord 06", "2 platser", "LEDIGT", TableStatus.Ledig, 2, null, new ArrayList<>(), new ArrayList<>(), false, false, null, "Dryck"));
        tables.add(new TableInfoModel(7, "Bord 07", "6 platser", "UPPTAGET", TableStatus.Upptagen, 6, null, new ArrayList<>(), new ArrayList<>(), true, true, null, "Dryck"));
        tables.add(new TableInfoModel(8, "Bord 08", "4 platser", "LEDIGT", TableStatus.Ledig, 4, null, new ArrayList<>(), new ArrayList<>(), false, false, null, "Dryck"));
        tables.add(new TableInfoModel(9, "Bord 09", "2 platser", "LEDIGT", TableStatus.Ledig, 2, null, new ArrayList<>(), new ArrayList<>(), false, false, null, "Dryck"));
        tables.add(new TableInfoModel(10, "Bord 10", "4 platser", "NEEDS ATTENTION", TableStatus.Attention, 4, "Kalle Karlsson", new ArrayList<>(), new ArrayList<>(), true, true, "Efterrätt redo att plockas upp i köket!", "Efterrätt"));
        tables.add(new TableInfoModel(11, "Bord 11", "4 platser", "UPPTAGET", TableStatus.Upptagen, 4, "Maria Olsson", new ArrayList<>(), new ArrayList<>(), true, false, null, "Dryck"));
        tables.add(new TableInfoModel(12, "Bord 12", "6 platser", "LEDIGT", TableStatus.Ledig, 6, null, new ArrayList<>(), new ArrayList<>(), false, false, null, "Dryck"));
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
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = dpToPx(100);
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
        if (table.getStatus() == TableStatus.Ledig) {
            new AlertDialog.Builder(this)
                    .setTitle(table.getName() + " är ledigt")
                    .setMessage("Har gästen en befintlig bokning eller är det en drop-in (ej bokat)?")
                    .setPositiveButton("Bokning", (dialog, which) -> {
                        showBookingSelectDialog(table);
                    })
                    .setNeutralButton("Drop-in", (dialog, which) -> {
                        table.setStatus(TableStatus.Upptagen);
                        table.setStatusText("UPPTAGET");
                        table.setBookingName("Walk-in");
                        openBestallning(table);
                    })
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
                table.setStatus(TableStatus.Upptagen);
                table.setStatusText("UPPTAGET");
                table.setBookingName(booking.getName());
                table.setGuestCount(booking.getGuests());
                assignedBookingTables.put(booking.getName(), table.getName());
                renderBookings();
                openBestallning(table);
            });
        }
        picker.show();
    }

    private void openBestallning(TableInfoModel table) {
        activeTable = table;
        viewBordsOversikt.setVisibility(View.GONE);
        viewBestallning.setVisibility(View.VISIBLE);

        txtActiveTableName.setText(table.getName());
        txtActiveTableInfo.setText(table.getGuestCount() + " gäster" + (table.getBookingName() != null ? " · " + table.getBookingName() : ""));

        setCategory(table.getCurrentCategory());
    }

    private void showBordsOversikt() {
        viewBestallning.setVisibility(View.GONE);
        viewBordsOversikt.setVisibility(View.VISIBLE);
        renderTablesGrid();
        renderBookings();
    }

    private void setCategory(String category) {
        currentCategory = category;
        if (activeTable != null) activeTable.setCurrentCategory(category);
        txtCategoryTitle.setText(category);
        btnSendOrder.setText("Dryck".equals(category) ? "Lägg till notan" : "Skicka till köket");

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

    private void fetchMenu() {
        progressMenu.setVisibility(View.VISIBLE);

        ApiService apiService = ApiClient.getApi();
        apiService.getMeny().enqueue(new Callback<List<Meny>>() {
            @Override
            public void onResponse(Call<List<Meny>> call, Response<List<Meny>> response) {
                progressMenu.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    fetchedMenuDishes.clear();
                    for (Meny m : response.body()) {
                        fetchedMenuDishes.add(new MenuDish(
                                m.getId(), m.getNamn(), "Smakrik rätt från Antons Skafferi",
                                m.getPris(), "Dryck", new ArrayList<>(), new ArrayList<>()
                        ));
                    }
                    renderMenuItems();
                } else {
                    fetchMenuFromPayaraRepository();
                }
            }

            @Override
            public void onFailure(Call<List<Meny>> call, Throwable t) {
                fetchMenuFromPayaraRepository();
            }
        });
    }

    private void fetchMenuFromPayaraRepository() {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                List<MenuDish> menu = menuRepository.getMenu();
                mainHandler.post(() -> {
                    progressMenu.setVisibility(View.GONE);
                    fetchedMenuDishes.clear();
                    fetchedMenuDishes.addAll(menu);
                    renderMenuItems();
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    progressMenu.setVisibility(View.GONE);
                    loadFallbackMenu();
                    renderMenuItems();
                });
            }
        });
    }

    private void loadFallbackMenu() {
        if (!fetchedMenuDishes.isEmpty()) return;
        List<String> steaks = new ArrayList<>();
        steaks.add("Rare"); steaks.add("Medium Rare"); steaks.add("Medium"); steaks.add("Well Done");
        List<String> sides = new ArrayList<>();
        sides.add("Pommes"); sides.add("Potatisgratäng"); sides.add("Klyftpotatis");

        fetchedMenuDishes.add(new MenuDish(1, "Husets Rödvin", "Ett fylligt rött vin från Italien (glas)", 85, "Dryck", new ArrayList<>(), new ArrayList<>()));
        fetchedMenuDishes.add(new MenuDish(2, "Lokal Ljus Öl", "Kall och fräsch lager på fat (50cl)", 65, "Dryck", new ArrayList<>(), new ArrayList<>()));
        fetchedMenuDishes.add(new MenuDish(3, "Bubbelvatten", "Kolsyrat mineralvatten med citron", 30, "Dryck", new ArrayList<>(), new ArrayList<>()));

        fetchedMenuDishes.add(new MenuDish(4, "Toast Skagen", "Klassisk Toast Skagen med löjrom, färsk dill och citron", 125, "Förrätt", new ArrayList<>(), new ArrayList<>()));
        fetchedMenuDishes.add(new MenuDish(5, "Vitlöksbröd", "Rostat bröd med örtsmör och aioli", 65, "Förrätt", new ArrayList<>(), new ArrayList<>()));

        fetchedMenuDishes.add(new MenuDish(6, "Oxfilé med rödvinssås", "Grillad oxfilé med rödvinssås och valbara tillbehör", 295, "Varmrätt", steaks, sides));
        fetchedMenuDishes.add(new MenuDish(7, "Smörstekt Gös", "Gösfilé med dillpotatis, pressad gurka och brynt smör", 265, "Varmrätt", new ArrayList<>(), new ArrayList<>()));

        fetchedMenuDishes.add(new MenuDish(8, "Vaniljglass med bär", "Äkta vaniljglass med varma hallon och maräng", 75, "Efterrätt", new ArrayList<>(), new ArrayList<>()));
        fetchedMenuDishes.add(new MenuDish(9, "Chokladfondant", "Nybakad chokladfondant med vispgrädde", 95, "Efterrätt", new ArrayList<>(), new ArrayList<>()));
    }

    private void renderMenuItems() {
        layoutMenuItems.removeAllViews();
        if (fetchedMenuDishes.isEmpty()) loadFallbackMenu();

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

    private void sendOrder() {
        if (activeTable == null) return;

        List<CartItem> itemsForCourse = new ArrayList<>();
        for (CartItem item : activeTable.getCartItems()) {
            if (currentCategory.equals(item.getCategory())) itemsForCourse.add(item);
        }
        if (itemsForCourse.isEmpty()) {
            Toast.makeText(this, "Inga artiklar tillagda för " + currentCategory, Toast.LENGTH_SHORT).show();
            return;
        }

        activeTable.getSentOrders().addAll(itemsForCourse);
        activeTable.getCartItems().removeAll(itemsForCourse);

        String confirmation = "Dryck".equals(currentCategory)
                ? "Tillagt på notan" : "Beställning skickad till köket!";
        Toast.makeText(this, confirmation, Toast.LENGTH_LONG).show();

        String nextCategory = switch (currentCategory) {
            case "Dryck" -> "Förrätt";
            case "Förrätt" -> "Varmrätt";
            case "Varmrätt" -> "Efterrätt";
            default -> currentCategory;
        };
        setCategory(nextCategory);
    }

    private void showHelaNotanDialog() {
        if (activeTable == null) return;
        int totalSum = 0;
        StringBuilder sb = new StringBuilder();
        for (CartItem item : activeTable.getSentOrders()) {
            int itemTotal = item.getPrice() * item.getQuantity();
            totalSum += itemTotal;
            sb.append(item.getQuantity()).append("x ").append(item.getTitle()).append(" - ").append(itemTotal).append(" kr\n");
            if (!item.getOptions().isEmpty()) {
                sb.append("   (").append(item.getOptions()).append(")\n");
            }
            if (!item.getComment().isEmpty()) {
                sb.append("   Obs: ").append(item.getComment()).append("\n");
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("Hela notan (" + activeTable.getName() + " - " + (activeTable.getBookingName() != null ? activeTable.getBookingName() : "Gäst") + ")")
                .setMessage(sb.length() > 0 ? sb.toString() + "\nTotal summa: " + totalSum + " kr" : "Inga beställda varor på notan ännu.")
                .setPositiveButton("Avsluta besök", (dialog, which) -> {
                    activeTable.setStatus(TableStatus.Ledig);
                    activeTable.setStatusText("LEDIGT");
                    activeTable.setBookingName(null);
                    activeTable.setCurrentCategory("Dryck");
                    activeTable.getSentOrders().clear();
                    activeTable.getCartItems().clear();
                    showBordsOversikt();
                    Toast.makeText(this, "Besöket avslutat!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Stäng", null)
                .show();
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}
