package com.example.demo1.data;

import java.util.List;

public class MenuDish {
    private final int id;
    private final String name;
    private final String description;
    private final int price;
    private final String category;
    private final List<String> temperatures;
    private final List<String> sides;

    public MenuDish(int id, String name, String description, int price, String category, List<String> temperatures, List<String> sides) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.price = price;
        this.category = category;
        this.temperatures = temperatures;
        this.sides = sides;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getPrice() { return price; }
    public String getCategory() { return category; }
    public List<String> getTemperatures() { return temperatures; }
    public List<String> getSides() { return sides; }
}
