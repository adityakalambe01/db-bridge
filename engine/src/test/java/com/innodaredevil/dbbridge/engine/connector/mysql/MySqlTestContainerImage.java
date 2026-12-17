package com.innodaredevil.dbbridge.engine.connector.mysql;

final class MySqlTestContainerImage {
    private MySqlTestContainerImage() {}

    static String configured() {
        return System.getenv().getOrDefault(
            "DBBRIDGE_TEST_MYSQL_IMAGE", "mysql:8.4.4");
    }
}
