package com.innodaredevil.dbbridge.engine.connector.mongodb;

final class MongoDbTestContainerImage {
    private MongoDbTestContainerImage() {}

    static String configured() {
        String image = System.getenv("DBBRIDGE_TEST_MONGODB_IMAGE");
        return image == null || image.isBlank() ? "mongo:8.0" : image;
    }
}
