package com.example.demo1.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Testdata för vyutveckling. Beställningar sparas i minnet per instans. */
public class FakeRestaurantRepository implements RestaurantRepository {
    private final List<RestaurantTable> tables = Arrays.asList(
            new RestaurantTable(1, "Bord 01", 2, TableAvailability.AVAILABLE),
            new RestaurantTable(2, "Bord 02", 4, TableAvailability.OCCUPIED),
            new RestaurantTable(4, "Bord 04", 4, TableAvailability.ATTENTION)
    );
    private final List<MenuItem> menu = Arrays.asList(
            new MenuItem(1, "Husets lemonad", "Citron · mynta · sodavatten", MenuCategory.DRINK, 4_500),
            new MenuItem(2, "Svamprisotto", "Kantareller · parmesan · örter", MenuCategory.MAIN, 19_500),
            new MenuItem(3, "Toast med svamp", "Surdegsbröd · persilja", MenuCategory.STARTER, 8_900),
            new MenuItem(4, "Vaniljglass", "Bär · rostad mandel", MenuCategory.DESSERT, 7_900)
    );
    private final List<RestaurantOrder> orders = new ArrayList<>(Collections.singletonList(
            new RestaurantOrder(1, 2, Collections.singletonList(new OrderLine(1, 2)))
    ));
    private int nextOrderId = 2;

    @Override
    public List<RestaurantTable> getTables() {
        return new ArrayList<>(tables);
    }

    @Override
    public List<MenuItem> getMenu() {
        return new ArrayList<>(menu);
    }

    @Override
    public synchronized List<RestaurantOrder> getOrders(int tableId) {
        validateTable(tableId);
        List<RestaurantOrder> result = new ArrayList<>();
        for (RestaurantOrder order : orders) {
            if (order.getTableId() == tableId) {
                result.add(copyOrder(order));
            }
        }
        return result;
    }

    @Override
    public synchronized RestaurantOrder createOrder(NewOrder order) {
        validateTable(order.getTableId());
        List<OrderLine> lines = new ArrayList<>(order.getLines());
        if (lines.isEmpty() || lines.stream().anyMatch(line -> line.getQuantity() <= 0
                || menu.stream().noneMatch(item -> item.getId() == line.getMenuItemId()))) {
            throw new InvalidOrderException("Beställningen behöver minst en giltig menyrad med positivt antal.");
        }

        RestaurantOrder saved = new RestaurantOrder(nextOrderId++, order.getTableId(), lines);
        orders.add(saved);
        return copyOrder(saved);
    }

    private void validateTable(int tableId) {
        if (tables.stream().noneMatch(table -> table.getId() == tableId)) {
            throw new InvalidOrderException("Bordet finns inte.");
        }
    }

    private RestaurantOrder copyOrder(RestaurantOrder order) {
        return new RestaurantOrder(order.getId(), order.getTableId(), new ArrayList<>(order.getLines()));
    }
}
