package com.example.demo1.data;

import java.util.List;

public class VisitBill {
    private final Visit visit;
    private final List<ConfirmedOrder> orders;
    private final long total;
    private final int openTickets;

    public VisitBill(Visit visit, List<ConfirmedOrder> orders, long total, int openTickets) {
        this.visit = visit;
        this.orders = orders;
        this.total = total;
        this.openTickets = openTickets;
    }

    public Visit getVisit() { return visit; }
    public List<ConfirmedOrder> getOrders() { return orders; }
    public long getTotal() { return total; }
    public int getOpenTickets() { return openTickets; }
}
