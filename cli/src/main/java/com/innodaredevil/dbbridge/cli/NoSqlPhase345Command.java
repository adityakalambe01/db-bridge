package com.innodaredevil.dbbridge.cli;

import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.Phase3GraphSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.Phase5SearchSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.Phase4WideColumnSemantics;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
    name = "nosql-phase3-5",
    description = "Inspect Phase 08 Feature 02 graph, wide-column, and search/analytics semantics"
)
public class NoSqlPhase345Command implements Runnable {
    @Option(names = "--family", description = "Filter: graph, wide-column, or search")
    String family;

    @Override
    public void run() {
        boolean all = family == null || family.isBlank();
        if (all || family.equalsIgnoreCase("graph")) {
            Phase3GraphSemantics.all().forEach(p -> System.out.println(
                "GRAPH\t" + p.profileId() + "\tmaxBatch=" + p.maxTraversalBatch()
                    + "\tmultiEdge=" + p.supportsMultiEdge() + "\t" + p.driverLicense()));
        }
        if (all || family.equalsIgnoreCase("wide-column")) {
            Phase4WideColumnSemantics.all().forEach(p -> System.out.println(
                "WIDE\t" + p.profileId() + "\tevalOnly=" + p.evaluationOnly()
                    + "\tdefaultFullScan=" + p.allowsDefaultFullScan() + "\t" + p.driverLicense()));
        }
        if (all || family.equalsIgnoreCase("search")) {
            Phase5SearchSemantics.all().forEach(p -> System.out.println(
                "SEARCH\t" + p.profileId() + "\taliases=" + p.supportsAliasesOrAtomicSwap()
                    + "\tunstoredRecoverable=" + p.canReconstructUnstoredFields()
                    + "\t" + p.driverLicense()));
        }
    }
}
