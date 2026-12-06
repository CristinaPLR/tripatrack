package com.tripatrack.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PatternsFragment extends Fragment {

    private TextView summaryText;
    private TextView disclaimerText;
    private LinearLayout groupsContainer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_patterns, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        summaryText = view.findViewById(R.id.summaryText);
        disclaimerText = view.findViewById(R.id.disclaimerText);
        groupsContainer = view.findViewById(R.id.groupsContainer);

        summaryText.setText("Calculando...");
        ApiClient.call("GET", "/triggers", SessionStore.token(requireContext()), null, r -> {
            if (!isAdded()) {
                return;
            }
            if (r.code == 401) {
                ((MainActivity) requireActivity()).endSession();
                return;
            }
            if (r.code != 200) {
                summaryText.setText(r.code == -1 ? r.body : "Error inesperado (" + r.code + ")");
                return;
            }
            try {
                show(new JSONObject(r.body));
            } catch (JSONException e) {
                summaryText.setText("Respuesta inesperada del servidor");
            }
        });
    }

    private void show(JSONObject root) throws JSONException {
        int analyzed = root.getInt("mealsAnalyzed");
        int excluded = root.getInt("mealsExcludedUnclassified");
        int window = root.getInt("windowHours");
        int minMeals = root.getInt("minMeals");
        JSONArray groups = root.getJSONArray("groups");

        StringBuilder summary = new StringBuilder("Se analizaron " + analyzed + " comidas.");
        if (excluded > 0) {
            summary.append(" ").append(excluded)
                    .append(" no se analizaron porque tienen ingredientes aún sin clasificar.");
        }
        summary.append("\nUn síntoma cuenta como relacionado si empezó hasta ")
                .append(window).append(" horas después de comer.");
        if (groups.length() == 0) {
            summary.append("\n\nAún no hay datos para mostrar: registra tus comidas y tus síntomas.");
        }
        summaryText.setText(summary);
        disclaimerText.setText(root.optString("disclaimer"));

        groupsContainer.removeAllViews();
        for (int i = 0; i < groups.length(); i++) {
            addCard(groups.getJSONObject(i), minMeals);
        }
    }

    private void addCard(JSONObject g, int minMeals) throws JSONException {
        MaterialCardView card = (MaterialCardView) LayoutInflater.from(requireContext())
                .inflate(R.layout.item_pattern, groupsContainer, false);

        ((TextView) card.findViewById(R.id.nameText)).setText(friendlyName(g.getString("group")));

        TextView status = card.findViewById(R.id.statusText);
        if (g.getBoolean("possibleTrigger")) {
            status.setText("Posible disparador");
            card.setStrokeWidth((int) (3 * getResources().getDisplayMetrics().density));
        } else if (!g.getBoolean("enoughData")) {
            status.setText("Pocos datos todavía (se necesitan al menos " + minMeals
                    + " comidas con y sin este grupo)");
        } else {
            status.setText("Sin relación clara");
        }

        int withPct = (int) Math.round(g.getDouble("rateWithGroup") * 100);
        int withoutPct = (int) Math.round(g.getDouble("rateWithoutGroup") * 100);
        String detail = "Con este grupo: " + g.getInt("withGroupWithSymptom") + " de "
                + g.getInt("mealsWithGroup") + " comidas seguidas de síntoma (" + withPct + "%)\n"
                + "Sin este grupo: " + g.getInt("withoutGroupWithSymptom") + " de "
                + g.getInt("mealsWithoutGroup") + " (" + withoutPct + "%)";
        ((TextView) card.findViewById(R.id.detailText)).setText(detail);

        groupsContainer.addView(card);
    }

    private String friendlyName(String group) {
        switch (group) {
            case "Fructans":
                return "Fructanos (cebolla, ajo, trigo)";
            case "GOS":
                return "Galactooligosacáridos (lentejas, arvejas)";
            case "Lactose":
                return "Lactosa (leche)";
            case "Excess fructose":
                return "Exceso de fructosa";
            case "Polyols":
                return "Polioles (aguacate)";
            default:
                return group;
        }
    }
}