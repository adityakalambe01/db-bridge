package com.innodaredevil.dbbridge.cli;

import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix;
import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix.DatabasePairEntry;
import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix.PairDirection;
import java.util.List;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "pair-matrix", description = "List verified database-pair migration matrix")
public class PairMatrixCommand implements Runnable {
    @Option(names = "--direction", description = "Filter by PairDirection")
    PairDirection direction;

    @Option(names = "--all", description = "Include pending pairs that do not yet have integration evidence")
    boolean includeAll;

    @Option(names = "--json", description = "Emit JSON output")
    boolean json;

    @Override
    public void run() {
        List<DatabasePairEntry> entries = direction != null
            ? DatabasePairMatrix.byDirection(direction, !includeAll)
            : (includeAll ? DatabasePairMatrix.all() : DatabasePairMatrix.supportedOnly());
        if (json) {
            printJson(entries);
            return;
        }
        for (DatabasePairEntry entry : entries) {
            System.out.println(
                entry.sourceId() + " -> " + entry.targetId()
                    + "\t" + entry.direction()
                    + "\t" + entry.status()
                    + "\t" + entry.notes());
        }
    }

    private static void printJson(List<DatabasePairEntry> entries) {
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < entries.size(); i++) {
            DatabasePairEntry e = entries.get(i);
            if (i > 0) out.append(',');
            out.append("{\"sourceId\":\"").append(esc(e.sourceId()))
                .append("\",\"targetId\":\"").append(esc(e.targetId()))
                .append("\",\"direction\":\"").append(e.direction())
                .append("\",\"status\":\"").append(e.status())
                .append("\",\"supported\":").append(e.isSupported())
                .append(",\"notes\":\"").append(esc(e.notes())).append("\"}");
        }
        out.append(']');
        System.out.println(out);
    }

    private static String esc(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
