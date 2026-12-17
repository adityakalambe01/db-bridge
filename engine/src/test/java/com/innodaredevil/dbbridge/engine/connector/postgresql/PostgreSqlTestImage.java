package com.innodaredevil.dbbridge.engine.connector.postgresql;

final class PostgreSqlTestImage {
    private PostgreSqlTestImage() {
    }

    static String configuredImage() {
        String image = System.getenv("DBBRIDGE_TEST_POSTGRES_IMAGE");
        return image == null || image.isBlank() ? "postgres:17-alpine" : image;
    }
}
