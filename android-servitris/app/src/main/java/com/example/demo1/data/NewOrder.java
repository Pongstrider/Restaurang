package com.example.demo1.data;

import java.util.List;

public class NewOrder {
    private final int tableId;
    private final List<OrderLine> lines;

    public NewOrder(int tableId, List<OrderLine> lines) {
        this.tableId = tableId;
        this.lines = lines;
    }

    public int getTableId() { return tableId; }
    public List<OrderLine> getLines() { return lines; }
}
