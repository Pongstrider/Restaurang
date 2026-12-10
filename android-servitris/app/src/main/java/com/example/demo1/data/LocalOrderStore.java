package com.example.demo1.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class LocalOrderStore {
    private final SharedPreferences preferences;
    private final String prefix;

    public LocalOrderStore(Context context, String server) {
        this.preferences = context.getSharedPreferences("dining_orders", Context.MODE_PRIVATE);
        String trimmedServer = server.endsWith("/") ? server.substring(0, server.length() - 1) : server;
        this.prefix = trimmedServer + ":";
    }

    public LocalOrderState load(int table) {
        try {
            String raw = preferences.getString(prefix + table, null);
            if (raw == null) return null;
            JSONObject json = new JSONObject(raw);
            int visitId = json.getInt("visitId");

            JSONArray cartArray = json.getJSONArray("cart");
            List<DraftItem> cart = new ArrayList<>();
            for (int i = 0; i < cartArray.length(); i++) {
                JSONObject item = cartArray.getJSONObject(i);
                cart.add(new DraftItem(
                        item.getString("localId"),
                        item.getInt("rattId"),
                        item.getString("namn"),
                        item.getString("beskrivning"),
                        item.getString("kategori"),
                        item.getInt("enhetspris"),
                        item.getInt("antal"),
                        stringOrNull(item, "stekgrad"),
                        stringOrNull(item, "tillbehor"),
                        item.getString("kommentar")
                ));
            }

            PendingOrder pending = null;
            String pendingPayload = stringOrNull(json, "pending");
            if (pendingPayload != null) {
                pending = new PendingOrder(visitId, pendingPayload);
            }

            boolean rejected = json.optBoolean("rejectedBecauseVisitClosed");
            List<String> pendingIds = new ArrayList<>();
            JSONArray savedIds = json.optJSONArray("pendingItemIds");
            if (savedIds != null) {
                for (int i = 0; i < savedIds.length(); i++) pendingIds.add(savedIds.getString(i));
            } else if (pending != null) {
                for (DraftItem item : cart) pendingIds.add(item.getLocalId());
            }
            return new LocalOrderState(visitId, cart, pending, rejected, pendingIds);
        } catch (Exception e) {
            return null;
        }
    }

    public void save(int table, LocalOrderState state) throws IOException {
        try {
            JSONArray items = new JSONArray();
            for (DraftItem item : state.getCart()) {
                items.put(item.localJson());
            }
            JSONObject json = new JSONObject()
                    .put("visitId", state.getVisitId())
                    .put("cart", items)
                    .put("pending", state.getPending() != null ? state.getPending().getPayload() : JSONObject.NULL)
                    .put("pendingItemIds", new JSONArray(state.getPendingItemIds()))
                    .put("rejectedBecauseVisitClosed", state.isRejectedBecauseVisitClosed());

            if (!preferences.edit().putString(prefix + table, json.toString()).commit()) {
                throw new IOException("Kunde inte spara varukorgen på enheten.");
            }
        } catch (Exception e) {
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("Kunde inte spara varukorgen på enheten.", e);
        }
    }

    public void clear(int table) throws IOException {
        if (!preferences.edit().remove(prefix + table).commit()) {
            throw new IOException("Kunde inte rensa det avslutade besöket på enheten.");
        }
    }

    private static String stringOrNull(JSONObject json, String key) {
        return json.isNull(key) ? null : json.optString(key, null);
    }
}
