package com.innodaredevil.dbbridge.cli;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * Minimal HTTP client for calling the DB Bridge migrations API from the CLI.
 * Credentials are read from environment variables to avoid leaking them in argv.
 */
final class MigrationApiHttp {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    private MigrationApiHttp() {
    }

    static String get(String baseUrl, String path) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
            .uri(URI.create(normalizeBase(baseUrl) + path))
            .timeout(Duration.ofSeconds(30))
            .GET();
        return send(withAuth(builder).build());
    }

    static String post(String baseUrl, String path, String jsonBody) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
            .uri(URI.create(normalizeBase(baseUrl) + path))
            .timeout(Duration.ofSeconds(30))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        return send(withAuth(builder).build());
    }

    private static HttpRequest.Builder withAuth(HttpRequest.Builder builder) {
        String user = System.getenv("DBBRIDGE_USERNAME");
        String pass = System.getenv("DBBRIDGE_PASSWORD");
        if (user != null && !user.isBlank() && pass != null && !pass.isEmpty()) {
            String token = Base64.getEncoder().encodeToString(
                (user + ":" + pass).getBytes(StandardCharsets.UTF_8));
            builder.header("Authorization", "Basic " + token);
        }
        return builder;
    }

    private static String normalizeBase(String baseUrl) {
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    private static String send(HttpRequest request) {
        try {
            HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new IllegalStateException(
                    "API request failed (" + response.statusCode() + "): "
                        + CliSecretRedactor.redact(response.body()));
            }
            return response.body();
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException(
                "API request failed: " + CliSecretRedactor.redact(error.getMessage()), error);
        }
    }
}
