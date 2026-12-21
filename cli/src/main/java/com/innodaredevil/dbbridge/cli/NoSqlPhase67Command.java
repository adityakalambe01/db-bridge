package com.innodaredevil.dbbridge.cli;

import com.innodaredevil.dbbridge.engine.connector.nosqlp67.multi.Phase7MultiModelSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.Phase6TimeSeriesSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorBacklogSemantics;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
    name = "nosql-phase6-7",
    description = "Inspect Phase 08 Feature 03 time-series, multi-model, and vector backlog semantics"
)
public class NoSqlPhase67Command implements Runnable {
    @Option(names = "--family", description = "Filter: time-series, multi-model, or vector")
    String family;

    @Override
    public void run() {
        boolean all = family == null || family.isBlank();
        if (all || family.equalsIgnoreCase("time-series")) {
            Phase6TimeSeriesSemantics.all().forEach(p -> System.out.println(
                "TS\t" + p.profileId() + "\tprecision=" + p.timestampPrecision()
                    + "\tremoteWriteOnly=" + p.remoteWriteOnly() + "\t" + p.driverLicense()));
        }
        if (all || family.equalsIgnoreCase("multi-model")) {
            Phase7MultiModelSemantics.all().forEach(p -> System.out.println(
                "MULTI\t" + p.profileId() + "\tapi=" + p.selectedApiProfile()
                    + "\tmodels=" + p.supportedModels() + "\t" + p.driverLicense()));
        }
        if (all || family.equalsIgnoreCase("vector")) {
            VectorBacklogSemantics.all().forEach(p -> System.out.println(
                "VECTOR\t" + p.profileId() + "\tsparse=" + p.supportsDenseAndSparse()
                    + "\t" + p.metricModel() + "\t" + p.driverLicense()));
        }
    }
}
