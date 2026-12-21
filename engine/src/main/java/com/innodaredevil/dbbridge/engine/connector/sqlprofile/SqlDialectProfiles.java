package com.innodaredevil.dbbridge.engine.connector.sqlprofile;

import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Authoritative registry of Phase 07 SQL dialect and capability profiles.
 */
public final class SqlDialectProfiles {
    private static final List<SqlDialectProfile> ALL = buildAll();

    private SqlDialectProfiles() {}

    public static List<SqlDialectProfile> all() {
        return ALL;
    }

    public static Optional<SqlDialectProfile> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(p -> p.id().equalsIgnoreCase(id)).findFirst();
    }

    public static List<SqlDialectProfile> byPhase(String phase) {
        return ALL.stream().filter(p -> p.phase().equalsIgnoreCase(phase)).toList();
    }

    public static List<SqlDialectProfile> byTestAccess(TestAccess testAccess) {
        return ALL.stream().filter(p -> p.testAccess() == testAccess).toList();
    }

    private static List<SqlDialectProfile> buildAll() {
        List<SqlDialectProfile> combined = new ArrayList<>();
        combined.addAll(SqlPhase2Profiles.profiles());
        combined.addAll(SqlPhase3Profiles.profiles());
        combined.addAll(SqlPhase4And5Profiles.profiles());
        return Collections.unmodifiableList(combined);
    }
}
