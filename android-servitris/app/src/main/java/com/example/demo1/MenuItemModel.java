package com.example.demo1;

import java.util.Collections;
import java.util.List;

public class MenuItemModel {
    private final String id;
    private final String title;
    private final String description;
    private final int price;
    private final String category;
    private final boolean hasOptions;
    private final List<String> availableStekgrader;
    private final List<String> availableTillbehor;

    public MenuItemModel(String id, String title, String description, int price, String category, boolean hasOptions, List<String> availableStekgrader, List<String> availableTillbehor) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.price = price;
        this.category = category;
        this.hasOptions = hasOptions;
        this.availableStekgrader = availableStekgrader != null ? availableStekgrader : Collections.emptyList();
        this.availableTillbehor = availableTillbehor != null ? availableTillbehor : Collections.emptyList();
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getPrice() { return price; }
    public String getCategory() { return category; }
    public boolean isHasOptions() { return hasOptions; }
    public List<String> getAvailableStekgrader() { return availableStekgrader; }
    public List<String> getAvailableTillbehor() { return availableTillbehor; }
}
