package se.storgatan.schema.ui.screens.confirmation;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import dagger.hilt.android.AndroidEntryPoint;
import se.storgatan.schema.R;
import se.storgatan.schema.domain.Shift;
import se.storgatan.schema.domain.ShiftFormat;

@AndroidEntryPoint
public class ConfirmationFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_confirmation, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ConfirmationViewModel viewModel =
                new ViewModelProvider(this).get(ConfirmationViewModel.class);
        TextView title = view.findViewById(R.id.tv_confirmation_title);
        TextView shiftInfo = view.findViewById(R.id.tv_shift_info);
        TextView schedule = view.findViewById(R.id.tv_confirmation_schedule);
        TextView colleague = view.findViewById(R.id.tv_confirmation_colleague);
        TextView admin = view.findViewById(R.id.tv_confirmation_manager);
        Button done = view.findViewById(R.id.btn_done);

        Bundle args = getArguments();
        boolean releaseConfirmation = args != null && "release".equals(args.getString("mode"));
        String recipientName = args != null ? args.getString("recipientName") : null;
        if (releaseConfirmation) {
            title.setText(R.string.release_confirmation_title);
            schedule.setText(R.string.release_confirmation_schedule);
            if (recipientName == null || recipientName.isBlank()) {
                colleague.setText(R.string.release_confirmation_all);
            } else {
                colleague.setText(getString(R.string.release_confirmation_colleague, recipientName));
            }
            admin.setText(R.string.release_confirmation_admin);
            done.setText(R.string.release_confirmation_done);
        }

        viewModel.getShift().observe(getViewLifecycleOwner(), shift -> {
            if (shift != null) {
                shiftInfo.setText(formatShift(shift));
            }
        });
        done.setOnClickListener(v -> {
            int destination = releaseConfirmation
                    ? R.id.shiftDetailFragment : R.id.availableShiftsFragment;
            Navigation.findNavController(view).popBackStack(destination, false);
        });
    }

    private String formatShift(Shift shift) {
        return ShiftFormat.longDate(shift.getDate()) + ", "
                + ShiftFormat.type(shift.getType()).toLowerCase() + " "
                + ShiftFormat.time(shift.getStart(), shift.getEnd());
    }
}
