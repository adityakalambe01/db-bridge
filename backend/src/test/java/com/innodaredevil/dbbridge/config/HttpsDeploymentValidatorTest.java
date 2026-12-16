package com.innodaredevil.dbbridge.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

class HttpsDeploymentValidatorTest {
    @Test
    void rejectsHttpsRequiredDeploymentWithoutTls() {
        HttpsDeploymentValidator validator =
            new HttpsDeploymentValidator(true, false);
        assertThrows(IllegalStateException.class,
            () -> validator.run(new DefaultApplicationArguments(new String[0])));
    }

    @Test
    void acceptsTlsOrExplicitLocalMode() {
        assertDoesNotThrow(() -> new HttpsDeploymentValidator(true, true)
            .run(new DefaultApplicationArguments(new String[0])));
        assertDoesNotThrow(() -> new HttpsDeploymentValidator(false, false)
            .run(new DefaultApplicationArguments(new String[0])));
    }
}
