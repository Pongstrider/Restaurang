package com.example.demo1.data;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class PayaraMenuRepository {
    private final PayaraHttpClient http;

    public PayaraMenuRepository(PayaraHttpClient http) {
        this.http = http;
    }

    public List<MenuDish> getMenu() throws Exception {
        String response = http.get("meny");
        JSONArray menu = new JSONArray(response);
        List<MenuDish> result = new ArrayList<>();
        for (int i = 0; i < menu.length(); i++) {
            JSONObject dish = menu.getJSONObject(i);
            int id = dish.getInt("id");
            String name = dish.getString("namn");
            String description = dish.getString("beskrivning");
            int price = dish.getInt("pris");
            String category = dish.getString("kategori");
            List<String> temperatures = jsonArrayToStringList(dish.getJSONArray("stekgrader"));
            List<String> sides = jsonArrayToStringList(dish.getJSONArray("tillbehor"));
            result.add(new MenuDish(id, name, description, price, category, temperatures, sides));
        }
        return result;
    }

    private List<String> jsonArrayToStringList(JSONArray array) throws Exception {
        List<String> list = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            list.add(array.getString(i));
        }
        return list;
    }
}
