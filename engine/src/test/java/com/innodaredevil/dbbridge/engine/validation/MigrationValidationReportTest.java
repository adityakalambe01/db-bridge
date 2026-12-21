package com.innodaredevil.dbbridge.engine.validation;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.validation.MigrationValidationReport.EntityCheck;
import java.util.List;
import org.junit.jupiter.api.Test;

class MigrationValidationReportTest {
    @Test
    void exportsJsonAndEscapedCsvReports() {
        MigrationValidationReport report = new MigrationValidationReport(
            "postgresql",
            "mysql",
            false,
            true,
            List.of(EntityCheck.ofCounts("public.orders", 120, 120)),
            List.of("orders.created_at [TZ_OFFSET_NOT_PRESERVED]: normalized to UTC, check offset"));

        String json = report.toJson();
        assertTrue(json.contains("\"passed\":true"));
        assertTrue(json.contains("public.orders"));

        String csv = report.toCsv();
        assertTrue(csv.contains("entityKey,sourceCount,targetCount,missingKeys,extraKeys,matched"));
        assertTrue(csv.contains("public.orders,120,120,0,0,true"));

        String warningsCsv = report.warningsCsv();
        assertTrue(warningsCsv.contains("\"orders.created_at [TZ_OFFSET_NOT_PRESERVED]: normalized to UTC, check offset\""));
    }
}
