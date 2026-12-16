package com.innodaredevil.dbbridge.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class EngineIdentityTest {
    @Test
    void identifiesTheFrameworkIndependentModule() {
        assertEquals("dbbridge-engine", EngineIdentity.moduleName());
    }
}
