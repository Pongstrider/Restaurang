package com.example.demo1.data

import org.json.JSONArray

data class MenuDish(
    val id: Int,
    val name: String,
    val description: String,
    val price: Int,
    val category: String,
    val temperatures: List<String>,
    val sides: List<String>
)

class PayaraMenuRepository(private val http: PayaraHttpClient) {
    suspend fun getMenu(): List<MenuDish> {
        val menu = JSONArray(http.get("meny"))
        return List(menu.length()) { index ->
            val dish = menu.getJSONObject(index)
            MenuDish(
                id = dish.getInt("id"),
                name = dish.getString("namn"),
                description = dish.getString("beskrivning"),
                price = dish.getInt("pris"),
                category = dish.getString("kategori"),
                temperatures = dish.getJSONArray("stekgrader").strings(),
                sides = dish.getJSONArray("tillbehor").strings()
            )
        }
    }

    private fun JSONArray.strings() = List(length()) { getString(it) }
}
