package com.example.demo1

import android.os.Bundle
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

data class CartItem(
    val id: String,
    val title: String,
    val description: String,
    val price: Int,
    var quantity: Int,
    val category: String,
    val options: Map<String, String> = emptyMap()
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

@Composable
fun RestaurantApp() {
    var currentScreen by remember { mutableStateOf(Screen.BordsOversikt) }
    var selectedCategory by remember { mutableStateOf("Dryck") }
    var bookingFilter by remember { mutableStateOf("Alla") }

    // Cart state shared across categories (active un-sent items)
    val cartItems = remember { mutableStateOf(listOf<CartItem>()) }

    // Sent orders (Hela notan)
    val sentOrders = remember { mutableStateOf(listOf<CartItem>()) }

    var drinksSent by remember { mutableStateOf(false) }
    var foodSent by remember { mutableStateOf(false) }
    var showHelaNotan by remember { mutableStateOf(false) }

    val bgBackgroundColor = Color(0xFFF4F3ED)

    if (showHelaNotan) {
        HelaNotanDialog(
            sentItems = sentOrders.value,
            onDismiss = { showHelaNotan = false },
            onRemoveItem = { itemId ->
                sentOrders.value = sentOrders.value.filter { it.id != itemId }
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
                    onTableClick = { currentScreen = Screen.Bestallning }
                )
            } else {
                BestallningScreen(
                    selectedCategory = selectedCategory,
                    onCategoryChange = { selectedCategory = it },
                    onBackToTables = { currentScreen = Screen.BordsOversikt },
                    cartItems = cartItems.value,
                    onUpdateCart = { cartItems.value = it },
                    drinksSent = drinksSent,
                    foodSent = foodSent,
                    onSendOrder = {
                        if (cartItems.value.isNotEmpty()) {
                            val currentSent = sentOrders.value.toMutableList()
                            for (item in cartItems.value) {
                                val existingIndex = currentSent.indexOfFirst { it.id == item.id && it.options == item.options }
                                if (existingIndex >= 0) {
                                    currentSent[existingIndex] = currentSent[existingIndex].copy(quantity = currentSent[existingIndex].quantity + item.quantity)
                                } else {
                                    currentSent.add(item)
                                }
                            }
                            sentOrders.value = currentSent
                            cartItems.value = emptyList()
                        }
                        // Advance tab automatically
                        when (selectedCategory) {
                            "Dryck" -> {
                                drinksSent = true
                                selectedCategory = "Förrätt"
                            }
                            "Förrätt" -> {
                                foodSent = true
                                selectedCategory = "Varmrätt"
                            }
                            "Varmrätt" -> {
                                foodSent = true
                                selectedCategory = "Efterrätt"
                            }
                            "Efterrätt" -> {
                                foodSent = true
                            }
                        }
                    },
                    onOpenHelaNotan = { showHelaNotan = true }
                )
            }
        }
    }
}

