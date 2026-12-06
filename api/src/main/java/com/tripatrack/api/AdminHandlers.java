package com.tripatrack.api;

import io.javalin.http.Context;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AdminHandlers {

    public record IngredientUpdate(Boolean classified, String servingNote, String source, List<String> groups) {
    }

    // Compara la clave del header con ADMIN_KEY (en tiempo constante)
    private static boolean authorize(Context ctx) {
        String expected = System.getenv("ADMIN_KEY");
        String given = ctx.header("X-Admin-Key");
        if (expected == null || expected.isBlank() || given == null
                || !MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                given.getBytes(StandardCharsets.UTF_8))) {
            ctx.status(401).json(Map.of("error", "Invalid admin key"));
            return false;
        }
        return true;
    }

    public static void listIngredients(Context ctx) throws Exception {
        if (!authorize(ctx)) {
            return;
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection connection = Database.connect();
             PreparedStatement statement = connection.prepareStatement(
                     "select i.id, i.name, i.is_classified, i.serving_note, i.source, "
                             + "coalesce(string_agg(g.name, ',' order by g.name), '') as groups "
                             + "from ingredients i "
                             + "left join ingredient_groups ig on ig.ingredient_id = i.id "
                             + "left join fodmap_groups g on g.id = ig.group_id "
                             + "group by i.id order by i.name");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                String groupText = result.getString("groups");
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", result.getLong("id"));
                row.put("name", result.getString("name"));
                row.put("classified", result.getBoolean("is_classified"));
                row.put("servingNote", result.getString("serving_note"));
                row.put("source", result.getString("source"));
                row.put("groups", groupText.isEmpty() ? List.of() : List.of(groupText.split(",")));
                rows.add(row);
            }
        }
        ctx.json(rows);
    }

    public static void updateIngredient(Context ctx) throws Exception {
        if (!authorize(ctx)) {
            return;
        }

        long id;
        try {
            id = Long.parseLong(ctx.pathParam("id"));
        } catch (NumberFormatException e) {
            ctx.status(400).json(Map.of("error", "id must be a number"));
            return;
        }

        IngredientUpdate body = ctx.bodyAsClass(IngredientUpdate.class);
        if (body.classified() == null) {
            ctx.status(400).json(Map.of("error", "classified is required"));
            return;
        }
        if (body.classified() && (body.source() == null || body.source().isBlank())) {
            ctx.status(400).json(Map.of("error", "source is required when classified is true"));
            return;
        }
        List<String> groups = body.groups() == null ? List.of() : body.groups();

        try (Connection connection = Database.connect()) {
            connection.setAutoCommit(false);
            try {
                int updated;
                try (PreparedStatement statement = connection.prepareStatement(
                        "update ingredients set is_classified = ?, serving_note = ?, source = ? where id = ?")) {
                    statement.setBoolean(1, body.classified());
                    statement.setString(2, body.servingNote());
                    statement.setString(3, body.source());
                    statement.setLong(4, id);
                    updated = statement.executeUpdate();
                }
                if (updated == 0) {
                    connection.rollback();
                    ctx.status(404).json(Map.of("error", "Ingredient not found"));
                    return;
                }

                try (PreparedStatement statement = connection.prepareStatement(
                        "delete from ingredient_groups where ingredient_id = ?")) {
                    statement.setLong(1, id);
                    statement.executeUpdate();
                }

                for (String group : groups) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "insert into ingredient_groups (ingredient_id, group_id) "
                                    + "select ?, id from fodmap_groups where name = ?")) {
                        statement.setLong(1, id);
                        statement.setString(2, group);
                        if (statement.executeUpdate() == 0) {
                            connection.rollback();
                            ctx.status(400).json(Map.of("error", "Unknown FODMAP group: " + group));
                            return;
                        }
                    }
                }

                connection.commit();
                ctx.json(Map.of("updated", id));
            } catch (Exception e) {
                connection.rollback();
                throw e;
            }
        }
    }
}