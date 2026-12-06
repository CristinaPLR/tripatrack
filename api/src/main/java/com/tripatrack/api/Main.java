package com.tripatrack.api;

import at.favre.lib.crypto.bcrypt.BCrypt;
import io.javalin.Javalin;
import io.javalin.http.Context;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

public class Main {
    private static final SecureRandom RANDOM = new SecureRandom();

    public static void main(String[] args) {
        Javalin.create(config -> {
            config.routes.get("/health", ctx -> ctx.result("ok"));

            config.routes.get("/symptom-types", ctx -> {
                List<Map<String, Object>> types = new ArrayList<>();
                try (Connection connection = Database.connect();
                     Statement statement = connection.createStatement();
                     ResultSet result = statement.executeQuery(
                             "select id, code, name_es, is_red_flag from symptom_types order by id")) {
                    while (result.next()) {
                        types.add(Map.of(
                                "id", result.getLong("id"),
                                "code", result.getString("code"),
                                "nameEs", result.getString("name_es"),
                                "isRedFlag", result.getBoolean("is_red_flag")));
                    }
                }
                ctx.json(types);
            });

            config.routes.post("/register", ctx -> {
                RegisterRequest request = ctx.bodyAsClass(RegisterRequest.class);
                String email = request.email() == null ? "" : request.email().trim().toLowerCase();
                String password = request.password() == null ? "" : request.password();

                if (!email.contains("@")) {
                    ctx.status(400).json(Map.of("error", "A valid email is required"));
                    return;
                }
                if (password.length() < 8 || password.length() > 72) {
                    ctx.status(400).json(Map.of("error", "Password must have between 8 and 72 characters"));
                    return;
                }

                String passwordHash = BCrypt.withDefaults().hashToString(12, password.toCharArray());

                try (Connection connection = Database.connect();
                     PreparedStatement statement = connection.prepareStatement(
                             "insert into users (email, password_hash) values (?, ?) returning id")) {
                    statement.setString(1, email);
                    statement.setString(2, passwordHash);
                    try (ResultSet result = statement.executeQuery()) {
                        result.next();
                        ctx.status(201).json(Map.of("id", result.getLong("id"), "email", email));
                    }
                } catch (SQLException e) {
                    if ("23505".equals(e.getSQLState())) {
                        ctx.status(409).json(Map.of("error", "That email is already registered"));
                    } else {
                        throw e;
                    }
                }
            });

            config.routes.post("/login", ctx -> {
                LoginRequest request = ctx.bodyAsClass(LoginRequest.class);
                String email = request.email() == null ? "" : request.email().trim().toLowerCase();
                String password = request.password() == null ? "" : request.password();

                try (Connection connection = Database.connect()) {
                    Long userId = null;
                    String storedHash = null;
                    try (PreparedStatement statement = connection.prepareStatement(
                            "select id, password_hash from users where email = ?")) {
                        statement.setString(1, email);
                        try (ResultSet result = statement.executeQuery()) {
                            if (result.next()) {
                                userId = result.getLong("id");
                                storedHash = result.getString("password_hash");
                            }
                        }
                    }

                    boolean valid = storedHash != null
                            && password.length() <= 72
                            && BCrypt.verifyer().verify(password.toCharArray(), storedHash).verified;
                    if (!valid) {
                        ctx.status(401).json(Map.of("error", "Invalid email or password"));
                        return;
                    }

                    String token = generateToken();
                    try (PreparedStatement statement = connection.prepareStatement(
                            "insert into sessions (token, user_id, expires_at) "
                                    + "values (?, ?, now() + interval '7 days')")) {
                        statement.setString(1, token);
                        statement.setLong(2, userId);
                        statement.executeUpdate();
                    }
                    ctx.json(Map.of("token", token, "userId", userId));
                }
            });

            config.routes.get("/me", ctx -> {
                Long userId = authenticate(ctx);
                if (userId == null) {
                    return;
                }
                try (Connection connection = Database.connect();
                     PreparedStatement statement = connection.prepareStatement(
                             "select id, email from users where id = ?")) {
                    statement.setLong(1, userId);
                    try (ResultSet result = statement.executeQuery()) {
                        result.next();
                        ctx.json(Map.of("id", result.getLong("id"), "email", result.getString("email")));
                    }
                }
            });
            config.routes.get("/dishes", DishHandlers::list);
            config.routes.post("/meals", MealHandlers::create);
            config.routes.post("/symptoms", SymptomHandlers::create);
            config.routes.get("/meals", HistoryHandlers::meals);
            config.routes.get("/symptoms", HistoryHandlers::symptoms);
            config.routes.get("/triggers", TriggerHandlers::list);
            config.routes.get("/ingredients", IngredientHandlers::list);
            config.routes.get("/dishes/{id}/ingredients", IngredientHandlers::forDish);
            config.routes.get("/admin/ingredients", AdminHandlers::listIngredients);
            config.routes.put("/admin/ingredients/{id}", AdminHandlers::updateIngredient);
        }).start(7070);
    }

    private static String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static Long authenticate(Context ctx) throws SQLException {
        String header = ctx.header("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            ctx.status(401).json(Map.of("error", "Missing token"));
            return null;
        }
        String token = header.substring("Bearer ".length()).trim();

        try (Connection connection = Database.connect();
             PreparedStatement statement = connection.prepareStatement(
                     "select user_id from sessions where token = ? and expires_at > now()")) {
            statement.setString(1, token);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return result.getLong("user_id");
                }
            }
        }
        ctx.status(401).json(Map.of("error", "Invalid or expired token"));
        return null;
    }
}