package com.example.demo1

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.demo1.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ConnectedOrderScreen(
    table: TableInfoModel,
    repository: PayaraOrderRepository,
    onCategoryChange: (String) -> Unit,
    onBackToTables: () -> Unit,
    onVisitClosed: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { LocalOrderStore(context, BuildConfig.RESTAURANT_API_URL) }
    val scope = rememberCoroutineScope()
    var local by remember { mutableStateOf<LocalOrderState?>(null) }
    var bill by remember { mutableStateOf<VisitBill?>(null) }
    var busy by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var billOpen by remember { mutableStateOf(false) }
    var confirmClose by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun persist(state: LocalOrderState) {
        store.save(table.id, state)
        local = state
    }

    suspend fun loadVisit() {
        val saved = store.load(table.id)
        local = saved
        if (saved != null && saved.cart.isNotEmpty()) {
            bill = repository.bill(saved.visitId)
        } else {
            val active = repository.activeVisit(table.id)
                ?: repository.openVisit(table.id, table.bookingName, table.guestCount)
            val snapshot = repository.bill(active.id)
            persist(LocalOrderState(active.id))
            bill = snapshot
        }
    }

    fun runAction(isSend: Boolean = false, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        sending = isSend
        message = null
        scope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                message = orderError(error)
            } finally {
                sending = false
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            loadVisit()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            message = orderError(error)
        } finally {
            busy = false
        }
    }

    val snapshot = bill
    val state = local
    val cart = state?.cart.orEmpty()
    val pending = state?.pending
    val rejectedBecauseVisitClosed = state?.rejectedBecauseVisitClosed == true
    val visitClosed = rejectedBecauseVisitClosed || snapshot?.visit?.closed == true
    val sent = snapshot?.orders.orEmpty().flatMap { order -> order.lines.map { it.toDisplay() } }
    val display = table.copy(
        guestCount = snapshot?.visit?.guests ?: table.guestCount,
        bookingName = if (snapshot == null) table.bookingName else snapshot.visit.guestName,
        cartItems = cart.map { it.toDisplay() },
        sentOrders = sent,
        drinksSent = sent.any { it.category == "Dryck" },
        foodSent = sent.any { it.category != "Dryck" }
    )

    if (billOpen) {
        val closeBlock = when {
            visitClosed -> "Besöket är redan avslutat."
            snapshot == null -> "Hämta notan innan besöket avslutas."
            pending != null -> "Bekräfta skickningen innan besöket avslutas."
            cart.isNotEmpty() -> "Skicka eller ta bort de oskickade raderna först."
            snapshot.openTickets > 0 -> "Köket har ${snapshot.openTickets} lappar kvar."
            else -> null
        }
        HelaNotanDialog(
            table = display,
            total = snapshot?.total ?: 0,
            onDismiss = { if (!busy) billOpen = false },
            busy = busy,
            message = message ?: closeBlock,
            canClose = closeBlock == null && !busy,
            onReload = {
                if (state != null) runAction { bill = repository.bill(state.visitId) }
            },
            onCloseVisit = { confirmClose = true }
        )
    }

    if (confirmClose && state != null) {
        AlertDialog(
            onDismissRequest = { confirmClose = false },
            title = { Text("Avsluta besök?") },
            text = { Text("Notan sparas i historiken och bordet blir ledigt.") },
            dismissButton = { TextButton(onClick = { confirmClose = false }) { Text("Avbryt") } },
            confirmButton = {
                TextButton(onClick = {
                    confirmClose = false
                    runAction {
                        val current = local ?: return@runAction
                        if (current.cart.isNotEmpty() || current.pending != null) return@runAction
                        try {
                            repository.close(current.visitId)
                        } catch (error: HttpStatusException) {
                            if (error.statusCode == 409) bill = repository.bill(current.visitId)
                            throw error
                        }
                        store.clear(table.id)
                        billOpen = false
                        onVisitClosed()
                    }
                }) { Text("Avsluta besök") }
            }
        )
    }

    BestallningScreen(
        table = display,
        selectedCategory = table.currentCategory,
        onCategoryChange = onCategoryChange,
        onBackToTables = { if (!busy) onBackToTables() },
        cartEditable = (snapshot != null || rejectedBecauseVisitClosed) && !busy && pending == null,
        canAdd = snapshot != null && !visitClosed,
        canSend = !busy && cart.isNotEmpty() && (pending != null || (snapshot != null && !visitClosed)),
        pending = pending != null,
        sending = sending,
        visitLoading = busy && snapshot == null,
        orderMessage = message ?: when {
            pending != null -> "Skickningen väntar på bekräftelse. Försök igen med samma beställning."
            rejectedBecauseVisitClosed -> "Besöket är avslutat. Oskickade rader finns kvar för det besöket."
            visitClosed -> "Besöket är avslutat."
            else -> null
        },
        onRetryVisit = if (snapshot == null && !busy) {
            { runAction { loadVisit() } }
        } else null,
        onUpdateCart = { items ->
            if (!busy && state != null && pending == null) {
                try {
                    persist(state.copy(cart = items.map { it.toDraft() }))
                } catch (error: Exception) {
                    message = orderError(error)
                }
            }
        },
        onSendOrder = {
            val current = local
            if (current != null && current.cart.isNotEmpty()) runAction(isSend = true) {
                val frozen = current.prepareOrder()
                // Persist before the POST. On cancellation or network failure, retain the exact request.
                persist(frozen)
                val response = try {
                    repository.send(requireNotNull(frozen.pending))
                } catch (error: HttpStatusException) {
                    when {
                        error.statusCode == 409 && error.serverCode == "VISIT_CLOSED" ->
                            persist(frozen.copy(pending = null, rejectedBecauseVisitClosed = true))
                        error.statusCode == 400 -> persist(frozen.copy(pending = null))
                    }
                    throw error
                }
                check(response.visitId == frozen.visitId)
                val sentIds = frozen.cart.mapTo(mutableSetOf()) { it.localId }
                val currentCart = requireNotNull(local).cart
                persist(frozen.copy(cart = currentCart.filterNot { it.localId in sentIds }, pending = null))
                bill = snapshot?.let { previous ->
                    val orders = (previous.orders + response).distinctBy { it.id }
                    previous.copy(orders = orders, total = orders.sumOf { order ->
                        order.lines.sumOf { it.price.toLong() * it.quantity }
                    })
                }
                onCategoryChange(when (table.currentCategory) {
                    "Dryck" -> "Förrätt"
                    "Förrätt" -> "Varmrätt"
                    else -> "Efterrätt"
                })
                message = "Beställning ${response.id} sparad."
            }
        },
        onOpenHelaNotan = {
            if (state != null && !busy) {
                billOpen = true
                runAction { bill = repository.bill(state.visitId) }
            }
        }
    )
}

private fun orderError(error: Exception): String = when (error) {
    is HttpStatusException -> error.serverMessage ?: "Servern svarade med HTTP ${error.statusCode}."
    is java.io.IOException -> error.message?.takeIf { it.startsWith("Kunde inte") }
        ?: "Kunde inte kommunicera med servern. Försök igen."
    else -> "Kunde inte läsa eller spara uppgifterna."
}

private fun DraftItem.toDisplay() = CartItem(
    localId, name, description, price, quantity, category, choices(temperature, side), comment, dishId
)

private fun ConfirmedLine.toDisplay() = CartItem(
    id.toString(), name, "", price, quantity, category, choices(temperature, side), comment, dishId
)

private fun CartItem.toDraft() = DraftItem(
    id, dishId, title, description, category, price, quantity, options["Stekgrad"], options["Tillbehör"], comment
)

private fun choices(temperature: String?, side: String?) = buildMap {
    if (temperature != null) put("Stekgrad", temperature)
    if (side != null) put("Tillbehör", side)
}
