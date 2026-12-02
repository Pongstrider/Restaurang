package se.storgatan.schema.ui.screens.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import se.storgatan.schema.domain.Shift
import se.storgatan.schema.domain.ShiftFormat
import se.storgatan.schema.ui.components.ShiftListCard
import se.storgatan.schema.ui.theme.Accent
import se.storgatan.schema.ui.theme.AccentLight
import se.storgatan.schema.ui.theme.CardBorder
import se.storgatan.schema.ui.theme.TextMuted
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    onShiftClick: (String) -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    Column(Modifier.fillMaxSize()) {
        // Rubrik
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Kalender", style = MaterialTheme.typography.headlineLarge)
        }

        when {
            state.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Accent)
                }
            }
            state.error != null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(state.error!!, color = MaterialTheme.colorScheme.error)
                }
            }
            else -> {
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = viewModel::refresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // Info om chefens planering (en månad i förväg)
                        item {
                            PlanningNoticeCard()
                        }

                        // Månadsväljare (< December 2026 >)
                        item {
                            MonthHeader(
                                currentMonth = state.currentMonth,
                                onPreviousMonth = viewModel::previousMonth,
                                onNextMonth = viewModel::nextMonth,
                            )
                        }

                        // Kalendergrid
                        item {
                            MonthCalendarGrid(
                                currentMonth = state.currentMonth,
                                shiftsByDate = state.shiftsByDate,
                                selectedDate = state.selectedDate,
                                onDateSelected = viewModel::selectDate,
                            )
                        }

                        // Rubrik för valda/aktuella pass
                        item {
                            val title = if (state.selectedDate != null) {
                                "Pass för ${ShiftFormat.longDate(state.selectedDate!!)}"
                            } else {
                                "Alla pass i ${formatMonthName(state.currentMonth)} (${state.shiftsInMonth.size} st)"
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }

                        // Pass-lista
                        val activeShifts = state.selectedDateShifts
                        if (activeShifts.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (state.selectedDate != null) {
                                            "Inga pass inbokade detta datum."
                                        } else {
                                            "Inga pass inbokade denna månad."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted,
                                    )
                                }
                            }
                        } else {
                            items(activeShifts, key = { it.id }) { shift ->
                                ShiftListCard(shift = shift, onClick = { onShiftClick(shift.id) })
                            }
                        }

                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanningNoticeCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AccentLight),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.EventNote,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(24.dp),
            )
            Column {
                Text(
                    text = "Månadsplanering",
                    style = MaterialTheme.typography.titleSmall,
                    color = Accent,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Chefen Nader planerar schemat en månad i förväg. Bläddra framåt för kommande pass.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MonthHeader(
    currentMonth: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPreviousMonth) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBackIos,
                contentDescription = "Föregående månad",
                tint = Accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = formatMonthYear(currentMonth),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        IconButton(onClick = onNextMonth) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = "Nästa månad",
                tint = Accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun MonthCalendarGrid(
    currentMonth: YearMonth,
    shiftsByDate: Map<LocalDate, List<Shift>>,
    selectedDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Veckodagar Huvud (Mån, Tis, Ons, Tor, Fre, Lör, Sön)
            Row(modifier = Modifier.fillMaxWidth()) {
                val weekDays = listOf("Mån", "Tis", "Ons", "Tor", "Fre", "Lör", "Sön")
                weekDays.forEach { dayName ->
                    Text(
                        text = dayName,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Datum-grid
            val firstDayOfMonth = currentMonth.atDay(1)
            val daysInMonth = currentMonth.lengthOfMonth()
            // 1 = Monday, 7 = Sunday -> offset index 0..6
            val startOffset = firstDayOfMonth.dayOfWeek.value - 1
            val totalCells = startOffset + daysInMonth
            val rows = (totalCells + 6) / 7

            for (row in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNumber = cellIndex - startOffset + 1

                        if (dayNumber in 1..daysInMonth) {
                            val date = currentMonth.atDay(dayNumber)
                            val hasShifts = shiftsByDate.containsKey(date)
                            val isSelected = selectedDate == date

                            CalendarDayCell(
                                dayNumber = dayNumber,
                                hasShifts = hasShifts,
                                isSelected = isSelected,
                                onClick = { onDateSelected(date) },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            // Tom cell för dagar utanför månaden
                            Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    hasShifts: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(2.dp)
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(
                when {
                    isSelected -> Accent
                    hasShifts -> AccentLight
                    else -> Color.Transparent
                },
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = dayNumber.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (hasShifts || isSelected) FontWeight.Bold else FontWeight.Normal,
                ),
                color = when {
                    isSelected -> Color.White
                    hasShifts -> Accent
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (hasShifts) {
                Spacer(Modifier.height(1.dp))
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White else Accent),
                )
            }
        }
    }
}

private fun formatMonthYear(yearMonth: YearMonth): String {
    val formatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("sv-SE"))
    val formatted = yearMonth.format(formatter)
    return formatted.replaceFirstChar { it.uppercase() }
}

private fun formatMonthName(yearMonth: YearMonth): String {
    val formatter = DateTimeFormatter.ofPattern("MMMM", Locale.forLanguageTag("sv-SE"))
    return yearMonth.format(formatter)
}
