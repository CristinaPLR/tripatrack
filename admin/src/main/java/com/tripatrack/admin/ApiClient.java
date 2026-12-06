package com.tripatrack.admin;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ApiClient {

    public record Ingredient(long id, String name, boolean classified,
                             String servingNote, String source, List<String> groups) {
    }

    private static final String BASE_URL = "http://localhost:7070";

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String adminKey;

    public ApiClient(String adminKey) {
        this.adminKey = adminKey;
    }

    public List<Ingredient> listIngredients() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + "/admin/ingredients"))
                .header("X-Admin-Key", adminKey)
                .GET()
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 401) {
            throw new IllegalStateException("Clave de administrador incorrecta");
        }
        if (response.statusCode() != 200) {
            throw new IllegalStateException("La API respondió " + response.statusCode());
        }
        return mapper.readValue(response.body(), new TypeReference<List<Ingredient>>() {
        });
    }

    public void updateIngredient(long id, boolean classified, String servingNote,
                                 String source, List<String> groups) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("classified", classified);
        body.put("servingNote", servingNote);
        body.put("source", source);
        body.put("groups", groups);

        HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + "/admin/ingredients/" + id))
                .header("X-Admin-Key", adminKey)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 401) {
            throw new IllegalStateException("Clave de administrador incorrecta");
        }
        if (response.statusCode() != 200) {
            // La API manda {"error": "..."}: mostramos ese mensaje tal cual
            String message = mapper.readTree(response.body()).path("error").asText("Error " + response.statusCode());
            throw new IllegalStateException(message);
        }
    }
}