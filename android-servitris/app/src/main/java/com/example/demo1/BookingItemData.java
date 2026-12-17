package com.example.demo1;

/** En bordsbokning från kundsidan (GET bokningar). */
public class BookingItemData {
    private final int id;
    private final String name;
    private final String timeAndGuests;
    private final int guests;
    private final Integer tableNumber;

    public BookingItemData(int id, String name, String timeAndGuests, int guests, Integer tableNumber) {
        this.id = id;
        this.name = name;
        this.timeAndGuests = timeAndGuests;
        this.guests = guests;
        this.tableNumber = tableNumber;
    }

    public int getId() { return id; }
    /** Bordet bokningen är placerad vid, eller null om den inte är placerad än. */
    public Integer getTableNumber() { return tableNumber; }

    public String getName() { return name; }
    public String getTimeAndGuests() { return timeAndGuests; }
    public int getGuests() { return guests; }
}
