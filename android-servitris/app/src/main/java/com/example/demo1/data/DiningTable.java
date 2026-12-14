package com.example.demo1.data;

public class DiningTable {
    private final int number;
    private final int seats;
    private final Visit visit;

    public DiningTable(int number, int seats, Visit visit) {
        this.number = number;
        this.seats = seats;
        this.visit = visit;
    }

    public int getNumber() { return number; }
    public int getSeats() { return seats; }
    public Visit getVisit() { return visit; }
}
