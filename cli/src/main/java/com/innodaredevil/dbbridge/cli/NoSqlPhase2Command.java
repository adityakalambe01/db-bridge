package com.innodaredevil.dbbridge.cli;

import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.Phase2DocumentSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.Phase2KeyValueSemantics;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
    name = "nosql-phase2",
    description = "Inspect Phase 08 Feature 01 native document and key-value provider semantics"
)
public class NoSqlPhase2Command implements Runnable {
    @Option(names = "--kind", description = "Filter by kind: document or key-value")
    String kind;

    @Override
    public void run() {
        boolean showDoc = kind == null || kind.isBlank() || kind.equalsIgnoreCase("document");
        boolean showKv = kind == null || kind.isBlank() || kind.equalsIgnoreCase("key-value");
        if (showDoc) {
            Phase2DocumentSemantics.all().forEach(p -> System.out.println(
                "DOC\t" + p.profileId() + "\tid=" + p.idField() + "\trev=" + p.revisionField()
                    + "\tmaxBytes=" + p.maxDocumentBytes() + "\t" + p.driverLicense()
                    + "\t" + p.driverArtifact() + ":" + p.driverVersion()));
        }
        if (showKv) {
            Phase2KeyValueSemantics.all().forEach(p -> System.out.println(
                "KV\t" + p.profileId() + "\tmaxBatch=" + p.maxScanBatchSize()
                    + "\t" + p.driverLicense() + "\t" + p.driverArtifact() + ":" + p.driverVersion()
                    + "\t" + p.scanMode()));
        }
    }
}
