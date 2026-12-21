package com.innodaredevil.dbbridge.engine.connector.couchdb;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

final class CouchDbHttp {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final HttpClient client;
    private final CouchDbConfig.Settings settings;

    CouchDbHttp(HttpClient client, CouchDbConfig.Settings settings) {
        this.client = client;
        this.settings = settings;
    }

    JsonNode getJson(String pathAndQuery, String context) {
        HttpRequest.Builder builder = baseRequest(pathAndQuery).GET();
        return sendForJson(builder.build(), context);
    }

    JsonNode postJson(String pathAndQuery, Object body, String context) {
        try {
            byte[] payload = MAPPER.writeValueAsBytes(body);
            HttpRequest.Builder builder = baseRequest(pathAndQuery)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(payload));
            return sendForJson(builder.build(), context);
        } catch (IOException error) {
            throw CouchDbErrors.dataError(
                "COUCHDB_SERIALIZATION", "Failed to encode CouchDB request body");
        }
    }

    private HttpRequest.Builder baseRequest(String pathAndQuery) {
        URI uri = URI.create(settings.baseUri().toString() + pathAndQuery);
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
            .timeout(settings.timeout())
            .header("Accept", "application/json");
        if (settings.authHeader() != null) {
            builder.header("Authorization", settings.authHeader());
        }
        return builder;
    }

    private JsonNode sendForJson(HttpRequest request, String context) {
        try {
            HttpResponse<byte[]> response = client.send(
                request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw CouchDbErrors.fromStatus(response.statusCode(), context);
            }
            return MAPPER.readTree(response.body());
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) {
            throw CouchDbErrors.dataError(
                "COUCHDB_INVALID_JSON", "CouchDB returned invalid JSON during " + context);
        } catch (IOException | InterruptedException | RuntimeException error) {
            throw CouchDbErrors.translate(error, context);
        }
    }

    static String encodePathSegment(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8)
            .replace("+", "%20");
    }

    static String encodeQueryValue(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    static ObjectMapper mapper() {
        return MAPPER;
    }
}
