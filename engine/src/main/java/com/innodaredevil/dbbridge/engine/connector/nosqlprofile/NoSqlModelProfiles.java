package com.innodaredevil.dbbridge.engine.connector.nosqlprofile;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Registry of Phase 08 NoSQL model profiles (Phases 2–7 and retained vector backlog).
 */
public final class NoSqlModelProfiles {
    private static final List<NoSqlModelProfile> ALL;

    static {
        List<NoSqlModelProfile> items = new ArrayList<>();
        items.addAll(NoSqlPhase2Profiles.entries());
        items.addAll(NoSqlPhase3GraphProfiles.entries());
        items.addAll(NoSqlPhase4WideAndSearchProfiles.entries());
        items.addAll(NoSqlPhase6And7Profiles.entries());
        items.addAll(NoSqlVectorBacklogProfiles.entries());
        ALL = List.copyOf(items);
    }

    private NoSqlModelProfiles() {}

    public static List<NoSqlModelProfile> all() {
        return ALL;
    }

    public static Optional<NoSqlModelProfile> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(p -> p.id().equalsIgnoreCase(id)).findFirst();
    }

    public static List<NoSqlModelProfile> byPhase(String phase) {
        if (phase == null || phase.isBlank()) {
            return ALL;
        }
        return ALL.stream().filter(p -> p.phase().equalsIgnoreCase(phase)).toList();
    }

    public static List<NoSqlModelProfile> byFamily(ConnectorFamily family) {
        if (family == null) {
            return ALL;
        }
        return ALL.stream().filter(p -> p.family() == family).toList();
    }

    public static List<NoSqlModelProfile> byTestAccess(TestAccess access) {
        if (access == null) {
            return ALL;
        }
        return ALL.stream().filter(p -> p.testAccess() == access).toList();
    }
}
