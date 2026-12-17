package com.example.demo1.data;

public class DiningTable {
    private final int number;
    private final int seats;
    private final Visit visit;
    private final java.util.List<String> readyFood;

    public DiningTable(int number, int seats, Visit visit, java.util.List<String> readyFood) {
        this.number = number;
        this.seats = seats;
        this.visit = visit;
        this.readyFood = readyFood;
    }

    /** Rätter som köket har tryckt klar men som inte har hämtats, t.ex. "2 × Toast Skogen". */
    public java.util.List<String> getReadyFood() { return readyFood; }

    public int getNumber() { return number; }
    public int getSeats() { return seats; }
    public Visit getVisit() { return visit; }
}
