package com.tripatrack.app;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MealsFragment extends Fragment {

    private final List<Long> dishIds = new ArrayList<>();
    private final List<String> dishNames = new ArrayList<>();
    private final List<Long> allIngredientIds = new ArrayList<>();
    private final List<String> allIngredientNames = new ArrayList<>();
    // ingrediente -> su casilla (mantiene el orden en que se agregaron)
    private final Map<Long, CheckBox> boxes = new LinkedHashMap<>();

    private Spinner dishSpinner;
    private Spinner extraSpinner;
    private LinearLayout ingredientsContainer;
    private LinearLayout historyContainer;
    private Button timeButton;
    private Button saveButton;
    private Button addExtraButton;
    private TextView messageText;
    private ArrayAdapter<String> dishAdapter;
    private ArrayAdapter<String> extraAdapter;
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
        extraSpinner = view.findViewById(R.id.extraSpinner);
        ingredientsContainer = view.findViewById(R.id.ingredientsContainer);
        historyContainer = view.findViewById(R.id.historyContainer);
        timeButton = view.findViewById(R.id.timeButton);
        saveButton = view.findViewById(R.id.saveButton);
        addExtraButton = view.findViewById(R.id.addExtraButton);
        messageText = view.findViewById(R.id.messageText);

        dishAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, dishNames);
        dishAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        dishSpinner.setAdapter(dishAdapter);

        extraAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, allIngredientNames);
        extraAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        extraSpinner.setAdapter(extraAdapter);

        // Al cambiar de plato, se cargan sus ingredientes estándar
        dishSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                loadDishIngredients();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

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
        addExtraButton.setOnClickListener(v -> addExtra());
        saveButton.setOnClickListener(v -> saveMeal());

        loadDishes();
        loadAllIngredients();
        loadHistory();
    }

    private void updateTimeButton() {
        timeButton.setText(String.format(Locale.US, "Hora: %02d:%02d", hour, minute));
    }

    private long selectedDishId() {
        int position = dishSpinner.getSelectedItemPosition();
        return position < 0 || position >= dishIds.size() ? -1 : dishIds.get(position);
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
                loadDishIngredients();
            } catch (JSONException e) {
                messageText.setText("Respuesta inesperada del servidor");
            }
        });
    }

    private void loadAllIngredients() {
        ApiClient.call("GET", "/ingredients", null, null, r -> {
            if (!isAdded() || r.code != 200) {
                return;
            }
            try {
                JSONArray array = new JSONArray(r.body);
                allIngredientIds.clear();
                allIngredientNames.clear();
                for (int i = 0; i < array.length(); i++) {
                    JSONObject ingredient = array.getJSONObject(i);
                    allIngredientIds.add(ingredient.getLong("id"));
                    allIngredientNames.add(ingredient.getString("name"));
                }
                extraAdapter.notifyDataSetChanged();
            } catch (JSONException e) {
                messageText.setText("Respuesta inesperada del servidor");
            }
        });
    }

    private void loadDishIngredients() {
        long dishId = selectedDishId();
        if (dishId < 0) {
            return;
        }
        ApiClient.call("GET", "/dishes/" + dishId + "/ingredients", null, null, r -> {
            if (!isAdded()) {
                return;
            }
            // Si ya elegiste otro plato mientras tanto, esta respuesta quedó vieja
            if (selectedDishId() != dishId) {
                return;
            }
            if (r.code != 200) {
                messageText.setText(errorText(r));
                return;
            }
            try {
                JSONArray array = new JSONArray(r.body);
                ingredientsContainer.removeAllViews();
                boxes.clear();
                for (int i = 0; i < array.length(); i++) {
                    JSONObject ingredient = array.getJSONObject(i);
                    addIngredientBox(ingredient.getLong("id"), ingredient.getString("name"));
                }
            } catch (JSONException e) {
                messageText.setText("Respuesta inesperada del servidor");
            }
        });
    }

    // Devuelve false si ese ingrediente ya estaba en la lista
    private boolean addIngredientBox(long id, String label) {
        if (boxes.containsKey(id)) {
            return false;
        }
        CheckBox box = new CheckBox(requireContext());
        box.setText(label);
        box.setChecked(true);
        ingredientsContainer.addView(box);
        boxes.put(id, box);
        return true;
    }

    private void addExtra() {
        int position = extraSpinner.getSelectedItemPosition();
        if (position < 0 || position >= allIngredientIds.size()) {
            return;
        }
        boolean added = addIngredientBox(allIngredientIds.get(position),
                allIngredientNames.get(position) + " (agregado)");
        messageText.setText(added ? "" : "Ese ingrediente ya está en la lista");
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
                historyContainer.removeAllViews();
                DateTimeFormatter format = DateTimeFormatter.ofPattern("d MMM HH:mm",
                        Locale.forLanguageTag("es"));
                int shown = Math.min(array.length(), 10);
                for (int i = 0; i < shown; i++) {
                    JSONObject meal = array.getJSONObject(i);
                    String when = OffsetDateTime.parse(meal.getString("eatenAt"))
                            .atZoneSameInstant(ZoneId.systemDefault())
                            .format(format);
                    addHistoryLine(meal.getString("dishName") + " · " + when);
                }
                if (shown == 0) {
                    addHistoryLine("Aún no registras comidas");
                }
            } catch (JSONException e) {
                messageText.setText("Respuesta inesperada del servidor");
            }
        });
    }

    private void addHistoryLine(String text) {
        TextView line = new TextView(requireContext());
        line.setText(text);
        line.setTextSize(15);
        int padding = (int) (8 * getResources().getDisplayMetrics().density);
        line.setPadding(0, padding, 0, padding);
        historyContainer.addView(line);
    }

    private void saveMeal() {
        long dishId = selectedDishId();
        if (dishId < 0) {
            messageText.setText("Aún no cargan los platos");
            return;
        }

        JSONArray ingredientIds = new JSONArray();
        for (Map.Entry<Long, CheckBox> entry : boxes.entrySet()) {
            if (entry.getValue().isChecked()) {
                ingredientIds.put(entry.getKey());
            }
        }
        if (ingredientIds.length() == 0) {
            messageText.setText("Marca al menos un ingrediente");
            return;
        }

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
            body.put("ingredientIds", ingredientIds);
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
                loadDishIngredients(); // vuelve a la lista estándar del plato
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
            return "Datos inválidos. Revisa el plato, los ingredientes y la hora.";
        }
        return "Error inesperado (" + r.code + ")";
    }
}