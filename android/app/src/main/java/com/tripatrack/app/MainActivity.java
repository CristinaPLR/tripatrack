package com.tripatrack.app;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONException;
import org.json.JSONObject;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String token = SessionStore.token(this);
        if (token == null) {
            goToLogin();
            return;
        }

        setContentView(R.layout.activity_main);
        TextView welcome = findViewById(R.id.welcomeText);
        welcome.setText("Cargando...");

        // El servidor confirma que el token sigue vigente
        ApiClient.call("GET", "/me", token, null, r -> {
            if (r.code == 200) {
                try {
                    welcome.setText("Sesión iniciada como\n" + new JSONObject(r.body).getString("email"));
                } catch (JSONException e) {
                    welcome.setText("Respuesta inesperada del servidor");
                }
            } else if (r.code == 401) {
                SessionStore.clear(this);
                goToLogin();
            } else {
                welcome.setText(r.code == -1 ? r.body : "Error " + r.code);
            }
        });

        findViewById(R.id.logoutButton).setOnClickListener(v -> {
            SessionStore.clear(this);
            goToLogin();
        });
    }

    private void goToLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}