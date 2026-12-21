package com.innodaredevil.dbbridge.engine.execution;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.mysql.MySqlConnector;
import com.innodaredevil.dbbridge.engine.connector.postgresql.PostgreSqlConnector;
import com.innodaredevil.dbbridge.engine.connector.sqlite.SqliteConnector;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end integration tests for all six directed initial SQL pairs:
 * PG<->MySQL, PG<->SQLite, and MySQL<->SQLite.
 * Automatically skipped when Docker is unavailable.
 */
@Testcontainers(disabledWithoutDocker = true)
class SqlPairIntegrationTest {
    private static final String PG_IMAGE = System.getenv()
        .getOrDefault("DBBRIDGE_TEST_POSTGRES_IMAGE", "postgres:17-alpine");
    private static final String MYSQL_IMAGE = System.getenv()
        .getOrDefault("DBBRIDGE_TEST_MYSQL_IMAGE", "mysql:8.4.4");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(PG_IMAGE)
        .withDatabaseName("pairdb")
        .withUsername("testuser")
        .withPassword("testpass");

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>(MYSQL_IMAGE)
        .withDatabaseName("pairdb")
        .withUsername("testuser")
        .withPassword("testpass");

    private final PostgreSqlConnector pg = new PostgreSqlConnector(id -> POSTGRES.getPassword());
    private final MySqlConnector mysql = new MySqlConnector(id -> MYSQL.getPassword());
    private final SqliteConnector sqlite = new SqliteConnector();

    @TempDir
    Path tempDir;

    @Test
    void postgresToMySql() throws Exception {
        SqlPairTestSupport.recreateTable(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword(), true);
        SqlPairTestSupport.recreateTable(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword(), false);
        SqlPairTestSupport.runAndValidate(
            "postgresql", "mysql",
            pg.openReader(pgConfig(), "public", SqlPairTestSupport.TABLE),
            mysql.openWriter(mysqlConfig(), MYSQL.getDatabaseName(), SqlPairTestSupport.TABLE, SqlPairTestSupport.COLUMNS),
            MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
    }

    @Test
    void mySqlToPostgres() throws Exception {
        SqlPairTestSupport.recreateTable(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword(), true);
        SqlPairTestSupport.recreateTable(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword(), false);
        SqlPairTestSupport.runAndValidate(
            "mysql", "postgresql",
            mysql.openReader(mysqlConfig(), MYSQL.getDatabaseName(), SqlPairTestSupport.TABLE),
            pg.openWriter(pgConfig(), "public", SqlPairTestSupport.TABLE, SqlPairTestSupport.COLUMNS),
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    @Test
    void postgresToSqlite() throws Exception {
        Path db = tempDir.resolve("pg_to_sqlite.db");
        String sqliteUrl = "jdbc:sqlite:" + db;
        SqlPairTestSupport.recreateTable(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword(), true);
        SqlPairTestSupport.recreateTable(sqliteUrl, null, null, false);
        SqlPairTestSupport.runAndValidate(
            "postgresql", "sqlite",
            pg.openReader(pgConfig(), "public", SqlPairTestSupport.TABLE),
            sqlite.openWriter(SqlPairTestSupport.sqliteConfig(db), "main", SqlPairTestSupport.TABLE, SqlPairTestSupport.COLUMNS),
            sqliteUrl, null, null);
    }

    @Test
    void sqliteToPostgres() throws Exception {
        Path db = tempDir.resolve("sqlite_to_pg.db");
        String sqliteUrl = "jdbc:sqlite:" + db;
        SqlPairTestSupport.recreateTable(sqliteUrl, null, null, true);
        SqlPairTestSupport.recreateTable(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword(), false);
        SqlPairTestSupport.runAndValidate(
            "sqlite", "postgresql",
            sqlite.openReader(SqlPairTestSupport.sqliteConfig(db), "main", SqlPairTestSupport.TABLE),
            pg.openWriter(pgConfig(), "public", SqlPairTestSupport.TABLE, SqlPairTestSupport.COLUMNS),
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    @Test
    void mySqlToSqlite() throws Exception {
        Path db = tempDir.resolve("mysql_to_sqlite.db");
        String sqliteUrl = "jdbc:sqlite:" + db;
        SqlPairTestSupport.recreateTable(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword(), true);
        SqlPairTestSupport.recreateTable(sqliteUrl, null, null, false);
        SqlPairTestSupport.runAndValidate(
            "mysql", "sqlite",
            mysql.openReader(mysqlConfig(), MYSQL.getDatabaseName(), SqlPairTestSupport.TABLE),
            sqlite.openWriter(SqlPairTestSupport.sqliteConfig(db), "main", SqlPairTestSupport.TABLE, SqlPairTestSupport.COLUMNS),
            sqliteUrl, null, null);
    }

    @Test
    void sqliteToMySql() throws Exception {
        Path db = tempDir.resolve("sqlite_to_mysql.db");
        String sqliteUrl = "jdbc:sqlite:" + db;
        SqlPairTestSupport.recreateTable(sqliteUrl, null, null, true);
        SqlPairTestSupport.recreateTable(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword(), false);
        SqlPairTestSupport.runAndValidate(
            "sqlite", "mysql",
            sqlite.openReader(SqlPairTestSupport.sqliteConfig(db), "main", SqlPairTestSupport.TABLE),
            mysql.openWriter(mysqlConfig(), MYSQL.getDatabaseName(), SqlPairTestSupport.TABLE, SqlPairTestSupport.COLUMNS),
            MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
    }

    private ConnectorConfig pgConfig() {
        return SqlPairTestSupport.postgresConfig(
            POSTGRES.getHost(), POSTGRES.getMappedPort(5432),
            POSTGRES.getDatabaseName(), POSTGRES.getUsername());
    }

    private ConnectorConfig mysqlConfig() {
        return SqlPairTestSupport.mySqlConfig(
            MYSQL.getHost(), MYSQL.getMappedPort(3306),
            MYSQL.getDatabaseName(), MYSQL.getUsername());
    }
}
