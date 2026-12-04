package com.example.demo1.data;

import org.json.JSONObject;

public class DraftItem {
    private final String localId;
    private final int dishId;
    private final String name;
    private final String description;
    private final String category;
    private final int price;
    private final int quantity;
    private final String temperature;
    private final String side;
    private final String comment;

    public DraftItem(String localId, int dishId, String name, String description, String category, int price, int quantity, String temperature, String side, String comment) {
        this.localId = localId;
        this.dishId = dishId;
        this.name = name;
        this.description = description;
        this.category = category;
        this.price = price;
        this.quantity = quantity;
        this.temperature = temperature;
        this.side = side;
        this.comment = comment;
    }

    public String getLocalId() { return localId; }
    public int getDishId() { return dishId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public int getPrice() { return price; }
    public int getQuantity() { return quantity; }
    public String getTemperature() { return temperature; }
    public String getSide() { return side; }
    public String getComment() { return comment; }

    public JSONObject orderLine() throws Exception {
        return new JSONObject()
                .put("rattId", dishId)
                .put("antal", quantity)
                .put("stekgrad", temperature != null ? temperature : JSONObject.NULL)
                .put("tillbehor", side != null ? side : JSONObject.NULL)
                .put("kommentar", comment != null ? comment : "");
    }

    public JSONObject localJson() throws Exception {
        return orderLine()
                .put("localId", localId)
                .put("namn", name)
                .put("beskrivning", description)
                .put("kategori", category)
                .put("enhetspris", price);
    }
}
