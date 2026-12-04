package com.example.demo1

import android.os.Bundle
import com.example.demo1.data.DataState
import com.example.demo1.data.MenuDish
import com.example.demo1.data.PayaraHttpClient
import com.example.demo1.data.PayaraMenuRepository
import com.example.demo1.data.dataRequest
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                RestaurantApp()
            }
        }
    }
}

enum class Screen {
    BordsOversikt,
    Bestallning
}

enum class TableStatus { Ledig, Upptagen, Attention }

data class CartItem(
    val id: String,
    val title: String,
    val description: String,
    val price: Int,
    var quantity: Int,
    val category: String,
    val options: Map<String, String> = emptyMap(),
    val comment: String = ""
)

data class MenuItemModel(
    val id: String,
    val title: String,
    val description: String,
    val price: Int,
    val category: String,
    val hasOptions: Boolean = false,
    val availableStekgrader: List<String> = emptyList(),
    val availableTillbehor: List<String> = emptyList()
)

data class TableInfoModel(
    val id: Int,
    val name: String,
    val seats: String,
    var statusText: String,
    var status: TableStatus,
    var guestCount: Int,
    var bookingName: String?,
    var cartItems: List<CartItem>,
    var sentOrders: List<CartItem>,
    var drinksSent: Boolean,
    var foodSent: Boolean,
    var attentionMessage: String?,
    var currentCategory: String = "Dryck"
)

