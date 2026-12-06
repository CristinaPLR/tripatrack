package com.tripatrack.app;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ApiClient {

    // 10.0.2.2 es "tu computador" visto desde el emulador
    private static final String BASE_URL = "http://10.0.2.2:7070";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static class Response {
        public final int code;     // -1 significa que no hubo conexión; en ese caso body es el mensaje
        public final String body;

        Response(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    public interface Callback {
        void onResult(Response response);
    }

    public static void call(String method, String path, String token, JSONObject body, Callback callback) {
        EXECUTOR.execute(() -> {
            Response response;
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL(BASE_URL + path).openConnection();
                connection.setRequestMethod(method);
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);
                connection.setRequestProperty("Accept", "application/json");
                if (token != null) {
                    connection.setRequestProperty("Authorization", "Bearer " + token);
                }
                if (body != null) {
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json");
                    try (OutputStream out = connection.getOutputStream()) {
                        out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                    }
                }
                int code = connection.getResponseCode();
                InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
                response = new Response(code, readAll(stream));
                connection.disconnect();
            } catch (Exception e) {
                response = new Response(-1, "No se pudo conectar con el servidor. ¿Está corriendo la API?");
            }
            Response finalResponse = response;
            MAIN.post(() -> callback.onResult(finalResponse));
        });
    }

    private static String readAll(InputStream stream) throws Exception {
        if (stream == null) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                text.append(line);
            }
        }
        return text.toString();
    }
}