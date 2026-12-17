package com.example.demo1.data;

public class ConfirmedLine {
    private final int id;
    private final int dishId;
    private final String name;
    private final String category;
    private final int price;
    private final int quantity;
    private final String temperature;
    private final String side;
    private final String comment;

    public ConfirmedLine(int id, int dishId, String name, String category, int price, int quantity, String temperature, String side, String comment) {
        this.id = id;
        this.dishId = dishId;
        this.name = name;
        this.category = category;
        this.price = price;
        this.quantity = quantity;
        this.temperature = temperature;
        this.side = side;
        this.comment = comment;
    }

    public int getId() { return id; }
    public int getDishId() { return dishId; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public int getPrice() { return price; }
    public int getQuantity() { return quantity; }
    public String getTemperature() { return temperature; }
    public String getSide() { return side; }
    public String getComment() { return comment; }
}
