package com.example.demo1.data;

public class MenuItem {
    private final int id;
    private final String name;
    private final String description;
    private final MenuCategory category;
    private final int priceOre;

    public MenuItem(int id, String name, String description, MenuCategory category, int priceOre) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.priceOre = priceOre;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public MenuCategory getCategory() { return category; }
    public int getPriceOre() { return priceOre; }
}
