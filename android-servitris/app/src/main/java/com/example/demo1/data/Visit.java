package com.example.demo1.data;

public class Visit {
    private final int id;
    private final int table;
    private final int guests;
    private final String guestName;
    private final boolean closed;

    public Visit(int id, int table, int guests, String guestName, boolean closed) {
        this.id = id;
        this.table = table;
        this.guests = guests;
        this.guestName = guestName;
        this.closed = closed;
    }

    public int getId() { return id; }
    public int getTable() { return table; }
    public int getGuests() { return guests; }
    public String getGuestName() { return guestName; }
    public boolean isClosed() { return closed; }
}
