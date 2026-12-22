package com.innodaredevil.dbbridge.account;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    public AuthController(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    public record AuthStatusResponse(boolean hasUsers) {}

    public record LoginRequest(String username, String password) {}

    public record LoginResponse(
        String username,
        String role,
        boolean passwordChangeRequired,
        boolean enabled
    ) {}

    public record SignupRequest(String username, String password, String confirmation) {}

    @GetMapping("/status")
    public AuthStatusResponse status() {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM application_accounts WHERE enabled = TRUE", Integer.class);
        return new AuthStatusResponse(count != null && count > 0);
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        if (request == null || request.username() == null || request.password() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username and password are required");
        }
        String username = request.username().strip();
        List<AccountRow> rows = jdbcTemplate.query(
            "SELECT username, password_hash, role, password_change_required, enabled "
                + "FROM application_accounts WHERE username = ?",
            (rs, i) -> new AccountRow(
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("role"),
                rs.getBoolean("password_change_required"),
                rs.getBoolean("enabled")
            ),
            username
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        AccountRow row = rows.get(0);
        if (!row.enabled() || !passwordEncoder.matches(request.password(), row.passwordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        return new LoginResponse(
            row.username(), row.role(), row.passwordChangeRequired(), row.enabled());
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public LoginResponse signup(@RequestBody SignupRequest request) {
        Integer existing = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM application_accounts", Integer.class);
        if (existing != null && existing > 0) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "An account already exists. Please sign in or ask an administrator to create your account."
            );
        }
        if (request == null || request.username() == null || request.password() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username and password are required");
        }
        String username = request.username().strip();
        if (username.length() < 3 || username.length() > 128 || !username.matches("[A-Za-z0-9._-]+")) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Username must be 3-128 characters (letters, digits, . _ -)");
        }
        if (!request.password().equals(request.confirmation())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password confirmation does not match");
        }
        validatePassword(request.password());

        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        try {
            jdbcTemplate.update(
                "INSERT INTO application_accounts "
                    + "(id, username, password_hash, password_change_required, enabled, "
                    + "created_at, updated_at, role) "
                    + "VALUES (?, ?, ?, FALSE, TRUE, ?, ?, 'ADMIN')",
                id, username, passwordEncoder.encode(request.password()),
                Timestamp.from(now), Timestamp.from(now)
            );
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }
        jdbcTemplate.update(
            "INSERT INTO account_bootstrap_state (id, completed_at) "
                + "SELECT 1, ? WHERE NOT EXISTS (SELECT 1 FROM account_bootstrap_state WHERE id = 1)",
            Timestamp.from(now)
        );
        jdbcTemplate.update(
            "INSERT INTO account_audit_events(id, account_id, event_type, created_at) "
                + "VALUES (?, ?, 'INITIAL_ADMIN_SIGNUP', ?)",
            UUID.randomUUID(), id, Timestamp.from(now)
        );
        return new LoginResponse(username, "ADMIN", false, true);
    }

    private void validatePassword(String password) {
        if (password.length() < 12) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Password must contain at least 12 characters");
        }
        int classes = 0;
        if (password.matches(".*[a-z].*")) classes++;
        if (password.matches(".*[A-Z].*")) classes++;
        if (password.matches(".*[0-9].*")) classes++;
        if (password.matches(".*[^A-Za-z0-9].*")) classes++;
        if (classes < 3) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Password must use at least 3 of: lowercase, uppercase, number, symbol");
        }
    }

    private record AccountRow(
        String username,
        String passwordHash,
        String role,
        boolean passwordChangeRequired,
        boolean enabled
    ) {}
}