@Composable
fun RestaurantApp() {
    var currentScreen by remember { mutableStateOf(Screen.BordsOversikt) }
    var bookingFilter by remember { mutableStateOf("Alla") }

    // State for all 12 tables
    val tables = remember {
        mutableStateOf(
            listOf(
                TableInfoModel(1, "Bord 01", "2 platser", "LEDIGT", TableStatus.Ledig, 2, null, emptyList(), emptyList(), false, false, null, "Dryck"),
                TableInfoModel(2, "Bord 02", "4 platser", "UPPTAGET", TableStatus.Upptagen, 4, "Erik Johansson", emptyList(), emptyList(), true, true, null, "Dryck"),
                TableInfoModel(3, "Bord 03", "2 platser", "LEDIGT", TableStatus.Ledig, 2, null, emptyList(), emptyList(), false, false, null, "Dryck"),
                TableInfoModel(4, "Bord 04", "4 platser", "NEEDS ATTENTION", TableStatus.Attention, 4, "Anna Andersson", emptyList(), emptyList(), true, true, "Förrätt och varmrätt är klara att hämtas i köket!", "Varmrätt"),
                TableInfoModel(5, "Bord 05", "4 platser", "UPPTAGET", TableStatus.Upptagen, 4, "Johan Svensson", emptyList(), emptyList(), true, false, null, "Dryck"),
                TableInfoModel(6, "Bord 06", "2 platser", "LEDIGT", TableStatus.Ledig, 2, null, emptyList(), emptyList(), false, false, null, "Dryck"),
                TableInfoModel(7, "Bord 07", "6 platser", "UPPTAGET", TableStatus.Upptagen, 6, "Sara Nilsson", emptyList(), emptyList(), true, true, null, "Dryck"),
                TableInfoModel(8, "Bord 08", "4 platser", "LEDIGT", TableStatus.Ledig, 4, null, emptyList(), emptyList(), false, false, null, "Dryck"),
                TableInfoModel(9, "Bord 09", "2 platser", "LEDIGT", TableStatus.Ledig, 2, null, emptyList(), emptyList(), false, false, null, "Dryck"),
                TableInfoModel(10, "Bord 10", "4 platser", "NEEDS ATTENTION", TableStatus.Attention, 4, "Kalle Karlsson", emptyList(), emptyList(), true, true, "Efterrätt redo att plockas upp i köket!", "Efterrätt"),
                TableInfoModel(11, "Bord 11", "4 platser", "UPPTAGET", TableStatus.Upptagen, 4, "Maria Olsson", emptyList(), emptyList(), true, false, null, "Dryck"),
                TableInfoModel(12, "Bord 12", "6 platser", "LEDIGT", TableStatus.Ledig, 6, null, emptyList(), emptyList(), false, false, null, "Dryck")
            )
        )
    }

    var activeTableId by remember { mutableStateOf<Int?>(null) }
    var actionTable by remember { mutableStateOf<TableInfoModel?>(null) }
    var attentionTable by remember { mutableStateOf<TableInfoModel?>(null) }
    var showBookingSelect by remember { mutableStateOf<TableInfoModel?>(null) }
    var showHelaNotan by remember { mutableStateOf(false) }

    val activeTable = tables.value.find { it.id == activeTableId } ?: tables.value[3]

    val bgBackgroundColor = Color(0xFFF4F3ED)

    // Dialog when clicking a Ledig table
    if (actionTable != null) {
        TableActionDialog(
            table = actionTable!!,
            onDismiss = { actionTable = null },
            onSelectBokat = {
                val tableToEdit = actionTable!!
                actionTable = null
                showBookingSelect = tableToEdit
            },
            onSelectEjBokat = {
                val tableToEdit = actionTable!!
                tables.value = tables.value.map {
                    if (it.id == tableToEdit.id) {
                        it.copy(status = TableStatus.Upptagen, statusText = "UPPTAGET", bookingName = "Walk-in")
                    } else it
                }
                actionTable = null
                activeTableId = tableToEdit.id
                currentScreen = Screen.Bestallning
            }
        )
    }

    // Dialog for selecting from booking list
    if (showBookingSelect != null) {
        BookingSelectDialog(
            table = showBookingSelect!!,
            onDismiss = { showBookingSelect = null },
            onSelectBooking = { guestName, guests ->
                val tableToEdit = showBookingSelect!!
                tables.value = tables.value.map {
                    if (it.id == tableToEdit.id) {
                        it.copy(status = TableStatus.Upptagen, statusText = "UPPTAGET", bookingName = guestName, guestCount = guests)
                    } else it
                }
                showBookingSelect = null
                activeTableId = tableToEdit.id
                currentScreen = Screen.Bestallning
            }
        )
    }

    // Dialog when clicking an Attention table
    if (attentionTable != null) {
        AttentionDialog(
            table = attentionTable!!,
            onDismiss = { attentionTable = null },
            onOpenBestallning = {
                val tableToEdit = attentionTable!!
                attentionTable = null
                activeTableId = tableToEdit.id
                currentScreen = Screen.Bestallning
            },
            onMarkAsPickedUp = {
                val tableToEdit = attentionTable!!
                tables.value = tables.value.map {
                    if (it.id == tableToEdit.id) {
                        it.copy(status = TableStatus.Upptagen, statusText = "UPPTAGET", attentionMessage = null)
                    } else it
                }
                attentionTable = null
            }
        )
    }

    if (showHelaNotan) {
        HelaNotanDialog(
            table = activeTable,
            onDismiss = { showHelaNotan = false },
            onRemoveItem = { itemId ->
                tables.value = tables.value.map { t ->
                    if (t.id == activeTable.id) {
                        t.copy(sentOrders = t.sentOrders.filter { it.id != itemId })
                    } else t
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBackgroundColor)
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Antons Skafferi",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D2421)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Middagspass",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D2421)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Content based on selected screen
            if (currentScreen == Screen.BordsOversikt) {
                BordsOversiktScreen(
                    bookingFilter = bookingFilter,
                    onFilterChange = { bookingFilter = it },
                    tables = tables.value,
                    onTableClick = { table ->
                        when (table.status) {
                            TableStatus.Ledig -> {
                                actionTable = table
                            }
                            TableStatus.Upptagen -> {
                                activeTableId = table.id
                                currentScreen = Screen.Bestallning
                            }
                            TableStatus.Attention -> {
                                attentionTable = table
                            }
                        }
                    }
                )
            } else {
                BestallningScreen(
                    table = activeTable,
                    selectedCategory = activeTable.currentCategory,
                    onCategoryChange = { newCat ->
                        tables.value = tables.value.map {
                            if (it.id == activeTable.id) it.copy(currentCategory = newCat) else it
                        }
                    },
                    onBackToTables = { currentScreen = Screen.BordsOversikt },
                    onUpdateCart = { newCart ->
                        tables.value = tables.value.map {
                            if (it.id == activeTable.id) it.copy(cartItems = newCart) else it
                        }
                    },
                    onSendOrder = {
                        val currentTable = activeTable
                        val currentSent = currentTable.sentOrders.toMutableList()
                        for (item in currentTable.cartItems) {
                            val existingIndex = currentSent.indexOfFirst { it.id == item.id && it.options == item.options && it.comment == item.comment }
                            if (existingIndex >= 0) {
                                currentSent[existingIndex] = currentSent[existingIndex].copy(quantity = currentSent[existingIndex].quantity + item.quantity)
                            } else {
                                currentSent.add(item)
                            }
                        }

                        var newDrinksSent = currentTable.drinksSent
                        var newFoodSent = currentTable.foodSent
                        var nextCategory = currentTable.currentCategory

                        when (currentTable.currentCategory) {
                            "Dryck" -> {
                                newDrinksSent = true
                                nextCategory = "Förrätt"
                            }
                            "Förrätt" -> {
                                newFoodSent = true
                                nextCategory = "Varmrätt"
                            }
                            "Varmrätt" -> {
                                newFoodSent = true
                                nextCategory = "Efterrätt"
                            }
                            "Efterrätt" -> {
                                newFoodSent = true
                            }
                        }

                        tables.value = tables.value.map {
                            if (it.id == currentTable.id) {
                                it.copy(
                                    sentOrders = currentSent,
                                    cartItems = emptyList(),
                                    drinksSent = newDrinksSent,
                                    foodSent = newFoodSent,
                                    currentCategory = nextCategory
                                )
                            } else it
                        }
                    },
                    onOpenHelaNotan = { showHelaNotan = true }
                )
            }
        }
    }
}

