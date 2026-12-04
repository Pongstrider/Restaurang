package com.example.demo1;

import java.util.Collections;
import java.util.Map;

public class CartItem {
    private final String id;
    private final String title;
    private final String description;
    private final int price;
    private int quantity;
    private final String category;
    private final Map<String, String> options;
    private final String comment;
    private final int dishId;

    public CartItem(String id, String title, String description, int price, int quantity, String category, Map<String, String> options, String comment, int dishId) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.price = price;
        this.quantity = quantity;
        this.category = category;
        this.options = options != null ? options : Collections.emptyMap();
        this.comment = comment != null ? comment : "";
        this.dishId = dishId;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getPrice() { return price; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public String getCategory() { return category; }
    public Map<String, String> getOptions() { return options; }
    public String getComment() { return comment; }
    public int getDishId() { return dishId; }
}
