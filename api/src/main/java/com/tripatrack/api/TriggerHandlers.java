package com.tripatrack.api;

import io.javalin.http.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class TriggerHandlers {
    public static void list(Context ctx) throws Exception {
        Long userId = Main.authenticate(ctx);
        if (userId == null) {
            return;
        }

        int windowHours;
        int minMeals;
        try {
            String window = ctx.queryParam("windowHours");
            String minimum = ctx.queryParam("minMeals");
            windowHours = window == null ? 6 : Integer.parseInt(window);
            minMeals = minimum == null ? 3 : Integer.parseInt(minimum);
        } catch (NumberFormatException e) {
            ctx.status(400).json(Map.of("error", "windowHours and minMeals must be whole numbers"));
            return;
        }
        if (windowHours < 1 || windowHours > 24 || minMeals < 1) {
            ctx.status(400).json(Map.of("error", "windowHours must be 1-24 and minMeals at least 1"));
            return;
        }

        List<OffsetDateTime> symptomTimes = new ArrayList<>();
        Map<Long, OffsetDateTime> meals = new LinkedHashMap<>();
        Set<Long> unclassifiedMeals = new HashSet<>();
        Map<Long, Set<String>> groupsByMeal = new HashMap<>();

        try (Connection connection = Database.connect()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "select started_at from symptom_logs where user_id = ?")) {
                statement.setLong(1, userId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        symptomTimes.add(result.getObject("started_at", OffsetDateTime.class));
                    }
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "select id, eaten_at from meal_logs where user_id = ?")) {
                statement.setLong(1, userId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        meals.put(result.getLong("id"), result.getObject("eaten_at", OffsetDateTime.class));
                    }
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "select distinct m.id from meal_logs m "
                            + "join dish_ingredients di on di.dish_id = m.dish_id "
                            + "join ingredients i on i.id = di.ingredient_id "
                            + "where m.user_id = ? and i.is_classified = false")) {
                statement.setLong(1, userId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        unclassifiedMeals.add(result.getLong("id"));
                    }
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "select distinct m.id as meal_id, g.name from meal_logs m "
                            + "join dish_ingredients di on di.dish_id = m.dish_id "
                            + "join ingredient_groups ig on ig.ingredient_id = di.ingredient_id "
                            + "join fodmap_groups g on g.id = ig.group_id "
                            + "where m.user_id = ?")) {
                statement.setLong(1, userId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        groupsByMeal.computeIfAbsent(result.getLong("meal_id"), k -> new HashSet<>())
                                .add(result.getString("name"));
                    }
                }
            }
        }

        Set<Long> analyzed = new LinkedHashSet<>(meals.keySet());
        analyzed.removeAll(unclassifiedMeals);

        Set<Long> mealsWithSymptom = new HashSet<>();
        for (Long mealId : analyzed) {
            OffsetDateTime eatenAt = meals.get(mealId);
            OffsetDateTime limit = eatenAt.plusHours(windowHours);
            for (OffsetDateTime symptomTime : symptomTimes) {
                if (!symptomTime.isBefore(eatenAt) && !symptomTime.isAfter(limit)) {
                    mealsWithSymptom.add(mealId);
                    break;
                }
            }
        }

        Set<String> allGroups = new TreeSet<>();
        for (Long mealId : analyzed) {
            allGroups.addAll(groupsByMeal.getOrDefault(mealId, Set.of()));
        }

        List<Map<String, Object>> groups = new ArrayList<>();
        for (String group : allGroups) {
            int withGroup = 0;
            int withGroupSymptom = 0;
            int withoutGroup = 0;
            int withoutGroupSymptom = 0;
            for (Long mealId : analyzed) {
                boolean hasGroup = groupsByMeal.getOrDefault(mealId, Set.of()).contains(group);
                boolean hasSymptom = mealsWithSymptom.contains(mealId);
                if (hasGroup) {
                    withGroup++;
                    if (hasSymptom) {
                        withGroupSymptom++;
                    }
                } else {
                    withoutGroup++;
                    if (hasSymptom) {
                        withoutGroupSymptom++;
                    }
                }
            }

            double rateWith = withGroup == 0 ? 0 : (double) withGroupSymptom / withGroup;
            double rateWithout = withoutGroup == 0 ? 0 : (double) withoutGroupSymptom / withoutGroup;
            boolean enoughData = withGroup >= minMeals && withoutGroup >= minMeals;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("group", group);
            row.put("mealsWithGroup", withGroup);
            row.put("withGroupWithSymptom", withGroupSymptom);
            row.put("rateWithGroup", Math.round(rateWith * 100.0) / 100.0);
            row.put("mealsWithoutGroup", withoutGroup);
            row.put("withoutGroupWithSymptom", withoutGroupSymptom);
            row.put("rateWithoutGroup", Math.round(rateWithout * 100.0) / 100.0);
            row.put("enoughData", enoughData);
            row.put("possibleTrigger", enoughData && rateWith > rateWithout);
            groups.add(row);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("windowHours", windowHours);
        response.put("minMeals", minMeals);
        response.put("mealsAnalyzed", analyzed.size());
        response.put("mealsExcludedUnclassified", unclassifiedMeals.size());
        response.put("groups", groups);
        response.put("disclaimer",
                "Estos resultados son asociaciones, no un diagnóstico. Confírmalos con un profesional de la salud.");
        ctx.json(response);
    }
}