@Composable
fun TableActionDialog(
    table: TableInfoModel,
    onDismiss: () -> Unit,
    onSelectBokat: () -> Unit,
    onSelectEjBokat: () -> Unit
) {
    val darkGreen = Color(0xFF2F4F3E)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "${table.name} är ledigt",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D2421)
                )
                Text(
                    text = "Har gästen en befintlig bokning eller är det en drop-in (ej bokat)?",
                    fontSize = 14.sp,
                    color = Color.Gray
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onSelectBokat,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = darkGreen),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(text = "Ja, har bokat (välj från bokningslista)", color = Color.White, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onSelectEjBokat,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(text = "Nej, ej bokat (Gör bordet upptaget direkt)", color = Color(0xFF1D2421), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun BookingSelectDialog(
    table: TableInfoModel,
    onDismiss: () -> Unit,
    onSelectBooking: (String, Int) -> Unit
) {
    val darkGreen = Color(0xFF2F4F3E)
    val bookings = listOf(
        BookingItemData("Anna Andersson", "17:30 · 2 gäster", 2),
        BookingItemData("Sara Nilsson", "18:30 · 6 gäster", 6),
        BookingItemData("Johan Svensson", "19:00 · 3 gäster", 3)
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Välj bokning för ${table.name}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D2421)
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    bookings.forEach { b ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFFEFEEEA), RoundedCornerShape(12.dp))
                                .clickable { onSelectBooking(b.name, b.guests) }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = b.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF1D2421))
                                Text(text = b.timeAndGuests, fontSize = 12.sp, color = Color.Gray)
                            }
                            Text(text = "Välj", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = darkGreen)
                        }
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(text = "Avbryt", color = Color(0xFF1D2421))
                }
            }
        }
    }
}

