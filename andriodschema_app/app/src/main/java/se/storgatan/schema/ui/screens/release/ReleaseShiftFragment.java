package se.storgatan.schema.ui.screens.release;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.material.textfield.TextInputEditText;

import dagger.hilt.android.AndroidEntryPoint;
import se.storgatan.schema.R;
import se.storgatan.schema.domain.Employee;
import se.storgatan.schema.domain.ShiftFormat;

@AndroidEntryPoint
public class ReleaseShiftFragment extends Fragment {
    private boolean renderingTargets;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_release_shift, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ReleaseShiftViewModel viewModel = new ViewModelProvider(this).get(ReleaseShiftViewModel.class);

        ProgressBar progress = view.findViewById(R.id.progress);
        ProgressBar submitProgress = view.findViewById(R.id.progress_submit);
        View content = view.findViewById(R.id.content);
        TextView shiftInfo = view.findViewById(R.id.tv_type_time);
        TextView error = view.findViewById(R.id.tv_error);
        TextInputEditText reason = view.findViewById(R.id.et_reason);
        RadioGroup targets = view.findViewById(R.id.radio_group_target);
        View submit = view.findViewById(R.id.btn_submit);
        View back = view.findViewById(R.id.btn_back);

        back.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        reason.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                viewModel.onReasonChange(s == null ? "" : s.toString());
            }
        });
        targets.setOnCheckedChangeListener((group, checkedId) -> {
            if (renderingTargets || checkedId == -1) return;
            View checked = group.findViewById(checkedId);
            Object tag = checked != null ? checked.getTag() : null;
            if (tag == null) {
                viewModel.selectAll();
            } else {
                String employeeId = tag.toString();
                ReleaseUiState current = viewModel.getState().getValue();
                if (current != null) {
                    for (Employee employee : current.getColleagues()) {
                        if (employee.getId().equals(employeeId)) {
                            viewModel.selectColleague(employee);
                            break;
                        }
                    }
                }
            }
        });
        submit.setOnClickListener(v -> viewModel.release());

        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            progress.setVisibility(state.isLoaded() ? View.GONE : View.VISIBLE);
            content.setVisibility(state.isLoaded() ? View.VISIBLE : View.GONE);
            if (!state.isLoaded()) return;

            if (state.getShift() != null) {
                shiftInfo.setText(ShiftFormat.type(state.getShift().getType()) + " "
                        + ShiftFormat.time(state.getShift().getStart(), state.getShift().getEnd()));
            }
            if (!reason.getText().toString().equals(state.getReason())) {
                reason.setText(state.getReason());
                reason.setSelection(reason.length());
            }
            bindTargetOptions(targets, state);

            boolean submitting = state.isSubmitting();
            submit.setEnabled(!submitting && state.getShift() != null);
            submitProgress.setVisibility(submitting ? View.VISIBLE : View.GONE);
            error.setVisibility(state.getError() == null ? View.GONE : View.VISIBLE);
            error.setText(state.getError());

            if (state.isSuccess()) {
                Navigation.findNavController(view).navigateUp();
            }
        });
    }

    private void bindTargetOptions(RadioGroup group, ReleaseUiState state) {
        renderingTargets = true;
        if (group.getChildCount() != state.getColleagues().size() + 1) {
            group.removeAllViews();
            RadioButton all = new RadioButton(requireContext());
            all.setId(View.generateViewId());
            all.setTag(null);
            all.setText(getString(R.string.release_target_all));
            group.addView(all);

            for (Employee employee : state.getColleagues()) {
                RadioButton option = new RadioButton(requireContext());
                option.setId(View.generateViewId());
                option.setTag(employee.getId());
                option.setText(employee.getName());
                group.addView(option);
            }
        }

        int selectedId = -1;
        for (int i = 0; i < group.getChildCount(); i++) {
            RadioButton option = (RadioButton) group.getChildAt(i);
            Object tag = option.getTag();
            boolean selected;
            if (state.isTargetAll()) {
                selected = tag == null;
            } else {
                selected = state.getSelectedColleague() != null && tag != null
                        && state.getSelectedColleague().getId().equals(tag.toString());
            }
            option.setChecked(selected);
            if (selected) selectedId = option.getId();
        }
        if (selectedId != -1) group.check(selectedId);
        renderingTargets = false;
    }
}
