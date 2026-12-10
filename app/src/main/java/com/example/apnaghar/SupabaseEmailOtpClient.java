package com.example.apnaghar;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class SupabaseEmailOtpClient {
    interface ResultCallback { void onResult(boolean success, String message); }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private SupabaseEmailOtpClient() { }

    static void sendCode(String projectUrl, String publishableKey, String email, ResultCallback callback) {
        JSONObject body = new JSONObject();
        try {
            body.put("email", email);
            body.put("create_user", true);
        } catch (Exception ignored) { }
        post(projectUrl, publishableKey, "/auth/v1/otp", body, callback);
    }

    static void verifyCode(String projectUrl, String publishableKey, String email, String code,
                           ResultCallback callback) {
        JSONObject body = new JSONObject();
        try {
            body.put("email", email);
            body.put("token", code);
            body.put("type", "email");
        } catch (Exception ignored) { }
        post(projectUrl, publishableKey, "/auth/v1/verify", body, callback);
    }

    private static void post(String projectUrl, String publishableKey, String endpoint,
                             JSONObject body, ResultCallback callback) {
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            boolean success = false;
            String message = "";
            try {
                String baseUrl = projectUrl.replaceAll("/+$", "");
                connection = (HttpURLConnection) new URL(baseUrl + endpoint).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);
                connection.setRequestProperty("apikey", publishableKey);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Accept", "application/json");
                try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                        connection.getOutputStream(), StandardCharsets.UTF_8))) {
                    writer.write(body.toString());
                }

                int status = connection.getResponseCode();
                InputStream response = status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                String responseBody = readBody(response);
                success = status >= 200 && status < 300;
                if (!success) message = extractError(responseBody, status);
            } catch (Exception error) {
                message = "Could not reach email verification. Check the Supabase URL, key, and connection.";
            } finally {
                if (connection != null) connection.disconnect();
            }

            final boolean result = success;
            final String resultMessage = message;
            MAIN.post(() -> callback.onResult(result, resultMessage));
        });
    }

    private static String readBody(InputStream stream) throws Exception {
        if (stream == null) return "";
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) body.append(line);
        }
        return body.toString();
    }

    private static String extractError(String body, int status) {
        try {
            JSONObject json = new JSONObject(body);
            String[] fields = {"msg", "message", "error_description", "error"};
            for (String field : fields) {
                String value = json.optString(field, "");
                if (!value.trim().isEmpty()) return value;
            }
        } catch (Exception ignored) { }
        return "Email verification failed (HTTP " + status + "). Check Supabase Auth email settings.";
    }
}
