package com.innodaredevil.dbbridge.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CredentialCipherTest {
    @Test
    void roundTripsAndProducesUniqueCiphertexts() {
        CredentialCipher cipher = new CredentialCipher("v1", "strong-key-material-0123456789");
        String first = cipher.encrypt("db-secret-value");
        String second = cipher.encrypt("db-secret-value");

        assertTrue(first.startsWith("v1:"));
        assertNotEquals(first, second);
        assertEquals("db-secret-value", cipher.decrypt(first));
        assertEquals("db-secret-value", cipher.decrypt(second));
    }

    @Test
    void supportsKeyRotationFromPreviousKey() {
        CredentialCipher oldCipher = new CredentialCipher("v1", "old-key-material-0123456789");
        String legacy = oldCipher.encrypt("rotate-me");

        CredentialCipher rotatedCipher = new CredentialCipher(
            "v2", "new-key-material-9876543210", "v1", "old-key-material-0123456789");
        assertEquals("rotate-me", rotatedCipher.decrypt(legacy));

        String reencrypted = rotatedCipher.rotate(legacy);
        assertTrue(reencrypted.startsWith("v2:"));
        assertEquals("rotate-me", rotatedCipher.decrypt(reencrypted));
    }

    @Test
    void rejectsMalformedOrUnknownKeyEnvelopes() {
        CredentialCipher cipher = new CredentialCipher("v2", "new-key-material-9876543210");
        assertThrows(IllegalArgumentException.class, () -> cipher.decrypt("bad-envelope"));
        assertThrows(IllegalStateException.class, () -> cipher.decrypt("v1:AAAA:BBBB"));
        assertThrows(IllegalArgumentException.class, () -> cipher.rotate("v2:garbage"));
        assertThrows(IllegalStateException.class, () -> cipher.rotate("v2:AAAA:BBBB"));
    }
}
