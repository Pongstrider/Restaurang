package com.example.demo1.data;

import java.util.List;

public class RestaurantOrder {
    private final int id;
    private final int tableId;
    private final List<OrderLine> lines;

    public RestaurantOrder(int id, int tableId, List<OrderLine> lines) {
        this.id = id;
        this.tableId = tableId;
        this.lines = lines;
    }

    public int getId() { return id; }
    public int getTableId() { return tableId; }
    public List<OrderLine> getLines() { return lines; }
}
