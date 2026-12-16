package com.innodaredevil.dbbridge.account;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdministratorBootstrap implements ApplicationRunner {
    private final JdbcTemplate jdbcTemplate;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
    private final String bootstrapPassword;
    private final boolean production;

    public AdministratorBootstrap(
        JdbcTemplate jdbcTemplate,
        @Value("${dbbridge.bootstrap.mode:production}") String bootstrapMode,
        @Value("${dbbridge.bootstrap.password:}") String bootstrapPassword,
        @Value("${spring.profiles.active:}") String activeProfiles
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.bootstrapPassword = bootstrapPassword;
        this.production = "production".equalsIgnoreCase(bootstrapMode)
            || Arrays.asList(activeProfiles.split(",")).contains("production");
    }

    @Override
    public void run(ApplicationArguments args) {
        Integer completed = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM account_bootstrap_state WHERE id = 1", Integer.class);
        if (completed != null && completed > 0) {
            return;
        }
        Integer accountCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM application_accounts", Integer.class);
        if (accountCount != null && accountCount > 0) {
            recordBootstrapCompletion();
            return;
        }
        validateProductionConfiguration();
        String password = production ? bootstrapPassword : "admin";
        Instant now = Instant.now();
        try {
            jdbcTemplate.update(
                "INSERT INTO application_accounts "
                    + "(id, username, password_hash, password_change_required, enabled, "
                    + "created_at, updated_at, role) "
                    + "SELECT ?, ?, ?, ?, ?, ?, ?, ? "
                    + "WHERE NOT EXISTS (SELECT 1 FROM application_accounts)",
                UUID.randomUUID(), "admin", encoder.encode(password), true, true,
                Timestamp.from(now), Timestamp.from(now), "ADMIN"
            );
            recordBootstrapCompletion();
        } catch (DuplicateKeyException duplicate) {
            Integer confirmed = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM application_accounts WHERE username = 'admin'",
                Integer.class);
            if (confirmed == null || confirmed == 0) {
                throw duplicate;
            }
            recordBootstrapCompletion();
        }

    }

    private void recordBootstrapCompletion() {
        try {
            jdbcTemplate.update(
                "INSERT INTO account_bootstrap_state (id, completed_at) "
                    + "SELECT 1, ? WHERE NOT EXISTS "
                    + "(SELECT 1 FROM account_bootstrap_state WHERE id = 1)",
                Timestamp.from(Instant.now())
            );
        } catch (DuplicateKeyException duplicate) {
            Integer confirmed = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM account_bootstrap_state WHERE id = 1",
                Integer.class);
            if (confirmed == null || confirmed == 0) {
                throw duplicate;
            }
        }
    }

    private void validateProductionConfiguration() {
        if (!production) {
            return;
        }
        if (bootstrapPassword.isBlank()
            || "admin".equalsIgnoreCase(bootstrapPassword)
            || bootstrapPassword.length() < 16
            || bootstrapPassword.matches("(?i).*admin.*")) {
            throw new IllegalStateException(
                "Production requires dbbridge.bootstrap.password to be a non-default secret");
        }
    }
}
