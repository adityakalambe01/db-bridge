package com.innodaredevil.dbbridge.connection;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties =
    "spring.datasource.url=jdbc:h2:mem:connectionapi;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
class ConnectionApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @TempDir
    private Path tempDir;

    @BeforeEach
    void resetProfilesAndAdministrator() {
        jdbcTemplate.update("DELETE FROM schema_snapshots");
        jdbcTemplate.update("DELETE FROM connection_profiles");
        jdbcTemplate.update(
            "UPDATE application_accounts SET password_hash = ?, "
                + "password_change_required = FALSE WHERE username = 'admin'",
            new BCryptPasswordEncoder(12).encode("admin"));
    }

    @Test
    void testsDistinctProfilesAndPersistsLiveSchemaDiscovery() throws Exception {
        Path sourceFile = createDatabase("source_items");
        Path targetFile = createDatabase("target_items");
        String sourceId = createProfile("source", sourceFile, false);
        String targetId = createProfile("target", targetFile, true);

        mockMvc.perform(get("/api/v1/connections/{id}", sourceId)
                .with(httpBasic("admin", "admin")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("source"));
        mockMvc.perform(put("/api/v1/connections/{id}", sourceId)
                .with(httpBasic("admin", "admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                    "name", "source-renamed",
                    "connectorId", "sqlite",
                    "options", Map.of("path", sourceFile.toString())))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("source-renamed"));
        mockMvc.perform(post("/api/v1/connections/{id}/test", sourceId)
                .with(httpBasic("admin", "admin")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reachable").value(true));

        MvcResult selection = mockMvc.perform(post("/api/v1/connections/selection/test")
                .with(httpBasic("admin", "admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                    "sourceProfileId", sourceId,
                    "targetProfileId", targetId))))
            .andReturn();
        assertEquals(200, selection.getResponse().getStatus(),
            selection.getResponse().getContentAsString());
        JsonNode tested = objectMapper.readTree(
            selection.getResponse().getContentAsString());
        assertTrue(tested.at("/source/reachable").asBoolean());
        assertTrue(tested.at("/target/reachable").asBoolean());
        assertEquals(sourceId, tested.at("/source/profileId").asText());
        assertEquals(targetId, tested.at("/target/profileId").asText());

        MvcResult discovery = mockMvc.perform(post(
                    "/api/v1/connections/{id}/discover?limit=1", sourceId)
                .with(httpBasic("admin", "admin")))
            .andReturn();
        assertEquals(200, discovery.getResponse().getStatus(),
            discovery.getResponse().getContentAsString());
        JsonNode discovered = objectMapper.readTree(
            discovery.getResponse().getContentAsString());
        assertEquals(sourceId, discovered.path("profileId").asText());
        assertEquals("sqlite", discovered.at("/discovery/provider").asText());
        assertEquals("source_items",
            discovered.at("/discovery/entities/0/name").asText());
        assertEquals(1, discovered.at("/discovery/entities").size());
        String response = discovery.getResponse().getContentAsString();
        assertFalse(response.contains("password"));
        assertFalse(response.contains("secret-value"));

        mockMvc.perform(get("/api/v1/connections/{id}/snapshots", sourceId)
                .with(httpBasic("admin", "admin")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].profileId").value(sourceId));

        mockMvc.perform(delete("/api/v1/connections/{id}", targetId)
                .with(httpBasic("admin", "admin")))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/connections/{id}", targetId)
                .with(httpBasic("admin", "admin")))
            .andExpect(status().isNotFound());
    }

    @Test
    void connectionEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/connections"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsPasswordOptionsWithoutEchoingSensitiveValues() throws Exception {
        String secret = "connection-password-must-not-leak";
        MvcResult result = mockMvc.perform(post("/api/v1/connections")
                .with(httpBasic("admin", "admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                    "name", "invalid-secret-profile",
                    "connectorId", "sqlite",
                    "options", Map.of(
                        "path", tempDir.resolve("invalid.db").toString(),
                        "password", secret)))))
            .andExpect(status().isBadRequest())
            .andReturn();
        assertFalse(result.getResponse().getContentAsString().contains(secret));
    }

    private Path createDatabase(String tableName) throws Exception {
        Path file = tempDir.resolve(tableName + ",source.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE " + tableName
                + " (id INTEGER PRIMARY KEY, label TEXT NOT NULL)");
            statement.execute("CREATE TABLE z_auxiliary_" + tableName
                + " (id INTEGER PRIMARY KEY)");
        }
        return file;
    }

    private String createProfile(String name, Path file, boolean useUri)
        throws Exception {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", name);
        request.put("timeoutSeconds", 10);
        if (useUri) {
            request.put("uri", "sqlite:" + file);
        } else {
            request.put("connectorId", "sqlite");
            request.put("options", Map.of("path", file.toString()));
        }
        MvcResult result = mockMvc.perform(post("/api/v1/connections")
                .with(httpBasic("admin", "admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.connectorId").value("sqlite"))
            .andReturn();
        String body = result.getResponse().getContentAsString();
        assertFalse(body.contains("password"));
        assertFalse(body.contains("secret-value"));
        JsonNode profile = objectMapper.readTree(body);
        assertTrue(profile.hasNonNull("id"));
        return profile.get("id").asText();
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}