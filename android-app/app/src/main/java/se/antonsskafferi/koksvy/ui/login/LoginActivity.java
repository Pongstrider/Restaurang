package se.antonsskafferi.koksvy.ui.login;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatActivity;

import se.antonsskafferi.koksvy.R;
import se.antonsskafferi.koksvy.ui.common.SystemBars;
import se.antonsskafferi.koksvy.ui.kitchen.KitchenActivity;

/**
 * Inloggning (mock): vilket användarnamn och lösenord som helst loggar in.
 * Riktig inloggning (t.ex. FirebaseAuth.signInWithEmailAndPassword eller POST /login)
 * kopplas in i {@link #login()}.
 */
public class LoginActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        SystemBars.setupKiosk(this, findViewById(android.R.id.content));

        EditText password = findViewById(R.id.input_password);
        password.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                login();
                return true;
            }
            return false;
        });

        View loginButton = findViewById(R.id.button_login);
        loginButton.setOnClickListener(v -> login());
    }

    private void login() {
        startActivity(new Intent(this, KitchenActivity.class));
        finish();
    }
}
