package se.storgatan.schema.ui.screens.calendar;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import dagger.hilt.android.AndroidEntryPoint;
import se.storgatan.schema.R;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftFormat;
import se.storgatan.schema.ui.screens.myshifts.ShiftAdapter;

@AndroidEntryPoint
public class CalendarFragment extends Fragment {

    private CalendarViewModel viewModel;
    private YearMonth displayedMonth = YearMonth.now();
    private LocalDate selectedDate = LocalDate.now();
    private CalendarAdapter calendarAdapter;
    private ShiftAdapter shiftAdapter;
    private RecyclerView calendarGrid;
    private TextView monthTitle;
    private TextView selectedDateTitle;
    private TextView emptyDay;
    private View calendarContent;
    private List<Shift> allShifts = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_calendar, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CalendarViewModel.class);

        calendarContent = view.findViewById(R.id.calendar_content);
        calendarGrid = view.findViewById(R.id.calendar_grid);
        monthTitle = view.findViewById(R.id.tv_month);
        selectedDateTitle = view.findViewById(R.id.tv_selected_date);
        emptyDay = view.findViewById(R.id.empty_day);
        RecyclerView shiftsRecycler = view.findViewById(R.id.recycler_shifts);
        SwipeRefreshLayout swipeRefresh = view.findViewById(R.id.swipe_refresh);
        ProgressBar progressBar = view.findViewById(R.id.progress);
        TextView error = view.findViewById(R.id.tv_error);

        calendarAdapter = new CalendarAdapter(this::selectDay);
        calendarGrid.setLayoutManager(new GridLayoutManager(requireContext(), 7));
        calendarGrid.setAdapter(calendarAdapter);
        calendarGrid.setNestedScrollingEnabled(false);

        shiftAdapter = new ShiftAdapter(false, shiftId -> {
            Bundle args = new Bundle();
            args.putString("shiftId", shiftId);
            Navigation.findNavController(view).navigate(R.id.action_calendar_to_detail, args);
        });
        shiftsRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        shiftsRecycler.setAdapter(shiftAdapter);
        swipeRefresh.setOnRefreshListener(viewModel::refresh);

        view.findViewById(R.id.btn_previous_month).setOnClickListener(v -> changeMonth(-1));
        view.findViewById(R.id.btn_next_month).setOnClickListener(v -> changeMonth(1));

        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            swipeRefresh.setRefreshing(state.isRefreshing());
            if (state.isLoading()) {
                calendarContent.setVisibility(View.GONE);
                progressBar.setVisibility(View.VISIBLE);
                error.setVisibility(View.GONE);
                return;
            }

            progressBar.setVisibility(View.GONE);
            if (state.getError() != null && state.getShifts().isEmpty()) {
                calendarContent.setVisibility(View.GONE);
                error.setVisibility(View.VISIBLE);
                error.setText(state.getError());
                return;
            }

            error.setVisibility(View.GONE);
            calendarContent.setVisibility(View.VISIBLE);
            allShifts = new ArrayList<>(state.getShifts());
            allShifts.sort(Comparator.comparing(Shift::getDate)
                    .thenComparing(Shift::getStart, Comparator.nullsLast(Comparator.naturalOrder())));
            updateCalendar();
        });
    }

    private void selectDay(CalendarDay day) {
        selectedDate = day.getDate();
        displayedMonth = YearMonth.from(selectedDate);
        updateCalendar();
    }

    private void changeMonth(int amount) {
        int dayOfMonth = selectedDate.getDayOfMonth();
        displayedMonth = displayedMonth.plusMonths(amount);
        selectedDate = displayedMonth.atDay(Math.min(dayOfMonth, displayedMonth.lengthOfMonth()));
        updateCalendar();
    }

    private void updateCalendar() {
        if (getContext() == null || calendarAdapter == null) return;

        Locale swedish = Locale.forLanguageTag("sv-SE");
        monthTitle.setText(displayedMonth.atDay(1)
                .format(DateTimeFormatter.ofPattern("LLLL yyyy", swedish)));
        selectedDateTitle.setText(ShiftFormat.longDate(selectedDate));

        List<CalendarDay> days = new ArrayList<>(42);
        LocalDate firstOfMonth = displayedMonth.atDay(1);
        LocalDate firstCell = firstOfMonth.minusDays(firstOfMonth.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue());
        LocalDate today = LocalDate.now();
        for (int i = 0; i < 42; i++) {
            LocalDate date = firstCell.plusDays(i);
            List<Shift> shifts = allShifts.stream()
                    .filter(shift -> date.equals(shift.getDate()))
                    .collect(Collectors.toList());
            days.add(new CalendarDay(date, YearMonth.from(date).equals(displayedMonth),
                    date.equals(today), date.equals(selectedDate), shifts));
        }
        calendarAdapter.submitList(days);

        List<Shift> selectedShifts = allShifts.stream()
                .filter(shift -> selectedDate.equals(shift.getDate()))
                .collect(Collectors.toList());
        shiftAdapter.submitList(selectedShifts);
        emptyDay.setVisibility(selectedShifts.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