data class BookingItemData(
    val name: String,
    val timeAndGuests: String,
    val guests: Int
)

@Composable
fun AttentionDialog(
    table: TableInfoModel,
    onDismiss: () -> Unit,
    onOpenBestallning: () -> Unit,
    onMarkAsPickedUp: () -> Unit
) {
    val darkGreen = Color(0xFF2F4F3E)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF9F3DC)
                ) {
                    Text(
                        text = "NEEDS ATTENTION",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF8C6D1F)
                    )
                }

                Text(
                    text = table.name,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D2421)
                )

                Text(
                    text = table.attentionMessage ?: "Order redo att hämtas i köket.",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF1D2421)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onMarkAsPickedUp,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = darkGreen),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(text = "Maten är hämtad (Ändra till Upptagen)", color = Color.White, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onOpenBestallning,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(text = "Öppna bordets beställning", color = Color(0xFF1D2421), fontWeight = FontWeight.Bold)
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Stäng", color = Color.Gray)
                }
            }
        }
    }
}

@Composable
fun HelaNotanDialog(
    table: TableInfoModel,
    onDismiss: () -> Unit,
    onRemoveItem: (String) -> Unit
) {
    val darkGreen = Color(0xFF2F4F3E)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hela notan (${table.name} - ${table.bookingName ?: "Gäst"})",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D2421)
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFEFEEEA),
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { onDismiss() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = "×", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFFEFEEEA), thickness = 1.dp)

                if (table.sentOrders.isEmpty()) {
                    Text(
                        text = "Inga beställda varor på notan ännu.",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        table.sentOrders.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFEFEEEA), RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.quantity} × ${item.title}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF1D2421)
                                    )
                                    if (item.options.isNotEmpty()) {
                                        Text(
                                            text = item.options.entries.joinToString(" · ") { "${it.key}: ${it.value}" },
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                    }
                                    if (item.comment.isNotBlank()) {
                                        Text(
                                            text = "Obs: ${item.comment}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFB35900)
                                        )
                                    }
                                    Text(
                                        text = "${item.price * item.quantity} kr",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1D2421)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFFEE8E8),
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clickable { onRemoveItem(item.id) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = "×", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Red)
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFFEFEEEA), thickness = 1.dp)

                val grandTotal = table.sentOrders.sumOf { it.price * it.quantity }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total summa att betala",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color(0xFF1D2421)
                    )
                    Text(
                        text = "$grandTotal kr",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color(0xFF1D2421)
                    )
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = darkGreen),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(text = "Stäng", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun BordsOversiktScreen(
    bookingFilter: String,
    onFilterChange: (String) -> Unit,
    tables: List<TableInfoModel>,
    onTableClick: (TableInfoModel) -> Unit
) {
    val darkGreen = Color(0xFF2F4F3E)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Bordsöversikt",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D2421)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PERSONALVY",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.Gray
                )
                Button(
                    onClick = { /* No-op */ },
                    colors = ButtonDefaults.buttonColors(containerColor = darkGreen),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(text = "Ny bokning", color = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Two-pane tablet layout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Left Pane: Huvudsalen Table Grid
            Card(
                modifier = Modifier
                    .weight(1.4f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Huvudsalen",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1D2421)
                            )
                            Text(
                                text = "Välj ett bord för att hantera beställning eller bokning",
                                fontSize = 13.sp,
                                color = Color.Gray
                            )
                        }
                        Text(
                            text = "12 BORD · 42 PLATSER",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.Gray
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(tables) { table ->
                            TableCard(table = table, onClick = { onTableClick(table) })
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendItem(color = Color(0xFFCBE0D4), label = "Ledigt")
                        LegendItem(color = Color(0xFFE5E5E0), label = "Upptaget")
                        LegendItem(color = Color(0xFFF3E7C4), label = "Needs attention")
                    }
                }
            }

            // Right Pane: Bookings & Selected Booking
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.2f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Dagens bokningar",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1D2421)
                                )
                                Text(
                                    text = "Sorterade efter ankomsttid",
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }
                            Text(
                                text = "4 ST",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterPill(
                                text = "Alla",
                                selected = bookingFilter == "Alla",
                                onClick = { onFilterChange("Alla") }
                            )
                            FilterPill(
                                text = "Ej placerad",
                                selected = bookingFilter == "Ej placerad",
                                onClick = { onFilterChange("Ej placerad") }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val bookings = listOf(
                            BookingItem("Anna Andersson", "17:30 · 2 gäster", "Ej placerad"),
                            BookingItem("Erik Johansson", "18:00 · 4 gäster", "Bord 05"),
                            BookingItem("Sara Nilsson", "18:30 · 6 gäster", "Ej placerad"),
                            BookingItem("Johan Svensson", "19:00 · 3 gäster", "Bord 08")
                        )

                        val filteredBookings = if (bookingFilter == "Ej placerad") {
                            bookings.filter { it.status == "Ej placerad" }
                        } else {
                            bookings
                        }

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredBookings) { booking ->
                                BookingRow(booking = booking)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TableCard(table: TableInfoModel, onClick: () -> Unit) {
    val bgColor = when (table.status) {
        TableStatus.Ledig -> Color(0xFFE8F2EC)
        TableStatus.Upptagen -> Color(0xFFEFEEEA)
        TableStatus.Attention -> Color(0xFFF9F3DC)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = table.name,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color(0xFF1D2421)
            )
            Column {
                Text(
                    text = table.seats,
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Text(
                    text = table.statusText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D2421)
                )
            }
        }
    }
}

@Composable
fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = Color.Gray
        )
    }
}

