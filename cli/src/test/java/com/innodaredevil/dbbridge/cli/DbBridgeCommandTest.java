package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class DbBridgeCommandTest {
    @Test
    void executesTheTopLevelCommand() {
        assertEquals(0, new CommandLine(new DbBridgeCommand()).execute());
    }
}
