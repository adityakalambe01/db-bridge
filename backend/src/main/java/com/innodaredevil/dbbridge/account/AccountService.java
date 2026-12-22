package com.innodaredevil.dbbridge.account;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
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

    public List<AccountDtos.AccountSummary> listAccounts() {
        return jdbcTemplate.query(
            "SELECT id, username, role, enabled, password_change_required, created_at "
                + "FROM application_accounts ORDER BY created_at ASC",
            (row, index) -> new AccountDtos.AccountSummary(
                row.getObject("id", UUID.class).toString(),
                row.getString("username"),
                row.getString("role"),
                row.getBoolean("enabled"),
                row.getBoolean("password_change_required"),
                row.getTimestamp("created_at").toInstant().toString()
            )
        );
    }

    @Transactional
    public AccountDtos.AccountSummary create(String actor, AccountDtos.CreateRequest request) {
        if (request == null || request.username() == null || request.password() == null) {
            throw badRequest("Username and password are required");
        }
        String username = request.username().strip();
        validateUsername(username);
        if (!request.password().equals(request.confirmation())) {
            throw badRequest("Password confirmation does not match");
        }
        validatePassword(request.password());
        String role = normalizeRole(request.role());
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        try {
            jdbcTemplate.update(
                "INSERT INTO application_accounts "
                    + "(id, username, password_hash, password_change_required, enabled, "
                    + "created_at, updated_at, role) "
                    + "VALUES (?, ?, ?, FALSE, TRUE, ?, ?, ?)",
                id, username, passwordEncoder.encode(request.password()),
                Timestamp.from(now), Timestamp.from(now), role
            );
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "An account with that username already exists");
        }
        audit(actor, "ACCOUNT_CREATED");
        return new AccountDtos.AccountSummary(
            id.toString(), username, role, true, false, now.toString());
    }

    @Transactional
    public void delete(String actor, String targetUsername) {
        String target = targetUsername == null ? "" : targetUsername.strip();
        if (target.isEmpty()) {
            throw badRequest("Username is required");
        }
        if (target.equals(actor)) {
            throw badRequest("You cannot delete the currently signed-in account");
        }
        Integer remainingAdmins = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM application_accounts "
                + "WHERE role = 'ADMIN' AND enabled = TRUE AND username <> ?",
            Integer.class, target);
        if (remainingAdmins == null || remainingAdmins < 1) {
            throw badRequest("At least one enabled ADMIN account must remain");
        }
        int deleted = jdbcTemplate.update(
            "DELETE FROM application_accounts WHERE username = ?", target);
        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        }
        audit(actor, "ACCOUNT_DELETED");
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

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "ADMIN";
        }
        String normalized = role.strip().toUpperCase();
        if (!"ADMIN".equals(normalized) && !"USER".equals(normalized)) {
            throw badRequest("Role must be ADMIN or USER");
        }
        return normalized;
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
