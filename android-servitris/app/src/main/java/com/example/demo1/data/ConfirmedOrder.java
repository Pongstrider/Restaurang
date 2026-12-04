package com.example.demo1.data;

import java.util.List;

public class ConfirmedOrder {
    private final int id;
    private final int visitId;
    private final List<ConfirmedLine> lines;

    public ConfirmedOrder(int id, int visitId, List<ConfirmedLine> lines) {
        this.id = id;
        this.visitId = visitId;
        this.lines = lines;
    }

    public int getId() { return id; }
    public int getVisitId() { return visitId; }
    public List<ConfirmedLine> getLines() { return lines; }
}
