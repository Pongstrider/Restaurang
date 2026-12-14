package se.antonsskafferi.koksvy.data;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.MainThread;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import se.antonsskafferi.koksvy.model.Course;
import se.antonsskafferi.koksvy.model.Dish;
import se.antonsskafferi.koksvy.model.Order;
import se.antonsskafferi.koksvy.model.Portion;
import se.antonsskafferi.koksvy.model.Ticket;
import se.antonsskafferi.koksvy.model.TicketState;
import se.antonsskafferi.koksvy.schedule.CourseScheduler;
import se.antonsskafferi.koksvy.schedule.KitchenClock;
import se.antonsskafferi.koksvy.schedule.ScheduleConfig;

/**
 * Hämtar kökslapparna från backend på Payara (GET tickets var 3:e sekund) och skickar
 * "rättgång klar" med POST tickets/{id}/done.
 *
 * Backend känner bara till LAGA och KLAR. Rättgångsordningen och nedkylningen ("Väntar") räknas
 * i appen av samma {@link CourseScheduler} som mocken använder: beställningens första ej klara
 * rättgång är LAGA, nästa blir VANTAR från föregående rättgångs doneAt, resten KOMMANDE.
 * Skicka nu, Fördröj, Pausa och flytta kort är lokala för den här skärmen.
 *
 * Trådar: nätverk på en bakgrundstråd (ExecutorService); schemaläggaren och all LiveData
 * ändras bara på huvudtråden.
 */
public class PayaraOrderRepository implements OrderRepository {

    private static final String TAG = "PayaraOrderRepository";
    private static final long POLL_MS = 3_000;
    private static final long TICK_MS = 1_000;
    private static final int CONNECT_TIMEOUT_MS = 3_000;
    private static final int READ_TIMEOUT_MS = 5_000;

    /** Kan bytas från huvudtråden (serveradress-dialogen) och läses på bakgrundstråden. */
    private volatile String baseUrl;
    private final KitchenClock clock;
    private final CourseScheduler scheduler;

    private final MutableLiveData<List<Ticket>> ticketsLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<Ticket>> activeLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<Ticket>> waitingLiveData = new MutableLiveData<>();
    private final MutableLiveData<Order> newOrderEvents = new MutableLiveData<>();
    /** true = servern svarade senast, false = ingen anslutning. Startar som "okänt" (true). */
    private final MutableLiveData<Boolean> serverConnection = new MutableLiveData<>(true);

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService io = Executors.newSingleThreadScheduledExecutor();

    /** Svepta lappar vars POST pågår. Rörs inte av synkningen. */
    private final Set<String> pendingDone = ConcurrentHashMap.newKeySet();
    /** Lappar vars POST misslyckades – skickas igen före nästa hämtning. */
    private final Set<String> retryDone = ConcurrentHashMap.newKeySet();

    /** Första lyckade hämtningen visar inte "Ny beställning" för allt som redan fanns. */
    private boolean firstSyncDone;

