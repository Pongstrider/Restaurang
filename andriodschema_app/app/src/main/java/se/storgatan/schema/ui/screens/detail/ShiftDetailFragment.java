package se.storgatan.schema.ui.screens.detail;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import dagger.hilt.android.AndroidEntryPoint;
import se.storgatan.schema.R;
import se.storgatan.schema.domain.Employee;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftFormat;

@AndroidEntryPoint
public class ShiftDetailFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_shift_detail, container, false);
    }

    private void openRelease(View view, ShiftDetailViewModel viewModel, boolean targetAll) {
        ShiftDetailUiState state = viewModel.getState().getValue();
        String id = state != null && state.getShift() != null ? state.getShift().getId() : null;
        if (id == null) return;

        Bundle args = new Bundle();
        args.putString("shiftId", id);
        args.putBoolean("targetAll", targetAll);
        Navigation.findNavController(view).navigate(R.id.action_detail_to_release, args);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ShiftDetailViewModel viewModel = new ViewModelProvider(this).get(ShiftDetailViewModel.class);

        ProgressBar progress = view.findViewById(R.id.progress);
        View content = view.findViewById(R.id.content);
        TextView error = view.findViewById(R.id.tv_error);
        TextView date = view.findViewById(R.id.tv_date);
        TextView type = view.findViewById(R.id.badge_type);
        TextView time = view.findViewById(R.id.tv_time);
        TextView coworkersLabel = view.findViewById(R.id.tv_coworkers_label);
        ChipGroup coworkers = view.findViewById(R.id.chip_group_coworkers);
        View actions = view.findViewById(R.id.actions_mine);
        View releasedBadge = view.findViewById(R.id.badge_released);
        View release = view.findViewById(R.id.btn_release);
        View swap = view.findViewById(R.id.btn_swap);
        View unrelease = view.findViewById(R.id.btn_unrelease);
        ImageButton back = view.findViewById(R.id.btn_back);

        back.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        release.setOnClickListener(v -> openRelease(view, viewModel, true));
        swap.setOnClickListener(v -> openRelease(view, viewModel, false));
        unrelease.setOnClickListener(v -> viewModel.unrelease());

        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            progress.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
            content.setVisibility(state.getShift() == null ? View.GONE : View.VISIBLE);
            if (state.getShift() == null) {
                error.setVisibility(state.isLoading() ? View.GONE : View.VISIBLE);
                error.setText(state.getError() == null ? "Passet kunde inte hämtas." : state.getError());
                return;
            }

            Shift shift = state.getShift();
            date.setText(ShiftFormat.longDate(shift.getDate()));
            type.setText(ShiftFormat.type(shift.getType()));
            time.setText(ShiftFormat.time(shift.getStart(), shift.getEnd()));
            boolean isReleased = shift.isReleased();
            releasedBadge.setVisibility(isReleased ? View.VISIBLE : View.GONE);
            actions.setVisibility(View.VISIBLE);
            release.setVisibility(isReleased ? View.GONE : View.VISIBLE);
            swap.setVisibility(isReleased ? View.GONE : View.VISIBLE);
            unrelease.setVisibility(isReleased ? View.VISIBLE : View.GONE);

            coworkers.removeAllViews();
            for (Employee employee : shift.getCoworkers()) {
                Chip chip = new Chip(requireContext());
                chip.setText(employee.getName());
                chip.setClickable(false);
                chip.setCheckable(false);
                coworkers.addView(chip);
            }
            boolean hasCoworkers = !shift.getCoworkers().isEmpty();
            coworkersLabel.setVisibility(hasCoworkers ? View.VISIBLE : View.GONE);
            coworkers.setVisibility(hasCoworkers ? View.VISIBLE : View.GONE);
            error.setVisibility(state.getError() == null ? View.GONE : View.VISIBLE);
            error.setText(state.getError());
        });
    }
}
