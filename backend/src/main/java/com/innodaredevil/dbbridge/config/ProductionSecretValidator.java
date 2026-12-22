package com.innodaredevil.dbbridge.config;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Fails startup in production mode when default, placeholder, or weak
 * database/credential secrets are configured.
 */
@Component
public class ProductionSecretValidator implements ApplicationRunner {
    private static final int MIN_CREDENTIAL_KEY_LENGTH = 32;
    private static final int MIN_DB_PASSWORD_LENGTH = 12;
    private static final Set<String> FORBIDDEN_DB_PASSWORDS = Set.of(
        "change-me", "changeme", "password", "postgres", "dbbridge", "admin", "secret"
    );
    private static final Set<String> FORBIDDEN_KEY_MARKERS = Set.of(
        "replace-with", "change-me", "changeme", "example", "default"
    );

    private final boolean production;
    private final String credentialKey;
    private final String datasourcePassword;

    public ProductionSecretValidator(
        @Value("${dbbridge.bootstrap.mode:production}") String bootstrapMode,
        @Value("${spring.profiles.active:}") String activeProfiles,
        @Value("${dbbridge.credential.key:}") String credentialKey,
        @Value("${spring.datasource.password:}") String datasourcePassword
    ) {
        this.production = "production".equalsIgnoreCase(bootstrapMode)
            || Arrays.asList(activeProfiles.split(",")).contains("production");
        this.credentialKey = credentialKey == null ? "" : credentialKey.trim();
        this.datasourcePassword = datasourcePassword == null ? "" : datasourcePassword.trim();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!production) {
            return;
        }
        validateDatasourcePassword(datasourcePassword);
        validateCredentialKey(credentialKey);
    }

    private static void validateDatasourcePassword(String password) {
        String normalized = password.toLowerCase(Locale.ROOT);
        if (password.isEmpty()
            || password.length() < MIN_DB_PASSWORD_LENGTH
            || FORBIDDEN_DB_PASSWORDS.contains(normalized)) {
            throw new IllegalStateException(
                "Production requires a non-default SPRING_DATASOURCE_PASSWORD of at least "
                    + MIN_DB_PASSWORD_LENGTH + " characters");
        }
    }

    private static void validateCredentialKey(String key) {
        String normalized = key.toLowerCase(Locale.ROOT);
        boolean placeholder = FORBIDDEN_KEY_MARKERS.stream().anyMatch(normalized::contains);
        if (key.isEmpty() || placeholder || key.length() < MIN_CREDENTIAL_KEY_LENGTH) {
            throw new IllegalStateException(
                "Production requires a non-default DBBRIDGE_CREDENTIAL_KEY of at least "
                    + MIN_CREDENTIAL_KEY_LENGTH + " characters");
        }
    }
}
