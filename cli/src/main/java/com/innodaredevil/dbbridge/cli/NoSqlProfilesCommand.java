package com.innodaredevil.dbbridge.cli;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfiles;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "nosql-profiles", description = "List Phase 08 NoSQL model profiles and limitations")
public class NoSqlProfilesCommand implements Runnable {
    @Option(names = "--phase", description = "Filter by phase (NOSQL-P2..NOSQL-P7, VECTOR-BACKLOG)")
    String phase;

    @Option(names = "--family", description = "Filter by ConnectorFamily")
    ConnectorFamily family;

    @Option(names = "--test-access", description = "Filter by TestAccess classification")
    TestAccess testAccess;

    @Override
    public void run() {
        NoSqlModelProfiles.all().stream()
            .filter(p -> phase == null || phase.isBlank() || p.phase().equalsIgnoreCase(phase))
            .filter(p -> family == null || p.family() == family)
            .filter(p -> testAccess == null || p.testAccess() == testAccess)
            .forEach(p -> System.out.println(
                p.id() + "\t" + p.phase() + "\t" + p.family() + "\t" + p.apiSurface()
                    + "\t" + p.testAccess() + "\t" + p.semanticCaveat()));
    }
}
