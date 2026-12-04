package com.example.demo1;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

import com.example.demo1.api.ApiClient;
import com.example.demo1.model.Meny;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity
{

    private TextView textView;

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        textView = findViewById(R.id.textView);
        textView.setText("Hämtar...");

        ApiClient.getApi().getMeny().enqueue(new Callback<List<Meny>>() {
            @Override
            public void onResponse(Call<List<Meny>> call, Response<List<Meny>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    StringBuilder sb = new StringBuilder();
                    for (Meny r : response.body()) {
                        sb.append(r.getNamn()).append(" - ").append(r.getPris()).append(" kr\n");
                    }
                    textView.setText(sb.toString());
                } else {
                    textView.setText("Fel: " + response.code());
                }
            }

            @Override
            public void onFailure(Call<List<Meny>> call, Throwable t) {
                textView.setText("Nätverksfel: " + t.getMessage());
            }
        });
    }
}
