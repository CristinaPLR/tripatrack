package com.tripatrack.api;

import io.javalin.http.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class IngredientHandlers {

    // Todos los ingredientes (para poder agregar uno extra a una comida)
    public static void list(Context ctx) throws Exception {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection connection = Database.connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("select id, name from ingredients order by name")) {
            while (result.next()) {
                rows.add(Map.of("id", result.getLong("id"), "name", result.getString("name")));
            }
        }
        ctx.json(rows);
    }

    // Los ingredientes estándar de un plato
    public static void forDish(Context ctx) throws Exception {
        long dishId;
        try {
            dishId = Long.parseLong(ctx.pathParam("id"));
        } catch (NumberFormatException e) {
            ctx.status(400).json(Map.of("error", "id must be a number"));
            return;
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection connection = Database.connect();
             PreparedStatement statement = connection.prepareStatement(
                     "select i.id, i.name from dish_ingredients di "
                             + "join ingredients i on i.id = di.ingredient_id "
                             + "where di.dish_id = ? order by i.name")) {
            statement.setLong(1, dishId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    rows.add(Map.of("id", result.getLong("id"), "name", result.getString("name")));
                }
            }
        }
        ctx.json(rows);
    }
}