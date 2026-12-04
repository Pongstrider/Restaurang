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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import dagger.hilt.android.AndroidEntryPoint;
import se.storgatan.schema.R;
import se.storgatan.schema.ui.screens.myshifts.ShiftAdapter;

@AndroidEntryPoint
public class CalendarFragment extends Fragment {

    private CalendarViewModel viewModel;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_calendar, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CalendarViewModel.class);

        RecyclerView recyclerView = view.findViewById(R.id.recycler_shifts);
        SwipeRefreshLayout swipeRefresh = view.findViewById(R.id.swipe_refresh);
        ProgressBar progressBar = view.findViewById(R.id.progress);
        View layoutEmpty = view.findViewById(R.id.empty_view);
        TextView textError = view.findViewById(R.id.tv_error);

        ShiftAdapter adapter = new ShiftAdapter(false, shiftId -> {
            Bundle args = new Bundle();
            args.putString("shiftId", shiftId);
            Navigation.findNavController(view).navigate(R.id.action_calendar_to_detail, args);
        });
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);
        swipeRefresh.setOnRefreshListener(viewModel::refresh);

        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            swipeRefresh.setRefreshing(state.isRefreshing());
            if (state.isLoading()) {
                progressBar.setVisibility(View.VISIBLE);
                recyclerView.setVisibility(View.GONE);
                layoutEmpty.setVisibility(View.GONE);
                textError.setVisibility(View.GONE);
            } else if (state.getError() != null && state.getShifts().isEmpty()) {
                progressBar.setVisibility(View.GONE);
                recyclerView.setVisibility(View.GONE);
                layoutEmpty.setVisibility(View.GONE);
                textError.setVisibility(View.VISIBLE);
                textError.setText(state.getError());
            } else if (state.getShifts().isEmpty()) {
                progressBar.setVisibility(View.GONE);
                recyclerView.setVisibility(View.GONE);
                layoutEmpty.setVisibility(View.VISIBLE);
                textError.setVisibility(View.GONE);
            } else {
                progressBar.setVisibility(View.GONE);
                recyclerView.setVisibility(View.VISIBLE);
                layoutEmpty.setVisibility(View.GONE);
                textError.setVisibility(View.GONE);
                adapter.submitList(state.getShifts());
            }
        });
    }
}
