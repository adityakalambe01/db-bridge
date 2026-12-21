package com.innodaredevil.dbbridge.engine.connector.mariadb;

import org.testcontainers.utility.DockerImageName;

final class MariaDbTestContainerImage {
    private static final String DEFAULT_IMAGE = "mariadb:11.4";

    private MariaDbTestContainerImage() {}

    static DockerImageName configured() {
        String configured = System.getProperty("dbbridge.test.mariadb.image");
        if (configured == null || configured.isBlank()) {
            configured = System.getenv("DBBRIDGE_TEST_MARIADB_IMAGE");
        }
        String image = (configured == null || configured.isBlank())
            ? DEFAULT_IMAGE : configured.trim();
        return DockerImageName.parse(image);
    }
}
