package com.example.demo1.data;

public class OrderLine {
    private final int menuItemId;
    private final int quantity;

    public OrderLine(int menuItemId, int quantity) {
        this.menuItemId = menuItemId;
        this.quantity = quantity;
    }

    public int getMenuItemId() { return menuItemId; }
    public int getQuantity() { return quantity; }
}
