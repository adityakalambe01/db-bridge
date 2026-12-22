package com.innodaredevil.dbbridge.connection;

import com.innodaredevil.dbbridge.config.CredentialCipher;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Stores write-only connection passwords encrypted with AES-256-GCM in
 * connection_profiles.encrypted_secret and exposes them only for the duration
 * of an engine call.
 */
@Component
public class ConnectionSecretStore {
    private final JdbcTemplate jdbc;
    private final CredentialCipher cipher;

    public ConnectionSecretStore(
        JdbcTemplate jdbc,
        @Value("${dbbridge.credential.key:}") String activeKey,
        @Value("${dbbridge.credential.previous-key:}") String previousKey
    ) {
        this.jdbc = jdbc;
        if (activeKey != null && activeKey.trim().length() >= 16) {
            this.cipher = new CredentialCipher(
                "v1", activeKey.trim(),
                previousKey != null && !previousKey.isBlank() ? "v0" : null,
                previousKey != null && !previousKey.isBlank() ? previousKey.trim() : null);
        } else {
            this.cipher = null;
        }
    }

    public void saveEncryptedPassword(String owner, UUID profileId, String plaintextPassword) {
        if (plaintextPassword == null || plaintextPassword.isBlank()) {
            return;
        }
        if (cipher == null) {
            throw new IllegalStateException(
                "DBBRIDGE_CREDENTIAL_KEY (at least 16 chars) is required to store database passwords");
        }
        String envelope = cipher.encrypt(plaintextPassword);
        jdbc.update(
            "UPDATE connection_profiles SET encrypted_secret = ? WHERE id = ? AND owner_name = ?",
            envelope, profileId, owner);
    }

    public <T> T withDecryptedSecret(
        String owner,
        UUID profileId,
        String secretReference,
        Supplier<T> action
    ) {
        if (secretReference == null || secretReference.isBlank() || cipher == null) {
            return action.get();
        }
        List<String> rows = jdbc.query(
            "SELECT encrypted_secret FROM connection_profiles WHERE id = ? AND owner_name = ?",
            (rs, i) -> rs.getString("encrypted_secret"),
            profileId, owner);
        String envelope = rows.isEmpty() ? null : rows.get(0);
        if (envelope == null || envelope.isBlank()) {
            return action.get();
        }
        String propertyKey = "dbbridge.secret." + secretReference;
        String previous = System.getProperty(propertyKey);
        System.setProperty(propertyKey, cipher.decrypt(envelope));
        try {
            return action.get();
        } finally {
            if (previous == null) {
                System.clearProperty(propertyKey);
            } else {
                System.setProperty(propertyKey, previous);
            }
        }
    }
}
