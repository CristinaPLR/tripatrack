package com.tripatrack.api;

import io.javalin.http.Context;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DishHandlers {
    public static void list(Context ctx) throws Exception {
        List<Map<String, Object>> dishes = new ArrayList<>();
        try (Connection connection = Database.connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("select id, name from dishes order by name")) {
            while (result.next()) {
                dishes.add(Map.of("id", result.getLong("id"), "name", result.getString("name")));
            }
        }
        ctx.json(dishes);
    }
}