data class BookingItem(
    val name: String,
    val timeAndGuests: String,
    val status: String
)

@Composable
fun BookingRow(booking: BookingItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFEFEEEA), RoundedCornerShape(12.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = booking.name,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color(0xFF1D2421)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = booking.timeAndGuests,
                fontSize = 12.sp,
                color = Color.Gray
            )
        }
        Text(
            text = booking.status,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF1D2421)
        )
    }
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Color(0xFF384E42) else Color(0xFFEFEEEA),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else Color(0xFF1D2421)
        )
    }
}

@Composable
fun BestallningScreen(
    table: TableInfoModel,
    selectedCategory: String,
    onCategoryChange: (String) -> Unit,
    onBackToTables: () -> Unit,
    onUpdateCart: (List<CartItem>) -> Unit,
    onSendOrder: () -> Unit,
    onOpenHelaNotan: () -> Unit
) {
    val darkGreen = Color(0xFF2F4F3E)
    var itemToCustomize by remember { mutableStateOf<MenuItemModel?>(null) }
    val menuRepository = remember { PayaraMenuRepository(PayaraHttpClient(BuildConfig.RESTAURANT_API_URL)) }
    var menuRequest by remember { mutableIntStateOf(0) }
    var menuState by remember { mutableStateOf<DataState<List<MenuDish>>>(DataState.Loading) }
    LaunchedEffect(menuRequest) {
        dataRequest { menuRepository.getMenu() }.collect { menuState = it }
    }

    // Dialog for options (stekgrad, tillbehör, kommentar/allergier)
    if (itemToCustomize != null) {
        CustomizeItemDialog(
            item = itemToCustomize!!,
            onDismiss = { itemToCustomize = null },
            onConfirm = { options, comment ->
                val newItem = CartItem(
                    id = itemToCustomize!!.id + options.values.joinToString("_") + "_" + comment.hashCode(),
                    title = itemToCustomize!!.title,
                    description = itemToCustomize!!.description,
                    price = itemToCustomize!!.price,
                    quantity = 1,
                    category = itemToCustomize!!.category,
                    options = options,
                    comment = comment
                )
                val existingIndex = table.cartItems.indexOfFirst { it.id == newItem.id }
                if (existingIndex >= 0) {
                    val updated = table.cartItems.toMutableList()
                    updated[existingIndex] = updated[existingIndex].copy(quantity = updated[existingIndex].quantity + 1)
                    onUpdateCart(updated)
                } else {
                    onUpdateCart(table.cartItems + newItem)
                }
                itemToCustomize = null
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Table Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = table.name,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D2421)
                    )
                    Text(
                        text = "${table.guestCount} gäster${if (table.bookingName != null) " · ${table.bookingName}" else ""}",
                        fontSize = 15.sp,
                        color = Color.Gray
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFE8F2EC)
                    ) {
                        Text(
                            text = if (table.bookingName != null) "Bokat" else "Aktivt",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2F4F3E)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFDCDAD5)),
                    modifier = Modifier.clickable { onBackToTables() }
                ) {
                    Text(
                        text = "Till borden",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1D2421)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Step Cards Row: Dryck, Förrätt, Varmrätt, Efterrätt
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StepCard(
                    number = "01",
                    title = "Dryck",
                    status = if (table.drinksSent) "Tillagd ✓" else "Pågår",
                    isSelected = selectedCategory == "Dryck",
                    modifier = Modifier.weight(1f),
                    onClick = { onCategoryChange("Dryck") }
                )
                StepCard(
                    number = "02",
                    title = "Förrätt",
                    status = if (selectedCategory == "Förrätt") "Pågår" else "Nästa steg",
                    isSelected = selectedCategory == "Förrätt",
                    modifier = Modifier.weight(1f),
                    onClick = { onCategoryChange("Förrätt") }
                )
                StepCard(
                    number = "03",
                    title = "Varmrätt",
                    status = if (selectedCategory == "Varmrätt") "Pågår" else "Nästa steg",
                    isSelected = selectedCategory == "Varmrätt",
                    modifier = Modifier.weight(1f),
                    onClick = { onCategoryChange("Varmrätt") }
                )
                StepCard(
                    number = "04",
                    title = "Efterrätt",
                    status = if (selectedCategory == "Efterrätt") "Pågår" else "Nästa steg",
                    isSelected = selectedCategory == "Efterrätt",
                    modifier = Modifier.weight(1f),
                    onClick = { onCategoryChange("Efterrätt") }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Two-pane main content area
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Left pane: Menu items list
                Column(
                    modifier = Modifier
                        .weight(1.5f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedCategory,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1D2421)
                            )
                            TextButton(
                                enabled = menuState !is DataState.Loading,
                                onClick = {
                                    itemToCustomize = null
                                    menuState = DataState.Loading
                                    menuRequest++
                                }
                            ) {
                                Text(if (menuState is DataState.Error) "Försök igen" else "Hämta om")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        when (val state = menuState) {
                            DataState.Loading -> {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text("Hämtar menyn …")
                            }
                            is DataState.Error -> Text(
                                state.message,
                                color = MaterialTheme.colorScheme.error
                            )
                            is DataState.Success -> {
                                val dishes = state.value.filter { it.category == selectedCategory }
                                if (dishes.isEmpty()) {
                                    Text(if (state.value.isEmpty()) "Menyn är tom." else "Inga rätter i kategorin.")
                                }
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(dishes, key = { it.id }) { dish ->
                                        val item = MenuItemModel(
                                            id = dish.id.toString(),
                                            title = dish.name,
                                            description = dish.description,
                                            price = dish.price,
                                            category = dish.category,
                                            hasOptions = true,
                                            availableStekgrader = dish.temperatures,
                                            availableTillbehor = dish.sides
                                        )
                                        DetailedMenuItemRow(item = item, onAdd = { itemToCustomize = item })
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (selectedCategory == "Dryck") "Lägg till dryck och skicka direkt från denna vy." else "Välj produkter och anpassa tillbehör. Klicka på 'Skicka till köket' när du är klar.",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                }

                // Right pane: Order Summary / Receipt (scrollable)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Kvitto / Beställning",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1D2421)
                                )
                                OutlinedButton(
                                    onClick = onOpenHelaNotan,
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(text = "Visa hela notan", fontSize = 12.sp, color = darkGreen)
                                }
                            }

                            Text(
                                text = "${table.name} · ${table.guestCount} gäster",
                                fontSize = 13.sp,
                                color = Color.Gray
                            )

                            // Feedback banner if drinks sent
                            if (table.drinksSent && selectedCategory == "Förrätt") {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFE8F2EC)
                                ) {
                                    Text(
                                        text = "✓ Dryck har lagts till i beställningen.",
                                        modifier = Modifier.padding(12.dp),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF2F4F3E)
                                    )
                                }
                            }

                            // Feedback banner if food sent
                            if (table.foodSent && selectedCategory != "Förrätt" && selectedCategory != "Dryck") {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFE8F2EC)
                                ) {
                                    Text(
                                        text = "✓ Matbeställning har lagts till i beställningen.",
                                        modifier = Modifier.padding(12.dp),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF2F4F3E)
                                    )
                                }
                            }

                            HorizontalDivider(color = Color(0xFFEFEEEA), thickness = 1.dp)

                            if (table.cartItems.isEmpty()) {
                                Text(
                                    text = "Inga nya varor i kundvagnen.",
                                    fontSize = 13.sp,
                                    color = Color.Gray
                                )
                            } else {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    table.cartItems.forEach { cartItem ->
                                        CartItemRow(
                                            item = cartItem,
                                            onIncrement = {
                                                val updated = table.cartItems.map {
                                                    if (it.id == cartItem.id) it.copy(quantity = it.quantity + 1) else it
                                                }
                                                onUpdateCart(updated)
                                            },
                                            onDecrement = {
                                                val updated = table.cartItems.mapNotNull {
                                                    if (it.id == cartItem.id) {
                                                        if (it.quantity > 1) it.copy(quantity = it.quantity - 1) else null
                                                    } else {
                                                        it
                                                    }
                                                }
                                                onUpdateCart(updated)
                                            },
                                            onRemove = {
                                                val updated = table.cartItems.filter { it.id != cartItem.id }
                                                onUpdateCart(updated)
                                            }
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = Color(0xFFEFEEEA), thickness = 1.dp)

                            val totalSum = table.cartItems.sumOf { it.price * it.quantity }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Summa (aktuell)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color(0xFF1D2421)
                                )
                                Text(
                                    text = "$totalSum kr",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = Color(0xFF1D2421)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Action button based on tab
                            if (selectedCategory == "Dryck") {
                                Button(
                                    onClick = onSendOrder,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = darkGreen),
                                    shape = RoundedCornerShape(24.dp)
                                ) {
                                    Text(text = "Lägg till i beställning", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = onSendOrder,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = darkGreen),
                                    shape = RoundedCornerShape(24.dp)
                                ) {
                                    Text(text = "Skicka till köket", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Page Indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Bord & beställning",
                fontSize = 12.sp,
                color = Color.Gray
            )
            Text(
                text = when (selectedCategory) {
                    "Dryck" -> "02 / 06"
                    "Förrätt" -> "03 / 06"
                    "Varmrätt" -> "04 / 06"
                    else -> "05 / 06"
                },
                fontSize = 12.sp,
                color = Color.Gray
            )
        }
    }
}

