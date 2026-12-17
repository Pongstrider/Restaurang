package se.storgatan.schema.ui.screens.available;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.snackbar.Snackbar;

import dagger.hilt.android.AndroidEntryPoint;
import se.storgatan.schema.R;

@AndroidEntryPoint
public class AvailableShiftsFragment extends Fragment {
    private AvailableShiftsViewModel viewModel;
    private AvailableShiftAdapter adapter;
    private String lastError;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_available_shifts, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AvailableShiftsViewModel.class);

        RecyclerView recycler = view.findViewById(R.id.recycler_shifts);
        SwipeRefreshLayout refresh = view.findViewById(R.id.swipe_refresh);
        ProgressBar progress = view.findViewById(R.id.progress);
        View empty = view.findViewById(R.id.empty_view);

        adapter = new AvailableShiftAdapter(viewModel::claim);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);
        refresh.setOnRefreshListener(viewModel::refresh);

        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            refresh.setRefreshing(state.isRefreshing());
            progress.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
            empty.setVisibility(!state.isLoading() && state.getItems().isEmpty() ? View.VISIBLE : View.GONE);
            recycler.setVisibility(state.getItems().isEmpty() ? View.GONE : View.VISIBLE);
            adapter.submitList(state.getItems());
            adapter.setClaimingId(state.getClaimingId());

            if (state.getError() != null && !state.getError().equals(lastError)) {
                lastError = state.getError();
                Snackbar.make(view, state.getError(), Snackbar.LENGTH_LONG).show();
            } else if (state.getError() == null) {
                lastError = null;
            }

            if (state.getClaimedShiftId() != null) {
                Bundle args = new Bundle();
                args.putString("shiftId", state.getClaimedShiftId());
                viewModel.clearClaimed();
                Navigation.findNavController(view).navigate(R.id.action_available_to_confirmation, args);
            }
        });
    }
}
