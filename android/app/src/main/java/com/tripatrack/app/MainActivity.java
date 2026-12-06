package com.tripatrack.app;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (SessionStore.token(this) == null) {
            goToLogin();
            return;
        }

        setContentView(R.layout.activity_main);
        findViewById(R.id.logoutButton).setOnClickListener(v -> endSession());

        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setOnItemSelectedListener(item -> {
            Fragment fragment;
            int id = item.getItemId();
            if (id == R.id.nav_meals) {
                fragment = new MealsFragment();
            } else if (id == R.id.nav_symptoms) {
                fragment = new SymptomsFragment();
            } else {
                fragment = new PatternsFragment();
            }
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragmentContainer, fragment)
                    .commit();
            return true;
        });

        if (savedInstanceState == null) {
            nav.setSelectedItemId(R.id.nav_meals);
        }
    }

    // Sirve para el botón Salir y para cuando el servidor dice que el token venció
    public void endSession() {
        SessionStore.clear(this);
        goToLogin();
    }

    private void goToLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}