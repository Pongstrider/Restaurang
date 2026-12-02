package se.storgatan.schema.ui.screens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import se.storgatan.schema.domain.Shift
import se.storgatan.schema.domain.ShiftRepository
import se.storgatan.schema.domain.userMessage
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class CalendarUiState(
    val currentMonth: YearMonth = YearMonth.of(2026, 12),
    val selectedDate: LocalDate? = null,
    val shifts: List<Shift> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
) {
    /** Pass under den valda månaden */
    val shiftsInMonth: List<Shift>
        get() = shifts.filter { YearMonth.from(it.date) == currentMonth }

    /** Månadens pass grupperade per datum */
    val shiftsByDate: Map<LocalDate, List<Shift>>
        get() = shiftsInMonth.groupBy { it.date }

    /** Pass för det valda datumet (eller för hela månaden om inget datum är valt) */
    val selectedDateShifts: List<Shift>
        get() = if (selectedDate != null) {
            shifts.filter { it.date == selectedDate }
        } else {
            shiftsInMonth
        }
}

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val shiftRepository: ShiftRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CalendarUiState())
    val state: StateFlow<CalendarUiState> = _state

    init {
        load()
        viewModelScope.launch {
            shiftRepository.changes.collect { load(silent = true) }
        }
    }

    fun nextMonth() {
        _state.update { it.copy(currentMonth = it.currentMonth.plusMonths(1), selectedDate = null) }
    }

    fun previousMonth() {
        _state.update { it.copy(currentMonth = it.currentMonth.minusMonths(1), selectedDate = null) }
    }

    fun selectDate(date: LocalDate) {
        _state.update {
            val newSelected = if (it.selectedDate == date) null else date
            it.copy(selectedDate = newSelected)
        }
    }

    fun refresh() {
        _state.update { it.copy(isRefreshing = true) }
        load(silent = true, refreshing = true)
    }

    private fun load(silent: Boolean = false, refreshing: Boolean = false) {
        if (!silent) _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            try {
                val shifts = shiftRepository.myShifts()
                _state.update { current ->
                    val initialMonth = if (current.shifts.isEmpty() && shifts.isNotEmpty()) {
                        YearMonth.from(shifts.first().date)
                    } else {
                        current.currentMonth
                    }
                    current.copy(
                        shifts = shifts,
                        currentMonth = initialMonth,
                        isLoading = false,
                        isRefreshing = false,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(isLoading = false, isRefreshing = false, error = e.userMessage())
                }
            }
        }
    }
}
