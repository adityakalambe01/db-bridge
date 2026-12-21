package com.innodaredevil.dbbridge.engine.planning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.conversion.ConversionPolicy;
import com.innodaredevil.dbbridge.engine.conversion.TypeMappingRegistry;
import com.innodaredevil.dbbridge.engine.planning.DdlPlan.DdlStatement;
import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition;
import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;
import com.innodaredevil.dbbridge.engine.schema.NamespaceDefinition;
import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKey;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKeyAction;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.Index;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.PrimaryKey;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TargetSchemaPlannerTest {
    private final TargetSchemaPlanner planner = new TargetSchemaPlanner(new TypeMappingRegistry());

    @Test
    void quotesReservedIdentifiersAndEscapesEmbeddedQuotes() {
        assertEquals("`order``items`", DialectQuoter.quote("mysql", "order`items"));
        assertEquals("\"select\"\"col\"", DialectQuoter.quote("postgresql", "select\"col"));
        assertEquals("\"users\"", DialectQuoter.qualify("sqlite", "public", "users"));
    }

    @Test
    void rejectsDestructiveReplaceUnlessExplicitlyAllowed() {
        RelationalSchema schema = cyclicSchema();
        assertThrows(IllegalArgumentException.class,
            () -> planner.plan(schema, "postgresql", TargetSchemaPolicy.REPLACE_DESTRUCTIVE,
                false, ConversionPolicy.STRICT));

        DdlPlan allowed = planner.plan(schema, "postgresql", TargetSchemaPolicy.REPLACE_DESTRUCTIVE,
            true, ConversionPolicy.STRICT);
        assertTrue(allowed.statements().stream().anyMatch(DdlStatement::destructive));
    }

    @Test
    void defersCyclicForeignKeysForMySqlAndWarnsForSqlite() {
        RelationalSchema schema = cyclicSchema();
        DdlPlan mysqlPlan = planner.plan(
            schema, "mysql", TargetSchemaPolicy.CREATE, false, ConversionPolicy.STRICT);
        assertTrue(mysqlPlan.hasCycles());
        assertEquals(2, mysqlPlan.cyclicTables().size());
        assertTrue(mysqlPlan.statements().stream().anyMatch(DdlStatement::deferredForCycle));
        assertTrue(mysqlPlan.warnings().stream()
            .anyMatch(w -> w.contains("FILTERED_INDEX_UNSUPPORTED")));

        DdlPlan sqlitePlan = planner.plan(
            schema, "sqlite", TargetSchemaPolicy.CREATE, false, ConversionPolicy.STRICT);
        assertTrue(sqlitePlan.hasCycles());
        assertFalse(sqlitePlan.statements().stream().anyMatch(DdlStatement::deferredForCycle));
        assertTrue(sqlitePlan.warnings().stream()
            .anyMatch(w -> w.contains("SQLITE_CYCLIC_FK")));
    }

    private static RelationalSchema cyclicSchema() {
        TableDefinition a = new TableDefinition(
            "public", "alpha",
            List.of(ColumnDefinition.simple("id", ColumnType.of(LogicalType.INTEGER, "int4"), false, 1),
                ColumnDefinition.simple("beta_id", ColumnType.of(LogicalType.INTEGER, "int4"), true, 2)),
            new PrimaryKey("pk_alpha", List.of("id")),
            List.of(),
            List.of(new ForeignKey("fk_alpha_beta", List.of("beta_id"),
                "public", "beta", List.of("id"),
                ForeignKeyAction.NO_ACTION, ForeignKeyAction.SET_NULL, false, Map.of())),
            List.of(new Index("idx_alpha_beta", List.of("beta_id"), false, "btree",
                "beta_id IS NOT NULL", Map.of())),
            null, Map.of());
        TableDefinition b = new TableDefinition(
            "public", "beta",
            List.of(ColumnDefinition.simple("id", ColumnType.of(LogicalType.INTEGER, "int4"), false, 1),
                ColumnDefinition.simple("alpha_id", ColumnType.of(LogicalType.INTEGER, "int4"), true, 2)),
            new PrimaryKey("pk_beta", List.of("id")),
            List.of(),
            List.of(new ForeignKey("fk_beta_alpha", List.of("alpha_id"),
                "public", "alpha", List.of("id"),
                ForeignKeyAction.NO_ACTION, ForeignKeyAction.SET_NULL, false, Map.of())),
            List.of(), null, Map.of());
        return new RelationalSchema(1, "postgresql", "16", "cycledb",
            List.of(new NamespaceDefinition("public", List.of(a, b), Map.of())), List.of(), Map.of());
    }
}
