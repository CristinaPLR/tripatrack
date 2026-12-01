package com.tripatrack.api;

import io.javalin.http.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HistoryHandlers {
    public static void meals(Context ctx) throws Exception {
        Long userId = Main.authenticate(ctx);
        if (userId == null) {
            return;
        }

        List<Map<String, Object>> meals = new ArrayList<>();
        try (Connection connection = Database.connect();
             PreparedStatement statement = connection.prepareStatement(
                     "select m.id, m.eaten_at, m.notes, d.id as dish_id, d.name "
                             + "from meal_logs m join dishes d on d.id = m.dish_id "
                             + "where m.user_id = ? order by m.eaten_at desc limit 50")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> meal = new LinkedHashMap<>();
                    meal.put("id", result.getLong("id"));
                    meal.put("dishId", result.getLong("dish_id"));
                    meal.put("dishName", result.getString("name"));
                    meal.put("eatenAt", result.getObject("eaten_at", OffsetDateTime.class).toString());
                    meal.put("notes", result.getString("notes"));
                    meals.add(meal);
                }
            }
        }
        ctx.json(meals);
    }

    public static void symptoms(Context ctx) throws Exception {
        Long userId = Main.authenticate(ctx);
        if (userId == null) {
            return;
        }

        List<Map<String, Object>> symptoms = new ArrayList<>();
        try (Connection connection = Database.connect();
             PreparedStatement statement = connection.prepareStatement(
                     "select s.id, s.severity, s.started_at, s.notes, "
                             + "t.id as type_id, t.name_es, t.is_red_flag "
                             + "from symptom_logs s join symptom_types t on t.id = s.symptom_type_id "
                             + "where s.user_id = ? order by s.started_at desc limit 50")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> symptom = new LinkedHashMap<>();
                    symptom.put("id", result.getLong("id"));
                    symptom.put("symptomTypeId", result.getLong("type_id"));
                    symptom.put("nameEs", result.getString("name_es"));
                    symptom.put("severity", result.getInt("severity"));
                    symptom.put("startedAt", result.getObject("started_at", OffsetDateTime.class).toString());
                    symptom.put("redFlag", result.getBoolean("is_red_flag"));
                    symptom.put("notes", result.getString("notes"));
                    symptoms.add(symptom);
                }
            }
        }
        ctx.json(symptoms);
    }
}
