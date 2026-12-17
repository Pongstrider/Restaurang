package com.example.demo1.data;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class PayaraOrderRepository {
    private final PayaraHttpClient http;

    public PayaraOrderRepository(PayaraHttpClient http) {
        this.http = http;
    }

    public List<DiningTable> tables() throws Exception {
        JSONArray array = new JSONArray(http.get("bord"));
        List<DiningTable> list = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject row = array.getJSONObject(i);
            JSONObject visitJson = row.optJSONObject("besok");
            Visit visit = visitJson != null ? toVisit(visitJson) : null;
            List<String> readyFood = new ArrayList<>();
            JSONArray ready = row.optJSONArray("klarMat");
            if (ready != null) {
                for (int r = 0; r < ready.length(); r++) readyFood.add(ready.getString(r));
            }
            list.add(new DiningTable(row.getInt("bordNr"), row.getInt("platser"), visit, readyFood));
        }
        return list;
    }

    /** Servitrisen har hämtat den klara maten i köket. */
    public void pickedUp(int visit) throws Exception {
        http.post("besok/" + visit + "/hamtat", "{}");
    }

    /** Dagens bokningar från kundsidan. */
    public List<com.example.demo1.BookingItemData> bookings() throws Exception {
        JSONArray array = new JSONArray(http.get("bokningar"));
        List<com.example.demo1.BookingItemData> list = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject row = array.getJSONObject(i);
            int guests = row.getInt("antal");
            Integer table = row.isNull("bordNr") ? null : row.getInt("bordNr");
            list.add(new com.example.demo1.BookingItemData(row.getInt("id"), row.getString("namn"),
                    row.getString("tid") + " · " + guests + (guests == 1 ? " gäst" : " gäster"), guests, table));
        }
        return list;
    }

    /** Markerar bokningen som placerad vid bordet och kopplar den till bordsbesöket. */
    public void placeBooking(int booking, int table, int visit) throws Exception {
        JSONObject payload = new JSONObject().put("bordNr", table).put("besokId", visit);
        http.post("bokningar/" + booking + "/placera", payload.toString());
    }

    public Visit activeVisit(int table) throws Exception {
        String res = http.get("bord/" + table + "/aktivt-besok");
        if (res == null || res.trim().isEmpty()) return null;
        return toVisit(new JSONObject(res));
    }

    public Visit openVisit(int table, String name, int guests) throws Exception {
        JSONObject payload = new JSONObject()
                .put("gastnamn", name != null ? name : JSONObject.NULL)
                .put("gastantal", Math.max(1, guests));
        String res = http.post("bord/" + table + "/besok", payload.toString());
        return toVisit(new JSONObject(res));
    }

    public ConfirmedOrder send(PendingOrder pending) throws Exception {
        String res = http.post("besok/" + pending.getVisitId() + "/bestallningar", pending.getPayload());
        return toOrder(new JSONObject(res));
    }

    public VisitBill bill(int visit) throws Exception {
        JSONObject res = new JSONObject(http.get("besok/" + visit + "/bestallningar"));
        Visit visitObj = toVisit(res.getJSONObject("besok"));

        JSONArray ordersArray = res.getJSONArray("bestallningar");
        List<ConfirmedOrder> orders = new ArrayList<>();
        for (int i = 0; i < ordersArray.length(); i++) {
            orders.add(toOrder(ordersArray.getJSONObject(i)));
        }

        long total = res.getLong("total");
        int openTickets = res.getInt("oppnaKokslappar");
        return new VisitBill(visitObj, orders, total, openTickets);
    }

    public void close(int visit) throws Exception {
        http.post("besok/" + visit + "/avsluta", "{}");
    }

    private Visit toVisit(JSONObject json) throws Exception {
        return new Visit(
                json.getInt("id"),
                json.getInt("bordNr"),
                json.getInt("gastantal"),
                stringOrNull(json, "gastnamn"),
                !json.isNull("avslutadTid")
        );
    }

    private ConfirmedOrder toOrder(JSONObject json) throws Exception {
        JSONArray rader = json.getJSONArray("rader");
        List<ConfirmedLine> lines = new ArrayList<>();
        for (int i = 0; i < rader.length(); i++) {
            JSONObject row = rader.getJSONObject(i);
            lines.add(new ConfirmedLine(
                    row.getInt("id"),
                    row.getInt("rattId"),
                    row.getString("namn"),
                    row.getString("kategori"),
                    row.getInt("enhetspris"),
                    row.getInt("antal"),
                    stringOrNull(row, "stekgrad"),
                    stringOrNull(row, "tillbehor"),
                    row.isNull("kommentar") ? "" : row.optString("kommentar", "")
            ));
        }
        return new ConfirmedOrder(json.getInt("id"), json.getInt("besokId"), lines);
    }

    private static String stringOrNull(JSONObject json, String key) {
        return json.isNull(key) ? null : json.optString(key, null);
    }
}
