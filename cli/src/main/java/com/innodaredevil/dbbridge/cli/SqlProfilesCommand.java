package com.innodaredevil.dbbridge.cli;

import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess;
import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfiles;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "sql-profiles", description = "List Phase 07 SQL dialect profiles and limitations")
public class SqlProfilesCommand implements Runnable {
    @Option(names = "--phase", description = "Filter by phase (SQL-P2, SQL-P3, SQL-P4, SQL-P5)")
    String phase;

    @Option(names = "--test-access", description = "Filter by TestAccess classification")
    TestAccess testAccess;

    @Override
    public void run() {
        SqlDialectProfiles.all().stream()
            .filter(p -> phase == null || phase.isBlank() || p.phase().equalsIgnoreCase(phase))
            .filter(p -> testAccess == null || p.testAccess() == testAccess)
            .forEach(p -> System.out.println(
                p.id() + "\t" + p.phase() + "\t" + p.testAccess()
                    + "\tddl=" + p.supportsDdl() + "\t" + p.wireCompatibilityCaveat()));
    }
}
