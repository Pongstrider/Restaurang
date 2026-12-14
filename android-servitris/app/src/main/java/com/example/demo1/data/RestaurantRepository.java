package com.example.demo1.data;

import java.util.List;

public interface RestaurantRepository {
    List<RestaurantTable> getTables() throws Exception;
    List<MenuItem> getMenu() throws Exception;
    List<RestaurantOrder> getOrders(int tableId) throws Exception;
    RestaurantOrder createOrder(NewOrder order) throws Exception;
}
