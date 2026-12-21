package com.innodaredevil.dbbridge.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SystemStatusControllerTest {

    @Test
    void reportsTestModeWhenEnabled() {
        SystemStatusController controller = new SystemStatusController(true);

        assertThat(controller.status())
            .containsEntry("status", "operational")
            .containsEntry("testMode", true);
    }

    @Test
    void reportsTestModeDisabledWhenFalse() {
        SystemStatusController controller = new SystemStatusController(false);

        assertThat(controller.status())
            .containsEntry("status", "operational")
            .containsEntry("testMode", false);
    }
}
