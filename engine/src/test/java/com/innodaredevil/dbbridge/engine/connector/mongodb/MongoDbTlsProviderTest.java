package com.innodaredevil.dbbridge.engine.connector.mongodb;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;
import org.testcontainers.containers.wait.strategy.Wait;

@Testcontainers(disabledWithoutDocker = true)
class MongoDbTlsProviderTest {
    private static final TlsCertificate CERTIFICATE = TlsCertificate.create();

    @Container
    private static final GenericContainer<?> MONGO =
        new GenericContainer<>(DockerImageName.parse(MongoDbTestContainerImage.configured()))
            .withCopyFileToContainer(
                MountableFile.forHostPath(CERTIFICATE.serverPem().toString()),
                "/tmp/mongodb-test.pem")
            .withExposedPorts(27017)
            .withCommand(
                "mongod", "--tlsMode", "requireTLS",
                "--tlsCertificateKeyFile", "/tmp/mongodb-test.pem",
                "--tlsCAFile", "/tmp/mongodb-test.pem",
                "--tlsAllowConnectionsWithoutCertificates",
                "--bind_ip_all")
            .waitingFor(Wait.forListeningPort());

    @Test
    void connectsToMongoUsingTrustedCaAndHostnameVerification() {
        MongoDbConnector connector = new MongoDbConnector();
        ConnectorConfig config = new ConnectorConfig(
            "mongodb",
            Map.of(
                "host", MONGO.getHost(),
                "port", Integer.toString(MONGO.getMappedPort(27017)),
                "database", "dbbridge",
                "tlsMode", "REQUIRED",
                "tlsCAFile", CERTIFICATE.certificate().toString()),
            null, Duration.ofSeconds(5));

        connector.testConnection(config);
        try (MongoDbWriter writer = connector.openWriter(config, "dbbridge", "tls_check")) {
            writer.write(java.util.List.of(new Document("_id", "tls")),
                new ConnectorLifecycle.BatchLimit(1, 1024));
            writer.flush();
        }
        try (MongoDbReader reader = connector.openReader(config, "dbbridge", "tls_check")) {
            assertEquals("tls", reader.readBatch(
                new ConnectorLifecycle.BatchLimit(1, 1024)).getFirst().get("_id"));
        }
    }

    @AfterAll
    static void removeGeneratedCertificate() throws IOException {
        CERTIFICATE.remove();
    }

    private record TlsCertificate(Path directory, Path certificate, Path serverPem) {
        static TlsCertificate create() {
            try {
                Path directory = Files.createTempDirectory("dbbridge-mongodb-tls");
                Path key = directory.resolve("key.pem");
                Path certificate = directory.resolve("certificate.pem");
                Path serverPem = directory.resolve("server.pem");
                Process process = new ProcessBuilder(
                    "openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes",
                    "-days", "2", "-keyout", key.toString(), "-out", certificate.toString(),
                    "-subj", "/CN=localhost",
                    "-addext", "subjectAltName=DNS:localhost,IP:127.0.0.1",
                    "-addext", "basicConstraints=critical,CA:TRUE")
                    .redirectErrorStream(true)
                    .start();
                String output = new String(process.getInputStream().readAllBytes());
                if (process.waitFor() != 0) {
                    throw new IllegalStateException(
                        "Could not create the MongoDB TLS test certificate: " + output);
                }
                Files.writeString(serverPem,
                    Files.readString(certificate) + Files.readString(key));
                Files.deleteIfExists(key);
                return new TlsCertificate(directory, certificate, serverPem);
            } catch (IOException error) {
                throw new IllegalStateException("Could not create MongoDB TLS fixture", error);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted creating MongoDB TLS fixture", error);
            }
        }

        void remove() throws IOException {
            Files.deleteIfExists(serverPem);
            Files.deleteIfExists(certificate);
            Files.deleteIfExists(directory);
        }
    }
}