    /**
     * Servitrisappen skickar varje rättgång som en egen beställning (eget orderId). Köket vill se
     * bordets rättgångar i ordning, så beställningar från samma bordsbesök läggs i samma grupp.
     * Gruppens id = första beställningens orderId (visas som ordernummer på kortet).
     *
     * orderId -> besöks-id (0 = okänt/avslutat besök). Skrivs på bakgrundstråden.
     */
    private final Map<Integer, Integer> orderVisit = new ConcurrentHashMap<>();
    /** orderId -> grupp. Bara huvudtråden. */
    private final Map<Integer, Integer> orderGroup = new HashMap<>();
    /** besöks-id -> grupper (äldst först). Bara huvudtråden. */
    private final Map<Integer, List<Integer>> visitGroups = new HashMap<>();
    /** Lokalt lapp-id (grupp-RÄTTGÅNG) <-> serverns lapp-id (orderId-RÄTTGÅNG). */
    private final Map<String, String> serverIdByLocal = new ConcurrentHashMap<>();
    private final Map<String, String> localIdByServer = new HashMap<>();

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (scheduler.tick()) publish();
            main.postDelayed(this, TICK_MS);
        }
    };

    PayaraOrderRepository(String baseUrl, KitchenClock clock, ScheduleConfig config) {
        this.baseUrl = withTrailingSlash(baseUrl);
        this.clock = clock;
        this.scheduler = new CourseScheduler(clock, config);

        publish();
        main.postDelayed(tick, TICK_MS);
        io.scheduleWithFixedDelay(this::pollOnce, 0, POLL_MS, TimeUnit.MILLISECONDS);
    }

    /** Byter backend-adress. Nästa anrop går till den nya adressen. */
    public void setBaseUrl(String baseUrl) {
        this.baseUrl = withTrailingSlash(baseUrl);
    }

    private static String withTrailingSlash(String url) {
        return url.endsWith("/") ? url : url + "/";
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
    public LiveData<Boolean> getServerConnection() {
        return serverConnection;
    }

    /**
     * Kortet försvinner direkt (optimistiskt) och POST skickas i bakgrunden. Misslyckas den läggs
     * kortet tillbaka och anropet görs om vid nästa hämtning.
     */
    @Override
    @MainThread
    public boolean markCourseDone(String ticketId) {
        if (!scheduler.markDone(ticketId)) return false;
        publish();
        pendingDone.add(ticketId);
        io.execute(() -> {
            boolean ok = postDone(serverId(ticketId));
            main.post(() -> {
                pendingDone.remove(ticketId);
                if (!ok) {
                    retryDone.add(ticketId);
                    if (scheduler.reopen(ticketId)) publish();
                }
            });
        });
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

    // ---------------------------------------------------------------- Bakgrundstråden

    /** En runda: skicka om misslyckade "klar", hämta alla lappar, synka på huvudtråden. */
    private void pollOnce() {
        try {
            for (String id : new ArrayList<>(retryDone)) {
                if (postDone(serverId(id))) retryDone.remove(id);
            }
            List<RemoteTicket> remote = parseTickets(get("tickets"));
            resolveVisits(remote);
            Map<Integer, Integer> visits = new HashMap<>(orderVisit);
            serverConnection.postValue(true);
            main.post(() -> sync(remote, visits));
        } catch (IOException | JSONException | RuntimeException e) {
            Log.w(TAG, "Kunde inte hämta tickets: " + e);
            serverConnection.postValue(false);
        }
    }

    /**
     * Tar reda på vilket bordsbesök varje ny beställning hör till: GET bord ger aktiva besök,
     * GET besok/{id}/bestallningar ger besökets beställningar. Görs bara när det finns
     * beställningar som inte redan är kända. Beställningar vars besök är avslutat får 0.
     */
    private void resolveVisits(List<RemoteTicket> remote) throws IOException, JSONException {
        Set<Integer> unknown = new HashSet<>();
        Set<Integer> tables = new HashSet<>();
        for (RemoteTicket rt : remote) {
            if (!orderVisit.containsKey(rt.orderId)) {
                unknown.add(rt.orderId);
                tables.add(rt.table);
            }
        }
        if (unknown.isEmpty()) return;

        JSONArray bord = new JSONArray(get("bord"));
        for (int i = 0; i < bord.length(); i++) {
            JSONObject table = bord.getJSONObject(i);
            if (!tables.contains(table.optInt("bordNr")) || table.isNull("besok")) continue;
            int visitId = table.getJSONObject("besok").getInt("id");
            JSONObject bill = new JSONObject(get("besok/" + visitId + "/bestallningar"));
            JSONArray orders = bill.optJSONArray("bestallningar");
            if (orders == null) continue;
            for (int o = 0; o < orders.length(); o++) {
                orderVisit.put(orders.getJSONObject(o).getInt("id"), visitId);
            }
        }
        for (Integer orderId : unknown) orderVisit.putIfAbsent(orderId, 0);
    }

    /** Serverns lapp-id för ett lokalt lapp-id (samma om beställningen är sin egen grupp). */
    private String serverId(String localId) {
        String id = serverIdByLocal.get(localId);
        return id != null ? id : localId;
    }

    /** @return true om servern tog emot (2xx) eller lappen inte finns (404 – inget att göra om). */
    private boolean postDone(String ticketId) {
        HttpURLConnection c = null;
        try {
            String id = URLEncoder.encode(ticketId, "UTF-8");
            c = open("tickets/" + id + "/done", "POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = c.getOutputStream()) {
                out.write(body);
            }
            int code = c.getResponseCode();
            if (code / 100 == 2 || code == 404) {
                if (code == 404) Log.w(TAG, "Lappen " + ticketId + " finns inte på servern");
                return true;
            }
            Log.w(TAG, "POST done " + ticketId + " gav HTTP " + code);
            return false;
        } catch (IOException e) {
            Log.w(TAG, "POST done " + ticketId + " misslyckades: " + e);
            serverConnection.postValue(false);
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private String get(String path) throws IOException {
        HttpURLConnection c = open(path, "GET");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            return readAll(c.getInputStream());
        } finally {
            c.disconnect();
        }
    }

    private HttpURLConnection open(String path, String method) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(CONNECT_TIMEOUT_MS);
        c.setReadTimeout(READ_TIMEOUT_MS);
        c.setUseCaches(false);
        c.setRequestProperty("Accept", "application/json");
        return c;
    }

    private static String readAll(InputStream in) throws IOException {
        try (InputStream input = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = input.read(buffer)) != -1) out.write(buffer, 0, n);
            return out.toString("UTF-8");
        }
    }

    // ---------------------------------------------------------------- JSON -> modell

    /** En lapp som servern skickar den. */
    private static final class RemoteTicket {
        final String id;
        final int orderId;
        final int table;
        final Course course;
        final boolean done;
        final long orderedAt;
        @Nullable final Long doneAt;
        final List<Dish> dishes;

        RemoteTicket(String id, int orderId, int table, Course course, boolean done,
                     long orderedAt, @Nullable Long doneAt, List<Dish> dishes) {
            this.id = id;
            this.orderId = orderId;
            this.table = table;
            this.course = course;
            this.done = done;
            this.orderedAt = orderedAt;
            this.doneAt = doneAt;
            this.dishes = dishes;
        }
    }

    private static List<RemoteTicket> parseTickets(String json) throws JSONException {
        JSONArray array = new JSONArray(json);
        List<RemoteTicket> result = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.getJSONObject(i);
            Course course;
            try {
                course = Course.valueOf(o.getString("course"));
            } catch (IllegalArgumentException unknown) {
                continue; // Okänd rättgång – hoppa över
            }
            JSONArray dishArray = o.optJSONArray("dishes");
            List<Dish> dishes = new ArrayList<>();
            if (dishArray != null) {
                for (int d = 0; d < dishArray.length(); d++) {
                    dishes.add(parseDish(dishArray.getJSONObject(d)));
                }
            }
            result.add(new RemoteTicket(
                    o.getString("id"),
                    o.getInt("orderId"),
                    o.getInt("table"),
                    course,
                    "KLAR".equals(o.optString("state")),
                    o.getLong("orderedAt"),
                    optLong(o, "doneAt"),
                    dishes));
        }
        return result;
    }

    /**
     * { namn, antal, stekgrad, tillbehor, kommentar } -> "2 st namn", stekgrad/tillbehör under
     * namnet, kommentaren som notering (eller allergi om den nämner allergi) på varje portion.
     */
    private static Dish parseDish(JSONObject o) throws JSONException {
        int quantity = Math.max(1, o.optInt("antal", 1));
        String name = o.getString("namn");

        List<String> optionParts = new ArrayList<>(2);
        String temperature = optString(o, "stekgrad");
        String side = optString(o, "tillbehor");
        if (temperature != null) optionParts.add(temperature);
        if (side != null) optionParts.add(side);
        String options = optionParts.isEmpty() ? null : android.text.TextUtils.join(" · ", optionParts);

        List<Portion> portions = new ArrayList<>();
        String comment = optString(o, "kommentar");
        if (comment != null) {
            Portion portion = commentToPortion(comment);
            // Kommentaren gäller hela raden, alltså varje portion.
            for (int i = 0; i < quantity; i++) portions.add(portion);
        }
        return new Dish(quantity, name, options, portions);
    }

    /** "Allergi: nötter" -> allergi "nötter"; allt annat blir en notering. */
    private static Portion commentToPortion(String comment) {
        String lower = comment.toLowerCase(Locale.ROOT);
        if (lower.startsWith("allergi")) {
            String rest = comment.substring("allergi".length()).replaceFirst("^[\\s:–-]+", "").trim();
            return Portion.allergy(rest.isEmpty() ? comment : rest);
        }
        if (lower.contains("allergi")) return Portion.allergy(comment);
        return Portion.note(comment);
    }

    @Nullable
    private static String optString(JSONObject o, String key) {
        if (!o.has(key) || o.isNull(key)) return null;
        String value = o.optString(key, "").trim();
        return value.isEmpty() ? null : value;
    }

    @Nullable
    private static Long optLong(JSONObject o, String key) {
        if (!o.has(key) || o.isNull(key)) return null;
        return o.optLong(key);
    }

    // ---------------------------------------------------------------- Synkning (huvudtråden)

    @MainThread
    private void sync(List<RemoteTicket> remote, Map<Integer, Integer> visits) {
        // Äldsta beställningen först, så att rättgångarna läggs in i den ordning de skickades.
        Map<Integer, List<RemoteTicket>> byOrder = new TreeMap<>();
        for (RemoteTicket rt : remote) {
            List<RemoteTicket> list = byOrder.get(rt.orderId);
            if (list == null) {
                list = new ArrayList<>();
                byOrder.put(rt.orderId, list);
            }
            list.add(rt);
        }

        boolean changed = false;
        List<Order> newOrders = new ArrayList<>();
        for (Map.Entry<Integer, List<RemoteTicket>> e : byOrder.entrySet()) {
            List<RemoteTicket> tickets = e.getValue();
            Collections.sort(tickets, (a, b) -> a.course.compareTo(b.course));

            if (!orderGroup.containsKey(e.getKey())) {
                int group = chooseGroup(e.getKey(), tickets, visits);
                orderGroup.put(e.getKey(), group);
                Map<Course, List<Dish>> dishes = new EnumMap<>(Course.class);
                boolean anyOpen = false;
                for (RemoteTicket rt : tickets) {
                    String localId = Ticket.idFor(group, rt.course);
                    serverIdByLocal.put(localId, rt.id);
                    localIdByServer.put(rt.id, localId);
                    if (scheduler.addCourse(group, rt.table, rt.course, rt.dishes, rt.orderedAt)) {
                        changed = true;
                    }
                    dishes.put(rt.course, rt.dishes);
                    anyOpen |= !rt.done;
                }
                RemoteTicket first = tickets.get(0);
                if (anyOpen) newOrders.add(new Order(first.orderId, first.table, first.orderedAt, dishes));
            }

            // Rättgångar som är klara på servern (i rättgångsordning, så att nedkylningen
            // räknas från rätt doneAt).
            for (RemoteTicket rt : tickets) {
                String localId = localIdByServer.get(rt.id);
                if (!rt.done || localId == null || pendingDone.contains(localId)) continue;
                Ticket local = scheduler.find(localId);
                if (local == null || local.getState() == TicketState.KLAR) continue;
                long doneAt = rt.doneAt != null ? rt.doneAt : clock.now();
                if (scheduler.applyDone(localId, doneAt)) changed = true;
                retryDone.remove(localId);
            }
        }

        if (scheduler.tick()) changed = true;
        if (changed || !firstSyncDone) publish();

        if (firstSyncDone) {
            for (Order order : newOrders) {
                Log.i(TAG, "Ny beställning #" + order.getOrderId() + " från bord " + order.getTable());
                newOrderEvents.setValue(order);
            }
        }
        firstSyncDone = true;
    }

    /**
     * Gruppen en ny beställning hamnar i: senaste gruppen för samma bordsbesök som inte redan har
     * någon av beställningens rättgångar. Annars (okänt besök, eller t.ex. en andra förrätt) blir
     * beställningen en egen grupp.
     */
    @MainThread
    private int chooseGroup(int orderId, List<RemoteTicket> tickets, Map<Integer, Integer> visits) {
        Integer visit = visits.get(orderId);
        if (visit == null || visit == 0) return orderId;
        List<Integer> groups = visitGroups.get(visit);
        if (groups == null) {
            groups = new ArrayList<>();
            visitGroups.put(visit, groups);
        }
        for (int i = groups.size() - 1; i >= 0; i--) {
            int group = groups.get(i);
            boolean clash = false;
            for (RemoteTicket rt : tickets) {
                if (scheduler.find(Ticket.idFor(group, rt.course)) != null) {
                    clash = true;
                    break;
                }
            }
            if (!clash) return group;
        }
        groups.add(orderId);
        return orderId;
    }

    /** Köerna först och hela listan sist, så att den sista uppdateringen alltid är komplett. */
    @MainThread
    private void publish() {
        activeLiveData.setValue(Collections.unmodifiableList(scheduler.getActiveQueue()));
        waitingLiveData.setValue(Collections.unmodifiableList(scheduler.getWaitingQueue()));
        ticketsLiveData.setValue(scheduler.getTickets());
    }
}