@Composable
fun CustomizeItemDialog(
    item: MenuItemModel,
    onDismiss: () -> Unit,
    onConfirm: (Map<String, String>, String) -> Unit
) {
    val darkGreen = Color(0xFF2F4F3E)
    var selectedStekgrad by remember { mutableStateOf(item.availableStekgrader.firstOrNull() ?: "") }
    var selectedTillbehor by remember { mutableStateOf(item.availableTillbehor.firstOrNull() ?: "") }
    var commentText by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Lägg till / Anpassa: ${item.title}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D2421)
                )
                Text(
                    text = item.description,
                    fontSize = 13.sp,
                    color = Color.Gray
                )

                if (item.availableStekgrader.isNotEmpty()) {
                    Text(
                        text = "Välj stekgrad",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D2421)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item.availableStekgrader.forEach { stekgrad ->
                            FilterPill(
                                text = stekgrad,
                                selected = selectedStekgrad == stekgrad,
                                onClick = { selectedStekgrad = stekgrad }
                            )
                        }
                    }
                }

                if (item.availableTillbehor.isNotEmpty()) {
                    Text(
                        text = "Välj tillbehör",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D2421)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.availableTillbehor.forEach { tillbehor ->
                            FilterPill(
                                text = tillbehor,
                                selected = selectedTillbehor == tillbehor,
                                onClick = { selectedTillbehor = tillbehor }
                            )
                        }
                    }
                }

                Text(
                    text = "Kommentar / Allergier",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D2421)
                )
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    placeholder = { Text("t.ex. Glutenfri, laktosintolerans...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = darkGreen,
                        unfocusedBorderColor = Color(0xFFDCDAD5)
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text(text = "Avbryt", color = Color(0xFF1D2421))
                    }
                    Button(
                        onClick = {
                            val options = mutableMapOf<String, String>()
                            if (selectedStekgrad.isNotEmpty()) options["Stekgrad"] = selectedStekgrad
                            if (selectedTillbehor.isNotEmpty()) options["Tillbehör"] = selectedTillbehor
                            onConfirm(options, commentText)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = darkGreen),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text(text = "Lägg till i kvitto", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun CartItemRow(
    item: CartItem,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFEFEEEA), RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color(0xFF1D2421)
            )
            if (item.options.isNotEmpty()) {
                val optText = item.options.entries.joinToString(" · ") { "${it.key}: ${it.value}" }
                Text(
                    text = optText,
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
            if (item.comment.isNotBlank()) {
                Text(
                    text = "Obs: ${item.comment}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFB35900)
                )
            }
            Text(
                text = "${item.price * item.quantity} kr",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1D2421)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFEFEEEA),
                modifier = Modifier
                    .size(28.dp)
                    .clickable { onDecrement() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = "-", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            Text(
                text = "${item.quantity}",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFEFEEEA),
                modifier = Modifier
                    .size(28.dp)
                    .clickable { onIncrement() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = "+", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFFEE8E8),
                modifier = Modifier
                    .size(28.dp)
                    .clickable { onRemove() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = "×", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Red)
                }
            }
        }
    }
}

@Composable
fun StepCard(
    number: String,
    title: String,
    status: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val darkGreen = Color(0xFF2F4F3E)
    val bgColor = if (isSelected) darkGreen else Color.White
    val textColor = if (isSelected) Color.White else Color(0xFF1D2421)
    val subTextColor = if (isSelected) Color.White.copy(alpha = 0.8f) else Color.Gray

    Card(
        modifier = modifier
            .height(80.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = number,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = subTextColor
                )
                Text(
                    text = status,
                    fontSize = 11.sp,
                    color = subTextColor
                )
            }
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        }
    }
}

@Composable
fun DetailedMenuItemRow(item: MenuItemModel, onAdd: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = item.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFF1D2421)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.description,
                    fontSize = 13.sp,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${item.price} kr",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFF1D2421)
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFEFEFEA),
                modifier = Modifier
                    .size(40.dp)
                    .clickable { onAdd() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "+",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D2421)
                    )
                }
            }
        }
    }
}
