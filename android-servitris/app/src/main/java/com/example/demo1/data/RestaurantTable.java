package com.example.demo1.data;

public class RestaurantTable {
    private final int id;
    private final String name;
    private final int seats;
    private final TableAvailability status;

    public RestaurantTable(int id, String name, int seats, TableAvailability status) {
        this.id = id;
        this.name = name;
        this.seats = seats;
        this.status = status;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public int getSeats() { return seats; }
    public TableAvailability getStatus() { return status; }
}
