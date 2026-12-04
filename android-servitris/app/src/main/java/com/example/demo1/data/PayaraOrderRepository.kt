package com.example.demo1.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

data class Visit(
    val id: Int,
    val table: Int,
    val guests: Int,
    val guestName: String?,
    val closed: Boolean
)

data class DiningTable(val number: Int, val seats: Int, val visit: Visit?)

data class DraftItem(
    val localId: String,
    val dishId: Int,
    val name: String,
    val description: String,
    val category: String,
    val price: Int,
    val quantity: Int,
    val temperature: String?,
    val side: String?,
    val comment: String
) {
    fun orderLine(): JSONObject = JSONObject()
        .put("rattId", dishId).put("antal", quantity)
        .put("stekgrad", temperature ?: JSONObject.NULL)
        .put("tillbehor", side ?: JSONObject.NULL).put("kommentar", comment)

    fun localJson(): JSONObject = orderLine().put("localId", localId).put("namn", name)
        .put("beskrivning", description).put("kategori", category).put("enhetspris", price)
}

data class ConfirmedLine(
    val id: Int,
    val dishId: Int,
    val name: String,
    val category: String,
    val price: Int,
    val quantity: Int,
    val temperature: String?,
    val side: String?,
    val comment: String
)

data class ConfirmedOrder(val id: Int, val visitId: Int, val lines: List<ConfirmedLine>)

data class VisitBill(val visit: Visit, val orders: List<ConfirmedOrder>, val total: Long, val openTickets: Int)

data class PendingOrder(val visitId: Int, val payload: String)

data class LocalOrderState(
    val visitId: Int,
    val cart: List<DraftItem> = emptyList(),
    val pending: PendingOrder? = null,
    val rejectedBecauseVisitClosed: Boolean = false
) {
    fun prepareOrder(): LocalOrderState {
        if (pending != null) return this
        val lines = JSONArray()
        cart.forEach { lines.put(it.orderLine()) }
        val payload = JSONObject().put("requestId", UUID.randomUUID().toString()).put("rader", lines)
        return copy(pending = PendingOrder(visitId, payload.toString()))
    }
}

/** Holds the frozen cart and exact POST together so a process restart can replay it. */
class LocalOrderStore(context: Context, server: String) {
    private val preferences = context.getSharedPreferences("dining_orders", Context.MODE_PRIVATE)
    private val prefix = server.trimEnd('/') + ":"

    fun load(table: Int): LocalOrderState? {
        val json = preferences.getString(prefix + table, null)?.let(::JSONObject) ?: return null
        val visitId = json.getInt("visitId")
        return LocalOrderState(visitId, json.getJSONArray("cart").readObjects { item ->
            DraftItem(
                item.getString("localId"), item.getInt("rattId"), item.getString("namn"),
                item.getString("beskrivning"), item.getString("kategori"), item.getInt("enhetspris"),
                item.getInt("antal"), item.stringOrNull("stekgrad"), item.stringOrNull("tillbehor"),
                item.getString("kommentar")
            )
        }, json.stringOrNull("pending")?.let { PendingOrder(visitId, it) },
            json.optBoolean("rejectedBecauseVisitClosed"))
    }

    fun save(table: Int, state: LocalOrderState) {
        val items = JSONArray()
        state.cart.forEach { items.put(it.localJson()) }
        val json = JSONObject().put("visitId", state.visitId).put("cart", items)
            .put("pending", state.pending?.payload ?: JSONObject.NULL)
            .put("rejectedBecauseVisitClosed", state.rejectedBecauseVisitClosed)
        if (!preferences.edit().putString(prefix + table, json.toString()).commit()) {
            throw IOException("Kunde inte spara varukorgen på enheten.")
        }
    }

    fun clear(table: Int) {
        if (!preferences.edit().remove(prefix + table).commit()) {
            throw IOException("Kunde inte rensa det avslutade besöket på enheten.")
        }
    }
}

class PayaraOrderRepository(private val http: PayaraHttpClient) {
    suspend fun tables(): List<DiningTable> = JSONArray(http.get("bord")).readObjects { row ->
        DiningTable(row.getInt("bordNr"), row.getInt("platser"), row.optJSONObject("besok")?.toVisit())
    }

    suspend fun activeVisit(table: Int): Visit? =
        http.get("bord/$table/aktivt-besok").takeIf { it.isNotBlank() }?.let { JSONObject(it).toVisit() }

    suspend fun openVisit(table: Int, name: String?, guests: Int): Visit {
        val payload = JSONObject().put("gastnamn", name ?: JSONObject.NULL)
            .put("gastantal", guests.coerceAtLeast(1))
        return JSONObject(http.post("bord/$table/besok", payload.toString())).toVisit()
    }

    suspend fun send(pending: PendingOrder): ConfirmedOrder =
        JSONObject(http.post("besok/${pending.visitId}/bestallningar", pending.payload)).toOrder()

    suspend fun bill(visit: Int): VisitBill {
        val response = JSONObject(http.get("besok/$visit/bestallningar"))
        return VisitBill(
            response.getJSONObject("besok").toVisit(),
            response.getJSONArray("bestallningar").readObjects { it.toOrder() },
            response.getLong("total"), response.getInt("oppnaKokslappar")
        )
    }

    suspend fun close(visit: Int) {
        http.post("besok/$visit/avsluta", "{}")
    }

    private fun JSONObject.toVisit() = Visit(
        getInt("id"), getInt("bordNr"), getInt("gastantal"), stringOrNull("gastnamn"), !isNull("avslutadTid")
    )

    private fun JSONObject.toOrder() = ConfirmedOrder(
        getInt("id"), getInt("besokId"), getJSONArray("rader").readObjects { row ->
            ConfirmedLine(
                row.getInt("id"), row.getInt("rattId"), row.getString("namn"), row.getString("kategori"),
                row.getInt("enhetspris"), row.getInt("antal"), row.stringOrNull("stekgrad"),
                row.stringOrNull("tillbehor"), row.stringOrNull("kommentar").orEmpty()
            )
        }
    )
}

private fun JSONObject.stringOrNull(key: String): String? =
    if (isNull(key)) null else getString(key)

private fun <T> JSONArray.readObjects(read: (JSONObject) -> T): List<T> =
    List(length()) { read(getJSONObject(it)) }
