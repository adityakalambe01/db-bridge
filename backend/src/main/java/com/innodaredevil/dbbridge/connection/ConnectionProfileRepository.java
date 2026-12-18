package com.innodaredevil.dbbridge.connection;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ConnectionProfileRepository {
    private final JdbcTemplate jdbc;

    public ConnectionProfileRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ConnectionDtos.Response create(
        String owner,
        String name,
        String connectorId,
        Map<String, String> options,
        String secretReference,
        int timeoutSeconds
    ) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        jdbc.update("""
            INSERT INTO connection_profiles
              (id, owner_name, display_name, connector_id, options_json,
               secret_reference, timeout_seconds, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            id, owner, name, connectorId, json(options),
            secretReference, timeoutSeconds, Timestamp.from(now), Timestamp.from(now));
        return new ConnectionDtos.Response(
            id.toString(), name, connectorId, options, secretReference,
            timeoutSeconds, now, now);
    }

    public List<ConnectionDtos.Response> list(String owner) {
        return jdbc.query("""
            SELECT id, display_name, connector_id, options_json, secret_reference,
                   timeout_seconds, created_at, updated_at
            FROM connection_profiles WHERE owner_name = ? ORDER BY display_name""",
            (row, index) -> mapResponse(row), owner);
    }

    public ConnectionDtos.Response find(String owner, UUID id) {
        List<ConnectionDtos.Response> rows = jdbc.query("""
            SELECT id, display_name, connector_id, options_json, secret_reference,
                   timeout_seconds, created_at, updated_at
            FROM connection_profiles WHERE id = ? AND owner_name = ?""",
            (row, index) -> mapResponse(row), id, owner);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public boolean delete(String owner, UUID id) {
        return jdbc.update(
            "DELETE FROM connection_profiles WHERE id = ? AND owner_name = ?",
            id, owner) == 1;
    }

    public ConnectionDtos.Response update(
        String owner,
        UUID id,
        String name,
        String connectorId,
        Map<String, String> options,
        String secretReference,
        int timeoutSeconds
    ) {
        Instant now = Instant.now();
        int updated = jdbc.update("""
            UPDATE connection_profiles
            SET display_name = ?, connector_id = ?, options_json = ?,
                secret_reference = ?, timeout_seconds = ?, updated_at = ?
            WHERE id = ? AND owner_name = ?""",
            name, connectorId, json(options), secretReference,
            timeoutSeconds, Timestamp.from(now), id, owner);
        if (updated != 1) return null;
        ConnectionDtos.Response existing = find(owner, id);
        return existing == null ? null : new ConnectionDtos.Response(
            existing.id(), name, connectorId, options, secretReference,
            timeoutSeconds, existing.createdAt(), now);
    }

    private ConnectionDtos.Response mapResponse(java.sql.ResultSet row)
        throws java.sql.SQLException {
        Map<String, String> options = readOptions(row.getString("options_json"));
        Instant created = row.getTimestamp("created_at").toInstant();
        Instant updated = row.getTimestamp("updated_at").toInstant();
        return new ConnectionDtos.Response(
            row.getObject("id").toString(), row.getString("display_name"),
            row.getString("connector_id"), options,
            row.getString("secret_reference"),
            row.getInt("timeout_seconds"), created, updated);
    }

    private String json(Map<String, String> options) {
        var result = new StringBuilder("{");
        boolean first = true;
        for (var entry : options.entrySet()) {
            if (!first) result.append(',');
            first = false;
            result.append('"').append(escape(entry.getKey()))
                .append("\":\"").append(escape(entry.getValue())).append('"');
        }
        return result.append('}').toString();
    }

    private Map<String, String> readOptions(String json) {
        var result = new java.util.LinkedHashMap<String, String>();
        if (json == null) return result;
        String body = json.trim();
        if (body.length() < 2) return result;
        int position = 1;
        while (position < body.length() - 1) {
            if (body.charAt(position) == '"') {
                position++;
                String key = readJsonString(body, position);
                position = skipToColon(body, position);
                if (position >= body.length()) break;
                position++;
                while (position < body.length()
                    && Character.isWhitespace(body.charAt(position))) position++;
                if (position >= body.length() || body.charAt(position) != '"') break;
                position++;
                String value = readJsonString(body, position);
                result.put(key, value);
                position = body.indexOf(',', position);
                if (position < 0) break;
                position++;
            } else {
                position++;
            }
        }
        return result;
    }

    private int skipToColon(String body, int position) {
        while (position < body.length() && body.charAt(position) != ':') {
            position++;
        }
        return position;
    }

    private String readJsonString(String body, int position) {
        StringBuilder value = new StringBuilder();
        while (position < body.length()) {
            char character = body.charAt(position++);
            if (character == '"') break;
            if (character == '\\' && position < body.length()) {
                char escaped = body.charAt(position++);
                switch (escaped) {
                    case 'b' -> value.append('\b');
                    case 'f' -> value.append('\f');
                    case 'n' -> value.append('\n');
                    case 'r' -> value.append('\r');
                    case 't' -> value.append('\t');
                    case 'u' -> {
                        if (position + 4 <= body.length()) {
                            value.append((char) Integer.parseInt(
                                body.substring(position, position + 4), 16));
                            position += 4;
                        }
                    }
                    default -> value.append(escaped);
                }
            } else {
                value.append(character);
            }
        }
        return value.toString();
    }

    private String escape(String value) {
        if (value == null) return "";
        StringBuilder escaped = new StringBuilder();
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '\\' -> escaped.append("\\\\");
                case '"' -> escaped.append("\\\"");
                case '\b' -> escaped.append("\\b");
                case '\f' -> escaped.append("\\f");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (character < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                }
            }
        }
        return escaped.toString();
    }

    private String unescape(String value) {
        return value.replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
