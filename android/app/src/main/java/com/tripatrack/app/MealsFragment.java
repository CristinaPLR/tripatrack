package com.tripatrack.app;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MealsFragment extends Fragment {

    private final List<Long> dishIds = new ArrayList<>();
    private final List<String> dishNames = new ArrayList<>();
    private final List<String> historyLines = new ArrayList<>();

    private Spinner dishSpinner;
    private Button timeButton;
    private Button saveButton;
    private TextView messageText;
    private ArrayAdapter<String> dishAdapter;
    private ArrayAdapter<String> historyAdapter;
    private int hour;
    private int minute;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_meals, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        dishSpinner = view.findViewById(R.id.dishSpinner);
        timeButton = view.findViewById(R.id.timeButton);
        saveButton = view.findViewById(R.id.saveButton);
        messageText = view.findViewById(R.id.messageText);

        dishAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, dishNames);
        dishAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        dishSpinner.setAdapter(dishAdapter);

        historyAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, historyLines);
        ((ListView) view.findViewById(R.id.historyList)).setAdapter(historyAdapter);

        LocalTime now = LocalTime.now();
        hour = now.getHour();
        minute = now.getMinute();
        updateTimeButton();

        timeButton.setOnClickListener(v -> new TimePickerDialog(requireContext(),
                (picker, h, m) -> {
                    hour = h;
                    minute = m;
                    updateTimeButton();
                }, hour, minute, true).show());
        saveButton.setOnClickListener(v -> saveMeal());

        loadDishes();
        loadHistory();
    }

    private void updateTimeButton() {
        timeButton.setText(String.format(Locale.US, "Hora: %02d:%02d", hour, minute));
    }

    private void loadDishes() {
        ApiClient.call("GET", "/dishes", null, null, r -> {
            if (!isAdded()) {
                return;
            }
            if (r.code != 200) {
                messageText.setText(errorText(r));
                return;
            }
            try {
                JSONArray array = new JSONArray(r.body);
                dishIds.clear();
                dishNames.clear();
                for (int i = 0; i < array.length(); i++) {
                    JSONObject dish = array.getJSONObject(i);
                    dishIds.add(dish.getLong("id"));
                    dishNames.add(dish.getString("name"));
                }
                dishAdapter.notifyDataSetChanged();
            } catch (JSONException e) {
                messageText.setText("Respuesta inesperada del servidor");
            }
        });
    }

    private void loadHistory() {
        ApiClient.call("GET", "/meals", SessionStore.token(requireContext()), null, r -> {
            if (!isAdded()) {
                return;
            }
            if (r.code == 401) {
                ((MainActivity) requireActivity()).endSession();
                return;
            }
            if (r.code != 200) {
                messageText.setText(errorText(r));
                return;
            }
            try {
                JSONArray array = new JSONArray(r.body);
                historyLines.clear();
                DateTimeFormatter format = DateTimeFormatter.ofPattern("d MMM HH:mm",
                        Locale.forLanguageTag("es"));
                for (int i = 0; i < array.length(); i++) {
                    JSONObject meal = array.getJSONObject(i);
                    String when = OffsetDateTime.parse(meal.getString("eatenAt"))
                            .atZoneSameInstant(ZoneId.systemDefault())
                            .format(format);
                    historyLines.add(meal.getString("dishName") + " · " + when);
                }
                if (historyLines.isEmpty()) {
                    historyLines.add("Aún no registras comidas");
                }
                historyAdapter.notifyDataSetChanged();
            } catch (JSONException e) {
                messageText.setText("Respuesta inesperada del servidor");
            }
        });
    }

    private void saveMeal() {
        if (dishIds.isEmpty()) {
            messageText.setText("Aún no cargan los platos");
            return;
        }
        long dishId = dishIds.get(dishSpinner.getSelectedItemPosition());

        // Hora elegida hoy; si queda en el futuro, se toma de ayer
        OffsetDateTime eatenAt = OffsetDateTime.now()
                .withHour(hour).withMinute(minute).withSecond(0).withNano(0);
        if (eatenAt.isAfter(OffsetDateTime.now())) {
            eatenAt = eatenAt.minusDays(1);
        }

        JSONObject body = new JSONObject();
        try {
            body.put("dishId", dishId);
            body.put("eatenAt", eatenAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        } catch (JSONException e) {
            messageText.setText("No se pudo preparar la solicitud");
            return;
        }

        saveButton.setEnabled(false);
        messageText.setText("Guardando...");
        ApiClient.call("POST", "/meals", SessionStore.token(requireContext()), body, r -> {
            if (!isAdded()) {
                return;
            }
            saveButton.setEnabled(true);
            if (r.code == 201) {
                messageText.setText("Comida guardada ✓");
                loadHistory();
            } else if (r.code == 401) {
                ((MainActivity) requireActivity()).endSession();
            } else {
                messageText.setText(errorText(r));
            }
        });
    }

    private String errorText(ApiClient.Response r) {
        if (r.code == -1) {
            return r.body;
        }
        if (r.code == 400) {
            return "Datos inválidos. Revisa el plato y la hora.";
        }
        return "Error inesperado (" + r.code + ")";
    }
}