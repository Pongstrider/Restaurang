package com.example.demo1.data;

public class PendingOrder {
    private final int visitId;
    private final String payload;

    public PendingOrder(int visitId, String payload) {
        this.visitId = visitId;
        this.payload = payload;
    }

    public int getVisitId() { return visitId; }
    public String getPayload() { return payload; }
}
