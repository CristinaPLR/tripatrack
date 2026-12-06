package com.tripatrack.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONException;
import org.json.JSONObject;

public class LoginActivity extends AppCompatActivity {

    private TextInputEditText emailInput;
    private TextInputEditText passwordInput;
    private TextView errorText;
    private Button loginButton;
    private Button registerButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        errorText = findViewById(R.id.errorText);
        loginButton = findViewById(R.id.loginButton);
        registerButton = findViewById(R.id.registerButton);

        loginButton.setOnClickListener(v -> submit(false));
        registerButton.setOnClickListener(v -> submit(true));
    }

    private void submit(boolean register) {
        String email = emailInput.getText() == null ? "" : emailInput.getText().toString().trim();
        String password = passwordInput.getText() == null ? "" : passwordInput.getText().toString();

        // Primera validación, en el celular. La API vuelve a validar igual.
        if (!email.contains("@")) {
            showError("Escribe un correo válido");
            return;
        }
        if (password.length() < 8) {
            showError("La contraseña debe tener al menos 8 caracteres");
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("email", email);
            body.put("password", password);
        } catch (JSONException e) {
            showError("No se pudo preparar la solicitud");
            return;
        }

        setBusy(true);
        if (register) {
            ApiClient.call("POST", "/register", null, body, r -> {
                if (r.code == 201) {
                    logIn(body, email);
                } else {
                    fail(r);
                }
            });
        } else {
            logIn(body, email);
        }
    }

    private void logIn(JSONObject body, String email) {
        ApiClient.call("POST", "/login", null, body, r -> {
            if (r.code != 200) {
                fail(r);
                return;
            }
            try {
                String token = new JSONObject(r.body).getString("token");
                SessionStore.save(this, token, email);
                startActivity(new Intent(this, MainActivity.class));
                finish();
            } catch (JSONException e) {
                setBusy(false);
                showError("Respuesta inesperada del servidor");
            }
        });
    }

    private void fail(ApiClient.Response r) {
        setBusy(false);
        if (r.code == -1) {
            showError(r.body);
        } else if (r.code == 401) {
            showError("Correo o contraseña incorrectos");
        } else if (r.code == 409) {
            showError("Ese correo ya está registrado");
        } else if (r.code == 400) {
            showError("Revisa tu correo y tu contraseña (mínimo 8 caracteres)");
        } else {
            showError("Error inesperado (" + r.code + ")");
        }
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }

    private void setBusy(boolean busy) {
        loginButton.setEnabled(!busy);
        registerButton.setEnabled(!busy);
        if (busy) {
            errorText.setVisibility(View.GONE);
        }
    }
}