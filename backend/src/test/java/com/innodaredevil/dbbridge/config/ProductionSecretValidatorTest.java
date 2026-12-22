package com.innodaredevil.dbbridge.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

class ProductionSecretValidatorTest {
    @Test
    void rejectsDefaultOrWeakDatasourcePasswordInProduction() {
        ProductionSecretValidator validator = new ProductionSecretValidator(
            "production", "", "", "change-me");
        assertThrows(IllegalStateException.class,
            () -> validator.run(new DefaultApplicationArguments()));
    }

    @Test
    void rejectsPlaceholderOrEmptyCredentialKeyInProduction() {
        ProductionSecretValidator placeholder = new ProductionSecretValidator(
            "production", "", "replace-with-a-strong-random-key", "s3cure-db-pass-2026!");
        assertThrows(IllegalStateException.class,
            () -> placeholder.run(new DefaultApplicationArguments()));

        ProductionSecretValidator empty = new ProductionSecretValidator(
            "production", "", "", "s3cure-db-pass-2026!");
        assertThrows(IllegalStateException.class,
            () -> empty.run(new DefaultApplicationArguments()));
    }

    @Test
    void acceptsStrongSecretsInProduction() {
        ProductionSecretValidator validator = new ProductionSecretValidator(
            "production", "", "K7mN9pQ2rS5tU8vW1xY4zA6bC3dE0fG2", "s3cure-db-pass-2026!");
        assertDoesNotThrow(() -> validator.run(new DefaultApplicationArguments()));
    }

    @Test
    void allowsDefaultsInLocalBootstrapMode() {
        ProductionSecretValidator validator = new ProductionSecretValidator(
            "local", "", "replace-with-a-strong-random-key", "change-me");
        assertDoesNotThrow(() -> validator.run(new DefaultApplicationArguments()));
    }
}
