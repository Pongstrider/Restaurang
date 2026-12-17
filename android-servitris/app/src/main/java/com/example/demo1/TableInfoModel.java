package com.example.demo1;

import java.util.ArrayList;
import java.util.List;

public class TableInfoModel {
    private final int id;
    private final String name;
    private String seats;
    private String statusText;
    private TableStatus status;
    private int guestCount;
    private String bookingName;
    private List<CartItem> cartItems;
    private List<CartItem> sentOrders;
    private boolean drinksSent;
    private boolean foodSent;
    private String attentionMessage;
    private String currentCategory;
    /** Bordsbesökets id på servern, 0 om bordet är ledigt. */
    private int visitId;

    public TableInfoModel(int id, String name, String seats, String statusText, TableStatus status, int guestCount, String bookingName, List<CartItem> cartItems, List<CartItem> sentOrders, boolean drinksSent, boolean foodSent, String attentionMessage, String currentCategory) {
        this.id = id;
        this.name = name;
        this.seats = seats;
        this.statusText = statusText;
        this.status = status;
        this.guestCount = guestCount;
        this.bookingName = bookingName;
        this.cartItems = cartItems != null ? cartItems : new ArrayList<>();
        this.sentOrders = sentOrders != null ? sentOrders : new ArrayList<>();
        this.drinksSent = drinksSent;
        this.foodSent = foodSent;
        this.attentionMessage = attentionMessage;
        this.currentCategory = currentCategory != null ? currentCategory : "Dryck";
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getSeats() { return seats; }
    public void setSeats(String seats) { this.seats = seats; }
    public String getStatusText() { return statusText; }
    public void setStatusText(String statusText) { this.statusText = statusText; }
    public TableStatus getStatus() { return status; }
    public void setStatus(TableStatus status) { this.status = status; }
    public int getGuestCount() { return guestCount; }
    public void setGuestCount(int guestCount) { this.guestCount = guestCount; }
    public String getBookingName() { return bookingName; }
    public void setBookingName(String bookingName) { this.bookingName = bookingName; }
    public List<CartItem> getCartItems() { return cartItems; }
    public void setCartItems(List<CartItem> cartItems) { this.cartItems = cartItems; }
    public List<CartItem> getSentOrders() { return sentOrders; }
    public void setSentOrders(List<CartItem> sentOrders) { this.sentOrders = sentOrders; }
    public boolean isDrinksSent() { return drinksSent; }
    public void setDrinksSent(boolean drinksSent) { this.drinksSent = drinksSent; }
    public boolean isFoodSent() { return foodSent; }
    public void setFoodSent(boolean foodSent) { this.foodSent = foodSent; }
    public String getAttentionMessage() { return attentionMessage; }
    public void setAttentionMessage(String attentionMessage) { this.attentionMessage = attentionMessage; }
    public int getVisitId() { return visitId; }
    public void setVisitId(int visitId) { this.visitId = visitId; }
    public String getCurrentCategory() { return currentCategory; }
    public void setCurrentCategory(String currentCategory) { this.currentCategory = currentCategory; }
}