@Composable
fun HelaNotanDialog(
    sentItems: List<CartItem>,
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
                        text = "Hela notan (Bord 04)",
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

                if (sentItems.isEmpty()) {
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
                        sentItems.forEach { item ->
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

                val grandTotal = sentItems.sumOf { it.price * it.quantity }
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
    onTableClick: () -> Unit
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SummaryCard(number = "12", label = "Totalt antal bord", modifier = Modifier.weight(1f))
            SummaryCard(number = "6", label = "Lediga bord", modifier = Modifier.weight(1f))
            SummaryCard(number = "4", label = "Upptagna bord", modifier = Modifier.weight(1f))
            SummaryCard(number = "2", label = "Needs attention", modifier = Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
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
                                text = "Välj ett ledigt bord för att placera en bokning",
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

                    val tables = listOf(
                        TableInfo("Bord 01", "2 platser", "LEDIGT", TableStatus.Ledig),
                        TableInfo("Bord 02", "4 platser", "UPPTAGET", TableStatus.Upptagen),
                        TableInfo("Bord 03", "2 platser", "LEDIGT", TableStatus.Ledig),
                        TableInfo("Bord 04", "4 platser", "NEEDS ATTENTION", TableStatus.Attention),
                        TableInfo("Bord 05", "4 platser", "UPPTAGET", TableStatus.Upptagen),
                        TableInfo("Bord 06", "2 platser", "LEDIGT", TableStatus.Ledig),
                        TableInfo("Bord 07", "6 platser", "UPPTAGET", TableStatus.Upptagen),
                        TableInfo("Bord 08", "4 platser", "LEDIGT", TableStatus.Ledig),
                        TableInfo("Bord 09", "2 platser", "LEDIGT", TableStatus.Ledig),
                        TableInfo("Bord 10", "4 platser", "NEEDS ATTENTION", TableStatus.Attention),
                        TableInfo("Bord 11", "4 platser", "UPPTAGET", TableStatus.Upptagen),
                        TableInfo("Bord 12", "6 platser", "LEDIGT", TableStatus.Ledig),
                    )

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(tables) { table ->
                            TableCard(table = table, onClick = onTableClick)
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

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "VALD BOKNING",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Anna Andersson",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D2421)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "17:30 · 2 gäster · 60 minuters sittning",
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Välj ett ledigt bord i planlösningen.",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF1D2421)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { /* No-op */ },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F4F3E)),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Text(text = "Tilldela bord", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

enum class TableStatus { Ledig, Upptagen, Attention }

data class TableInfo(
    val name: String,
    val seats: String,
    val statusText: String,
    val status: TableStatus
)

@Composable
fun TableCard(table: TableInfo, onClick: () -> Unit) {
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
fun SummaryCard(number: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = number,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1D2421)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                color = Color.Gray,
                fontWeight = FontWeight.Medium
            )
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
    selectedCategory: String,
    onCategoryChange: (String) -> Unit,
    onBackToTables: () -> Unit,
    cartItems: List<CartItem>,
    onUpdateCart: (List<CartItem>) -> Unit,
    drinksSent: Boolean,
    foodSent: Boolean,
    onSendOrder: () -> Unit,
    onOpenHelaNotan: () -> Unit
) {
    val darkGreen = Color(0xFF2F4F3E)
    var itemToCustomize by remember { mutableStateOf<MenuItemModel?>(null) }

    // Dialog for options (stekgrad, tillbehör)
    if (itemToCustomize != null) {
        CustomizeItemDialog(
            item = itemToCustomize!!,
            onDismiss = { itemToCustomize = null },
            onConfirm = { options ->
                val newItem = CartItem(
                    id = itemToCustomize!!.id + options.values.joinToString("_"),
                    title = itemToCustomize!!.title,
                    description = itemToCustomize!!.description,
                    price = itemToCustomize!!.price,
                    quantity = 1,
                    category = itemToCustomize!!.category,
                    options = options
                )
                val existingIndex = cartItems.indexOfFirst { it.id == newItem.id }
                if (existingIndex >= 0) {
                    val updated = cartItems.toMutableList()
                    updated[existingIndex] = updated[existingIndex].copy(quantity = updated[existingIndex].quantity + 1)
                    onUpdateCart(updated)
                } else {
                    onUpdateCart(cartItems + newItem)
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
                        text = "Bord 04",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D2421)
                    )
                    Text(
                        text = "4 gäster",
                        fontSize = 15.sp,
                        color = Color.Gray
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFE8F2EC)
                    ) {
                        Text(
                            text = "Bokat",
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
                    status = if (drinksSent) "Tillagd ✓" else "Pågår",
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
                        Text(
                            text = selectedCategory,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D2421)
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        val itemsList = when (selectedCategory) {
                            "Dryck" -> listOf(
                                MenuItemModel("d1", "Mineralvatten", "33 cl · naturell eller citron", 35, "Dryck"),
                                MenuItemModel("d2", "Läsk", "33 cl · välj sort", 39, "Dryck"),
                                MenuItemModel("d3", "Alkoholfri öl", "33 cl", 55, "Dryck"),
                                MenuItemModel("d4", "Kaffe", "Bryggkaffe", 32, "Dryck"),
                                MenuItemModel("d5", "Husets lemonad", "Citron · mynta · sodavatten", 45, "Dryck")
                            )
                            "Förrätt" -> listOf(
                                MenuItemModel("f1", "Toast Skogen", "Räkor · dill · smörstekt bröd", 145, "Förrätt"),
                                MenuItemModel("f2", "Dagens soppa", "Serveras med bröd", 125, "Förrätt")
                            )
                            "Varmrätt" -> listOf(
                                MenuItemModel("v1", "Grillad oxfilé", "Potatisgratäng · rödvinssås", 349, "Varmrätt", true, listOf("Rare", "Medium", "Well-done"), listOf("Potatisgratäng", "Pommes frites", "Rostat ris")),
                                MenuItemModel("v2", "Ugnsbakad röding", "Potatis · citronsås", 289, "Varmrätt", true, emptyList(), listOf("Kokt potatis", "Sötpotatispuré")),
                                MenuItemModel("v3", "Svamprisotto", "Kantareller · parmesan · örter", 195, "Varmrätt")
                            )
                            "Efterrätt" -> listOf(
                                MenuItemModel("e1", "Chokladfondant", "Serveras med vaniljglass", 115, "Efterrätt"),
                                MenuItemModel("e2", "Crème brûlée", "Klassisk vaniljkräm", 105, "Efterrätt"),
                                MenuItemModel("e3", "Vaniljglass med bär", "Svenska sommarbär", 85, "Efterrätt")
                            )
                            else -> emptyList()
                        }

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(itemsList) { item ->
                                DetailedMenuItemRow(
                                    item = item,
                                    onAdd = {
                                        if (item.hasOptions) {
                                            itemToCustomize = item
                                        } else {
                                            val newItem = CartItem(
                                                id = item.id,
                                                title = item.title,
                                                description = item.description,
                                                price = item.price,
                                                quantity = 1,
                                                category = item.category
                                            )
                                            val existingIndex = cartItems.indexOfFirst { it.id == newItem.id && it.options.isEmpty() }
                                            if (existingIndex >= 0) {
                                                val updated = cartItems.toMutableList()
                                                updated[existingIndex] = updated[existingIndex].copy(quantity = updated[existingIndex].quantity + 1)
                                                onUpdateCart(updated)
                                            } else {
                                                onUpdateCart(cartItems + newItem)
                                            }
                                        }
                                    }
                                )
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
                                    text = "Kvitti / Beställning",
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
                                text = "Bord 04 · 4 gäster",
                                fontSize = 13.sp,
                                color = Color.Gray
                            )

                            // Feedback banner if drinks sent
                            if (drinksSent && selectedCategory == "Förrätt") {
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
                            if (foodSent && selectedCategory != "Förrätt" && selectedCategory != "Dryck") {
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

                            if (cartItems.isEmpty()) {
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
                                    cartItems.forEach { cartItem ->
                                        CartItemRow(
                                            item = cartItem,
                                            onIncrement = {
                                                val updated = cartItems.map {
                                                    if (it.id == cartItem.id) it.copy(quantity = it.quantity + 1) else it
                                                }
                                                onUpdateCart(updated)
                                            },
                                            onDecrement = {
                                                val updated = cartItems.mapNotNull {
                                                    if (it.id == cartItem.id) {
                                                        if (it.quantity > 1) it.copy(quantity = it.quantity - 1) else null
                                                    } else {
                                                        it
                                                    }
                                                }
                                                onUpdateCart(updated)
                                            },
                                            onRemove = {
                                                val updated = cartItems.filter { it.id != cartItem.id }
                                                onUpdateCart(updated)
                                            }
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = Color(0xFFEFEEEA), thickness = 1.dp)

                            val totalSum = cartItems.sumOf { it.price * it.quantity }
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
    onConfirm: (Map<String, String>) -> Unit
) {
    val darkGreen = Color(0xFF2F4F3E)
    var selectedStekgrad by remember { mutableStateOf(item.availableStekgrader.firstOrNull() ?: "") }
    var selectedTillbehor by remember { mutableStateOf(item.availableTillbehor.firstOrNull() ?: "") }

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
                    text = "Anpassa: ${item.title}",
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
                            onConfirm(options)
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
