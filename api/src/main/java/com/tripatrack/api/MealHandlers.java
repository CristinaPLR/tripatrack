package com.tripatrack.api;

import io.javalin.http.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public class MealHandlers {
    public static void create(Context ctx) throws Exception {
        Long userId = Main.authenticate(ctx);
        if (userId == null) {
            return;
        }

        MealRequest request = ctx.bodyAsClass(MealRequest.class);
        if (request.dishId() == null) {
            ctx.status(400).json(Map.of("error", "dishId is required"));
            return;
        }

        OffsetDateTime eatenAt;
        try {
            eatenAt = request.eatenAt() == null
                    ? OffsetDateTime.now()
                    : OffsetDateTime.parse(request.eatenAt());
        } catch (DateTimeParseException e) {
            ctx.status(400).json(Map.of("error", "eatenAt must look like 2026-12-01T09:00:00-05:00"));
            return;
        }
        if (eatenAt.isAfter(OffsetDateTime.now().plusMinutes(5))) {
            ctx.status(400).json(Map.of("error", "eatenAt cannot be in the future"));
            return;
        }

        // Si viene una lista de ingredientes, no puede estar vacía ni traer nulos
        Set<Long> ingredientIds = null;
        if (request.ingredientIds() != null) {
            ingredientIds = new LinkedHashSet<>(request.ingredientIds());
            if (ingredientIds.isEmpty() || ingredientIds.contains(null)) {
                ctx.status(400).json(Map.of("error", "A meal needs at least one valid ingredient"));
                return;
            }
        }

        try (Connection connection = Database.connect()) {
            connection.setAutoCommit(false);
            try {
                long mealId;
                try (PreparedStatement statement = connection.prepareStatement(
                        "insert into meal_logs (user_id, dish_id, eaten_at, notes) "
                                + "values (?, ?, ?, ?) returning id")) {
                    statement.setLong(1, userId);
                    statement.setLong(2, request.dishId());
                    statement.setObject(3, eatenAt);
                    statement.setString(4, request.notes());
                    try (ResultSet result = statement.executeQuery()) {
                        result.next();
                        mealId = result.getLong("id");
                    }
                }

                if (ingredientIds == null) {
                    // Sin lista: se usan los ingredientes estándar del plato
                    try (PreparedStatement statement = connection.prepareStatement(
                            "insert into meal_ingredients (meal_id, ingredient_id) "
                                    + "select ?, ingredient_id from dish_ingredients where dish_id = ?")) {
                        statement.setLong(1, mealId);
                        statement.setLong(2, request.dishId());
                        statement.executeUpdate();
                    }
                } else {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "insert into meal_ingredients (meal_id, ingredient_id) values (?, ?)")) {
                        for (Long ingredientId : ingredientIds) {
                            statement.setLong(1, mealId);
                            statement.setLong(2, ingredientId);
                            statement.executeUpdate();
                        }
                    }
                }

                connection.commit();
                ctx.status(201).json(Map.of("id", mealId));
            } catch (SQLException e) {
                connection.rollback();
                if ("23503".equals(e.getSQLState())) {
                    ctx.status(400).json(Map.of("error", "That dish or ingredient does not exist"));
                } else {
                    throw e;
                }
            }
        }
    }
}