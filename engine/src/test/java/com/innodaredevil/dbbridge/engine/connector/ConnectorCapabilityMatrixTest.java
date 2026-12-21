package com.innodaredevil.dbbridge.engine.connector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Automated CONN-11 gate ensuring every production connector has non-empty
 * metadata, a matching provider contract test, and verified core capabilities.
 */
class ConnectorCapabilityMatrixTest {
    private static final Map<String, String> CONTRACT_TESTS = Map.ofEntries(
        Map.entry("postgresql", "postgresql/PostgreSqlProviderContractTest.java"),
        Map.entry("mysql", "mysql/MySqlProviderContractTest.java"),
        Map.entry("mariadb", "mariadb/MariaDbProviderContractTest.java"),
        Map.entry("sqlite", "sqlite/SqliteProviderContractTest.java"),
        Map.entry("sqlserver", "sqlserver/SqlServerProviderContractTest.java"),
        Map.entry("mongodb", "mongodb/MongoDbProviderContractTest.java"),
        Map.entry("redis", "redis/RedisProviderContractTest.java"),
        Map.entry("couchdb", "couchdb/CouchDbProviderContractTest.java"),
        Map.entry("cassandra", "cassandra/CassandraProviderContractTest.java"),
        Map.entry("dynamodb", "dynamodb/DynamoDbProviderContractTest.java"),
        Map.entry("couchbase", "couchbase/CouchbaseProviderContractTest.java"),
        Map.entry("h2", "h2/H2ProviderContractTest.java")
    );

    private static final Set<String> PHASE07_SCAFFOLD_IDS = Set.of(
        "cockroachdb", "tidb", "yugabytedb", "oceanbase", "firebird",
        "oracle", "db2", "sap-hana", "sap-ase",
        "hsqldb", "derby", "duckdb"
    );

    @Test
    void everyProductionConnectorHasMetadataAndContractTest() {
        List<ConnectorRegistration> production = ConnectorRegistry.load().all().stream()
            .filter(r -> !r.metadata().id().startsWith("registry-test-"))
            .toList();
        assertFalse(production.isEmpty(), "Expected registered connectors");

        Set<String> coreIds = production.stream()
            .map(r -> r.metadata().id())
            .filter(id -> !PHASE07_SCAFFOLD_IDS.contains(id))
            .collect(Collectors.toSet());
        assertEquals(CONTRACT_TESTS.keySet(), coreIds,
            "Every core registered connector must be listed in CONTRACT_TESTS");

        Path base = Path.of("src/test/java/com/innodaredevil/dbbridge/engine/connector");
        for (ConnectorRegistration reg : production) {
            ConnectorMetadata meta = reg.metadata();
            assertNotNull(meta.displayName());
            assertFalse(meta.displayName().isBlank());
            assertNotNull(meta.family());

            Set<ConnectorCapability> caps = reg.implementedCapabilities();
            assertTrue(caps.contains(ConnectorCapability.CONNECTION_TEST),
                meta.id() + " must implement CONNECTION_TEST");
            if (PHASE07_SCAFFOLD_IDS.contains(meta.id())) {
                assertFalse(caps.contains(ConnectorCapability.SCHEMA_DDL),
                    meta.id() + " scaffold must not claim SCHEMA_DDL");
                continue;
            }

            Path contractTest = base.resolve(CONTRACT_TESTS.get(meta.id()));
            assertTrue(Files.exists(contractTest),
                "Missing contract test for connector " + meta.id() + ": " + contractTest);

            assertTrue(caps.contains(ConnectorCapability.DISCOVERY),
                meta.id() + " must implement DISCOVERY");
            assertTrue(caps.contains(ConnectorCapability.BOUNDED_READ),
                meta.id() + " must implement BOUNDED_READ");
            assertTrue(caps.contains(ConnectorCapability.BOUNDED_WRITE),
                meta.id() + " must implement BOUNDED_WRITE");
        }
    }
}
