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

import com.google.android.material.slider.Slider;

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

public class SymptomsFragment extends Fragment {

    private final List<Long> typeIds = new ArrayList<>();
    private final List<String> typeNames = new ArrayList<>();
    private final List<String> historyLines = new ArrayList<>();

    private Spinner typeSpinner;
    private Slider severitySlider;
    private TextView severityLabel;
    private Button timeButton;
    private Button saveButton;
    private View alertCard;
    private TextView alertText;
    private TextView messageText;
    private ArrayAdapter<String> typeAdapter;
    private ArrayAdapter<String> historyAdapter;
    private int hour;
    private int minute;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_symptoms, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        typeSpinner = view.findViewById(R.id.typeSpinner);
        severitySlider = view.findViewById(R.id.severitySlider);
        severityLabel = view.findViewById(R.id.severityLabel);
        timeButton = view.findViewById(R.id.timeButton);
        saveButton = view.findViewById(R.id.saveButton);
        alertCard = view.findViewById(R.id.alertCard);
        alertText = view.findViewById(R.id.alertText);
        messageText = view.findViewById(R.id.messageText);

        typeAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, typeNames);
        typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        typeSpinner.setAdapter(typeAdapter);

        historyAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, historyLines);
        ((ListView) view.findViewById(R.id.historyList)).setAdapter(historyAdapter);

        severitySlider.addOnChangeListener((slider, value, fromUser) ->
                severityLabel.setText("Intensidad: " + (int) value + "  (1 leve · 5 muy fuerte)"));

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
        saveButton.setOnClickListener(v -> saveSymptom());

        loadTypes();
        loadHistory();
    }

    private void updateTimeButton() {
        timeButton.setText(String.format(Locale.US, "Hora de inicio: %02d:%02d", hour, minute));
    }

    private void loadTypes() {
        ApiClient.call("GET", "/symptom-types", null, null, r -> {
            if (!isAdded()) {
                return;
            }
            if (r.code != 200) {
                messageText.setText(errorText(r));
                return;
            }
            try {
                JSONArray array = new JSONArray(r.body);
                typeIds.clear();
                typeNames.clear();
                for (int i = 0; i < array.length(); i++) {
                    JSONObject type = array.getJSONObject(i);
                    typeIds.add(type.getLong("id"));
                    typeNames.add(type.getString("nameEs"));
                }
                typeAdapter.notifyDataSetChanged();
            } catch (JSONException e) {
                messageText.setText("Respuesta inesperada del servidor");
            }
        });
    }

    private void loadHistory() {
        ApiClient.call("GET", "/symptoms", SessionStore.token(requireContext()), null, r -> {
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
                    JSONObject symptom = array.getJSONObject(i);
                    String when = OffsetDateTime.parse(symptom.getString("startedAt"))
                            .atZoneSameInstant(ZoneId.systemDefault())
                            .format(format);
                    String flag = symptom.getBoolean("redFlag") ? "⚠ " : "";
                    historyLines.add(flag + symptom.getString("nameEs")
                            + " · intensidad " + symptom.getInt("severity") + " · " + when);
                }
                if (historyLines.isEmpty()) {
                    historyLines.add("Aún no registras síntomas");
                }
                historyAdapter.notifyDataSetChanged();
            } catch (JSONException e) {
                messageText.setText("Respuesta inesperada del servidor");
            }
        });
    }

    private void saveSymptom() {
        if (typeIds.isEmpty()) {
            messageText.setText("Aún no cargan los síntomas");
            return;
        }
        long typeId = typeIds.get(typeSpinner.getSelectedItemPosition());

        // Hora elegida hoy; si queda en el futuro, se toma de ayer
        OffsetDateTime startedAt = OffsetDateTime.now()
                .withHour(hour).withMinute(minute).withSecond(0).withNano(0);
        if (startedAt.isAfter(OffsetDateTime.now())) {
            startedAt = startedAt.minusDays(1);
        }

        JSONObject body = new JSONObject();
        try {
            body.put("symptomTypeId", typeId);
            body.put("severity", (int) severitySlider.getValue());
            body.put("startedAt", startedAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        } catch (JSONException e) {
            messageText.setText("No se pudo preparar la solicitud");
            return;
        }

        saveButton.setEnabled(false);
        alertCard.setVisibility(View.GONE);
        messageText.setText("Guardando...");
        ApiClient.call("POST", "/symptoms", SessionStore.token(requireContext()), body, r -> {
            if (!isAdded()) {
                return;
            }
            saveButton.setEnabled(true);
            if (r.code == 201) {
                messageText.setText("Síntoma guardado ✓");
                try {
                    JSONObject result = new JSONObject(r.body);
                    // El servidor decide si es señal de alarma; la app solo lo muestra
                    if (result.optBoolean("redFlag", false)) {
                        alertText.setText("⚠ " + result.optString("warning"));
                        alertCard.setVisibility(View.VISIBLE);
                    }
                } catch (JSONException e) {
                    // el síntoma ya quedó guardado; solo faltó leer el aviso
                }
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
            return "Datos inválidos. Revisa el síntoma y la hora.";
        }
        return "Error inesperado (" + r.code + ")";
    }
}