package com.example.demo1;

public class BookingItemData {
    private final String name;
    private final String timeAndGuests;
    private final int guests;

    public BookingItemData(String name, String timeAndGuests, int guests) {
        this.name = name;
        this.timeAndGuests = timeAndGuests;
        this.guests = guests;
    }

    public String getName() { return name; }
    public String getTimeAndGuests() { return timeAndGuests; }
    public int getGuests() { return guests; }
}
