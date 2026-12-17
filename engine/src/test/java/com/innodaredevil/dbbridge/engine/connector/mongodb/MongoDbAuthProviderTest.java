package com.innodaredevil.dbbridge.engine.connector.mongodb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.containers.wait.strategy.Wait;

@Testcontainers(disabledWithoutDocker = true)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MongoDbAuthProviderTest {
    private static final String ROOT_PASSWORD = "root-test-password";
    private static final String READER_PASSWORD = "reader-test-password";

    @Container
    private static final GenericContainer<?> MONGO =
        new GenericContainer<>(DockerImageName.parse(MongoDbTestContainerImage.configured()))
            .withEnv("MONGO_INITDB_ROOT_USERNAME", "root")
            .withEnv("MONGO_INITDB_ROOT_PASSWORD", ROOT_PASSWORD)
            .withExposedPorts(27017)
            .waitingFor(Wait.forLogMessage(".*Waiting for connections.*", 2));

    @Test
    @Order(1)
    void authenticatesAndRejectsBadCredentials() {
        MongoDbConnector connector = connector();
        connector.testConnection(config("root", "root-secret"));
        ConnectorException failure = assertThrows(
            ConnectorException.class,
            () -> connector.testConnection(
                config("root", "wrong-secret")));
        assertEquals(ConnectorException.ErrorCategory.AUTHENTICATION, failure.category());
    }

    @Test
    @Order(2)
    void mapsReadOnlyUserWriteDenialToAuthorization() {
        try (MongoClient root = MongoClients.create(rootConnectionString())) {
            root.getDatabase("admin").runCommand(new Document("createUser", "readonly")
                .append("pwd", READER_PASSWORD)
                .append("roles", List.of(
                    new Document("role", "read").append("db", "dbbridge"))));
        }
        MongoDbConnector connector = connector();
        ConnectorConfig readerConfig = config("readonly", "reader-secret");
        try (MongoDbWriter writer =
                 connector.openWriter(readerConfig, "dbbridge", "permission_check")) {
            ConnectorException failure = assertThrows(
                ConnectorException.class,
                () -> writer.write(List.of(new Document("_id", 1)),
                    new ConnectorLifecycle.BatchLimit(1, 1024)));
            assertEquals(ConnectorException.ErrorCategory.AUTHORIZATION, failure.category());
            assertEquals("MONGODB_PERMISSION", failure.vendorCode());
        }
    }

    @Test
    @Order(3)
    void reportsNetworkInterruptionAsTypedFailure() {
        MongoDbConnector connector = connector();
        ConnectorConfig config = config("root", "root-secret");
        MONGO.stop();
        ConnectorException failure = assertThrows(
            ConnectorException.class, () -> connector.testConnection(config));
        assertNotEquals(ConnectorException.ErrorCategory.UNKNOWN, failure.category());
    }

    private static MongoDbConnector connector() {
        return new MongoDbConnector(secretId -> switch (secretId) {
            case "root-secret" -> ROOT_PASSWORD;
            case "reader-secret" -> READER_PASSWORD;
            case "wrong-secret" -> "incorrect-test-password";
            default -> null;
        });
    }

    private static ConnectorConfig config(
        String username, String secretId
    ) {
        return new ConnectorConfig(
            "mongodb",
            Map.of(
                "host", MONGO.getHost(),
                "port", Integer.toString(MONGO.getMappedPort(27017)),
                "database", "dbbridge",
                "username", username,
                "authDatabase", "admin"),
            new ConnectorConfig.SecretReference(secretId),
            Duration.ofSeconds(2));
    }

    private static String rootConnectionString() {
        return "mongodb://root:" + ROOT_PASSWORD + "@"
            + MONGO.getHost() + ":" + MONGO.getMappedPort(27017) + "/admin?authSource=admin";
    }
}
