package com.innodaredevil.dbbridge.connection;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.sql.DriverManager;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:connectionproviders;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
    "dbbridge.destination.allowlist=localhost,127.0.0.0/8,::1/128"
})
@AutoConfigureMockMvc
class ConnectionProviderApiIntegrationTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("dbbridge_api")
            .withUsername("dbbridge")
            .withPassword("dbbridge-pass");
    @Container
    private static final MySQLContainer<?> MYSQL =
        new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("dbbridge_api")
            .withUsername("dbbridge")
            .withPassword("dbbridge-pass");
    @Container
    private static final MongoDBContainer MONGO =
        new MongoDBContainer("mongo:7.0");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeAll
    void seedProviderDatabases() throws Exception {
        resetAdmin();
        System.setProperty("dbbridge.secret.api-postgres", "api-reader-pass");
        System.setProperty("dbbridge.secret.api-mysql", "dbbridge-pass");
        try (var connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE api_visible (id integer PRIMARY KEY)");
            statement.execute("CREATE ROLE api_reader LOGIN PASSWORD 'api-reader-pass'");
            statement.execute("GRANT CONNECT ON DATABASE dbbridge_api TO api_reader");
            statement.execute("GRANT USAGE ON SCHEMA public TO api_reader");
            statement.execute("GRANT SELECT ON ALL TABLES IN SCHEMA public TO api_reader");
        }
        try (var connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE api_visible (id integer PRIMARY KEY)");
        }
        try (MongoClient client = MongoClients.create(
                "mongodb://localhost:" + MONGO.getMappedPort(27017))) {
            client.getDatabase("dbbridge_api").getCollection("api_visible")
                .insertOne(new Document("_id", 1).append("label", "visible")
                    .append("details", new Document("tier", "standard")));
        }
    }

    @AfterAll
    void clearTestSecrets() {
        System.clearProperty("dbbridge.secret.api-postgres");
        System.clearProperty("dbbridge.secret.api-mysql");
    }

    @Test
    void discoversPostgresMysqlAndMongoThroughTheAuthenticatedApi() throws Exception {
        discover("postgresql", "postgresql://api_reader@localhost:"
            + POSTGRES.getMappedPort(5432) + "/dbbridge_api?sslmode=disable",
            "api-postgres", "api_visible", "api-reader-pass");
        discover("mysql", "mysql://dbbridge@localhost:"
            + MYSQL.getMappedPort(3306) + "/dbbridge_api?sslMode=DISABLED",
            "api-mysql", "api_visible", "dbbridge-pass");
        discover("mongodb", "mongodb://localhost:"
            + MONGO.getMappedPort(27017) + "/dbbridge_api",
            null, "api_visible", null);
    }

    private void discover(String provider, String uri, String secretReference,
                          String expectedEntity, String rawSecret) throws Exception {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", provider + " api profile");
        request.put("uri", uri);
        request.put("timeoutSeconds", 10);
        if (secretReference != null) request.put("secretReference", secretReference);
        String created = mockMvc.perform(post("/api/v1/connections")
                .with(httpBasic("admin", "admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        assertFalse(rawSecret != null && created.contains(rawSecret));
        JsonNode profile = objectMapper.readTree(created);
        String id = profile.path("id").asText();

        mockMvc.perform(post("/api/v1/connections/{id}/test", id)
                .with(httpBasic("admin", "admin")))
            .andExpect(status().isOk());
        String discovered = mockMvc.perform(post(
                    "/api/v1/connections/{id}/discover", id)
                .with(httpBasic("admin", "admin")))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        JsonNode response = objectMapper.readTree(discovered);
        assertEquals(provider, response.at("/discovery/provider").asText());
        assertEquals(expectedEntity,
            response.at("/discovery/entities/0/name").asText());
        if ("mongodb".equals(provider)) {
            assertTrue(response.at("/discovery/warnings/0").asText()
                .contains("Nested document fields are not recursively profiled"));
        }
        assertFalse(rawSecret != null && discovered.contains(rawSecret));
    }

    private void resetAdmin() {
        jdbcTemplate.update("DELETE FROM schema_snapshots");
        jdbcTemplate.update("DELETE FROM connection_profiles");
        jdbcTemplate.update(
            "UPDATE application_accounts SET password_hash = ?, "
                + "password_change_required = FALSE WHERE username = 'admin'",
            new BCryptPasswordEncoder(12).encode("admin"));
    }
}