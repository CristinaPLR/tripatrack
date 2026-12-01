package com.tripatrack.api;

import io.javalin.http.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

public class SymptomHandlers {
    public static void create(Context ctx) throws Exception {
        Long userId = Main.authenticate(ctx);
        if (userId == null) {
            return;
        }

        SymptomRequest request = ctx.bodyAsClass(SymptomRequest.class);
        if (request.symptomTypeId() == null) {
            ctx.status(400).json(Map.of("error", "symptomTypeId is required"));
            return;
        }
        if (request.severity() == null || request.severity() < 1 || request.severity() > 5) {
            ctx.status(400).json(Map.of("error", "severity must be between 1 and 5"));
            return;
        }

        OffsetDateTime startedAt;
        try {
            startedAt = request.startedAt() == null
                    ? OffsetDateTime.now()
                    : OffsetDateTime.parse(request.startedAt());
        } catch (DateTimeParseException e) {
            ctx.status(400).json(Map.of("error", "startedAt must look like 2026-12-01T10:00:00-05:00"));
            return;
        }
        if (startedAt.isAfter(OffsetDateTime.now().plusMinutes(5))) {
            ctx.status(400).json(Map.of("error", "startedAt cannot be in the future"));
            return;
        }

        try (Connection connection = Database.connect()) {
            boolean redFlag;
            try (PreparedStatement lookup = connection.prepareStatement(
                    "select is_red_flag from symptom_types where id = ?")) {
                lookup.setLong(1, request.symptomTypeId());
                try (ResultSet result = lookup.executeQuery()) {
                    if (!result.next()) {
                        ctx.status(400).json(Map.of("error", "That symptom type does not exist"));
                        return;
                    }
                    redFlag = result.getBoolean("is_red_flag");
                }
            }

            long id;
            try (PreparedStatement insert = connection.prepareStatement(
                    "insert into symptom_logs (user_id, symptom_type_id, severity, started_at, notes) "
                            + "values (?, ?, ?, ?, ?) returning id")) {
                insert.setLong(1, userId);
                insert.setLong(2, request.symptomTypeId());
                insert.setInt(3, request.severity());
                insert.setObject(4, startedAt);
                insert.setString(5, request.notes());
                try (ResultSet result = insert.executeQuery()) {
                    result.next();
                    id = result.getLong("id");
                }
            }

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("id", id);
            response.put("redFlag", redFlag);
            if (redFlag) {
                response.put("warning",
                        "Este síntoma puede ser una señal de alarma. Consulta a un médico lo antes posible.");
            }
            ctx.status(201).json(response);
        }
    }
}
