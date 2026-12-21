package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import org.testcontainers.utility.DockerImageName;

final class SqlServerTestContainerImage {
    private static final String DEFAULT_IMAGE = "mcr.microsoft.com/mssql/server:2022-latest";

    private SqlServerTestContainerImage() {}

    static DockerImageName configured() {
        String configured = System.getProperty("dbbridge.test.sqlserver.image");
        if (configured == null || configured.isBlank()) {
            configured = System.getenv("DBBRIDGE_TEST_SQLSERVER_IMAGE");
        }
        String image = (configured == null || configured.isBlank())
            ? DEFAULT_IMAGE : configured.trim();
        return DockerImageName.parse(image);
    }
}
