package se.storgatan.schema.ui.screens.login;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import dagger.hilt.android.AndroidEntryPoint;
import se.storgatan.schema.R;

@AndroidEntryPoint
public class LoginFragment extends Fragment {

    private LoginViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_login, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(LoginViewModel.class);

        EditText editEmail = view.findViewById(R.id.et_email);
        EditText editPassword = view.findViewById(R.id.et_password);
        Button btnLogin = view.findViewById(R.id.btn_login);
        TextView textError = view.findViewById(R.id.tv_error);
        ProgressBar progressBar = view.findViewById(R.id.progress);

        editEmail.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable s) { viewModel.onEmailChange(s.toString()); }
        });
        editPassword.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable s) { viewModel.onPasswordChange(s.toString()); }
        });

        btnLogin.setOnClickListener(v -> viewModel.login());

        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            btnLogin.setEnabled(!state.isLoading());
            editEmail.setEnabled(!state.isLoading());
            editPassword.setEnabled(!state.isLoading());
            progressBar.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
            btnLogin.setText(state.isLoading() ? "" : "Logga in");

            if (state.getError() != null) {
                textError.setVisibility(View.VISIBLE);
                textError.setText(state.getError());
            } else {
                textError.setVisibility(View.GONE);
            }

        });
    }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
    }
}
