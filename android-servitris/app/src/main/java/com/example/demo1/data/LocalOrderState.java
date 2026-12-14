package com.example.demo1.data;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class LocalOrderState {
    private final int visitId;
    private final List<DraftItem> cart;
    private final PendingOrder pending;
    private final boolean rejectedBecauseVisitClosed;
    private final List<String> pendingItemIds;

    public LocalOrderState(int visitId) {
        this(visitId, Collections.emptyList(), null, false);
    }

    public LocalOrderState(int visitId, List<DraftItem> cart, PendingOrder pending, boolean rejectedBecauseVisitClosed) {
        this(visitId, cart, pending, rejectedBecauseVisitClosed, Collections.emptyList());
    }

    public LocalOrderState(int visitId, List<DraftItem> cart, PendingOrder pending,
                           boolean rejectedBecauseVisitClosed, List<String> pendingItemIds) {
        this.visitId = visitId;
        this.cart = cart != null ? cart : Collections.emptyList();
        this.pending = pending;
        this.rejectedBecauseVisitClosed = rejectedBecauseVisitClosed;
        this.pendingItemIds = pendingItemIds;
    }

    public int getVisitId() { return visitId; }
    public List<DraftItem> getCart() { return cart; }
    public PendingOrder getPending() { return pending; }
    public boolean isRejectedBecauseVisitClosed() { return rejectedBecauseVisitClosed; }
    public List<String> getPendingItemIds() { return pendingItemIds; }

    public LocalOrderState prepareOrder() throws Exception {
        return prepareOrder(cart);
    }

    public LocalOrderState prepareOrder(List<DraftItem> selection) throws Exception {
        if (pending != null) return this;
        JSONArray lines = new JSONArray();
        List<String> ids = new ArrayList<>();
        for (DraftItem item : selection) {
            lines.put(item.orderLine());
            ids.add(item.getLocalId());
        }
        JSONObject payload = new JSONObject()
                .put("requestId", UUID.randomUUID().toString())
                .put("rader", lines);
        return new LocalOrderState(visitId, cart, new PendingOrder(visitId, payload.toString()),
                rejectedBecauseVisitClosed, ids);
    }
}
