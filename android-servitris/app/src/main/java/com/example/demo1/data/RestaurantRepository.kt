package com.example.demo1.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.IOException

data class RestaurantTable(
    val id: Int,
    val name: String,
    val seats: Int,
    val status: TableAvailability
)

enum class TableAvailability { AVAILABLE, OCCUPIED, ATTENTION }

data class MenuItem(
    val id: Int,
    val name: String,
    val description: String,
    val category: MenuCategory,
    val priceOre: Int
)

enum class MenuCategory { DRINK, STARTER, MAIN, DESSERT }

data class OrderLine(val menuItemId: Int, val quantity: Int)

data class NewOrder(val tableId: Int, val lines: List<OrderLine>)

data class RestaurantOrder(val id: Int, val tableId: Int, val lines: List<OrderLine>)

interface RestaurantRepository {
    suspend fun getTables(): List<RestaurantTable>
    suspend fun getMenu(): List<MenuItem>
    suspend fun getOrders(tableId: Int): List<RestaurantOrder>
    suspend fun createOrder(order: NewOrder): RestaurantOrder
}

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val value: T) : DataState<T>
    data class Error(val message: String, val cause: Exception) : DataState<Nothing>
}

/** Varje insamling kör operationen en gång. Starta skrivningar från en användarhändelse. */
fun <T> dataRequest(operation: suspend () -> T): Flow<DataState<T>> = flow {
    emit(DataState.Loading)
    val result = try {
        DataState.Success(operation())
    } catch (error: CancellationException) {
        throw error
    } catch (error: InvalidOrderException) {
        DataState.Error(error.message.orEmpty(), error)
    } catch (error: HttpStatusException) {
        DataState.Error("Servern svarade med HTTP ${error.statusCode}.", error)
    } catch (error: IOException) {
        DataState.Error("Kunde inte kommunicera med servern.", error)
    } catch (error: Exception) {
        DataState.Error("Kunde inte läsa eller spara uppgifterna.", error)
    }
    emit(result)
}

class InvalidOrderException(message: String) : IllegalArgumentException(message)
