package com.innodaredevil.dbbridge.account;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    public AccountService(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    public AccountDtos.Status status(String username) {
        return jdbcTemplate.queryForObject(
            "SELECT username, password_change_required, enabled "
                + "FROM application_accounts WHERE username = ?",
            (row, index) -> new AccountDtos.Status(
                row.getString("username"),
                row.getBoolean("password_change_required"),
                row.getBoolean("enabled")
            ),
            username
        );
    }

    @Transactional
    public AccountDtos.Status change(String username, AccountDtos.ChangeRequest request) {
        if (request == null || request.currentPassword() == null) {
            throw badRequest("Current password is required");
        }
        String storedHash = jdbcTemplate.queryForObject(
            "SELECT password_hash FROM application_accounts WHERE username = ?",
            String.class, username);
        if (!passwordEncoder.matches(request.currentPassword(), storedHash)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is invalid");
        }

        String nextUsername = request.username();
        if (nextUsername != null) {
            validateUsername(nextUsername);
        }
        String nextPassword = request.newPassword();
        if (nextPassword != null) {
            if (!nextPassword.equals(request.confirmation())) {
                throw badRequest("Password confirmation does not match");
            }
            validatePassword(nextPassword);
        }

        String resolvedUsername = nextUsername == null ? username : nextUsername.strip();
        Instant now = Instant.now();
        if (nextPassword != null) {
            jdbcTemplate.update(
                "UPDATE application_accounts SET password_hash = ?, "
                    + "password_change_required = FALSE, updated_at = ? WHERE username = ?",
                passwordEncoder.encode(nextPassword), Timestamp.from(now), username);
            audit(username, "PASSWORD_CHANGED");
        }
        if (nextUsername != null && !resolvedUsername.equals(username)) {
            jdbcTemplate.update(
                "UPDATE application_accounts SET username = ?, updated_at = ? WHERE username = ?",
                resolvedUsername, Timestamp.from(now), username);
            audit(resolvedUsername, "USERNAME_CHANGED");
        }
        return status(resolvedUsername);
    }

    public void endSessions(String username) {
        audit(username, "SESSIONS_ENDED");
    }

    private void audit(String username, String eventType) {
        jdbcTemplate.update(
            "INSERT INTO account_audit_events(id, account_id, event_type, created_at) "
                + "SELECT ?, id, ?, ? FROM application_accounts WHERE username = ?",
            UUID.randomUUID(), eventType, Timestamp.from(Instant.now()), username
        );
    }

    private void validateUsername(String username) {
        String value = username.strip();
        if (value.length() < 3 || value.length() > 128) {
            throw badRequest("Username must contain 3 to 128 characters");
        }
        if (!value.matches("[A-Za-z0-9._-]+")) {
            throw badRequest("Username contains unsupported characters");
        }
    }

    private void validatePassword(String password) {
        if (password.length() < 12) {
            throw badRequest("Password must contain at least 12 characters");
        }
        int classes = 0;
        if (password.matches(".*[a-z].*")) classes++;
        if (password.matches(".*[A-Z].*")) classes++;
        if (password.matches(".*[0-9].*")) classes++;
        if (password.matches(".*[^A-Za-z0-9].*")) classes++;
        if (classes < 3) {
            throw badRequest("Password must use at least 3 of: lowercase, uppercase, number, symbol");
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
