package com.innodaredevil.dbbridge.engine.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.conversion.ConversionPolicy;
import com.innodaredevil.dbbridge.engine.conversion.TypeMappingRegistry;
import com.innodaredevil.dbbridge.engine.planning.DdlPlan;
import com.innodaredevil.dbbridge.engine.planning.TargetSchemaPlanner;
import com.innodaredevil.dbbridge.engine.planning.TargetSchemaPolicy;
import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition;
import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;
import com.innodaredevil.dbbridge.engine.schema.NamespaceDefinition;
import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKey;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKeyAction;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.PrimaryKey;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AllSixSqlPairsPlanningTest {
    private static final TargetSchemaPlanner PLANNER =
        new TargetSchemaPlanner(new TypeMappingRegistry());
    private static final ConversionPolicy CONFIRMED_LOSSY = new ConversionPolicy(
        ConversionPolicy.OverflowPolicy.FAIL,
        ConversionPolicy.TruncationPolicy.FAIL,
        ConversionPolicy.RoundingPolicy.HALF_UP,
        true,
        false);

    @ParameterizedTest
    @CsvSource({
        "postgresql,mysql",
        "mysql,postgresql",
        "postgresql,sqlite",
        "sqlite,postgresql",
        "mysql,sqlite",
        "sqlite,mysql"
    })
    void plansValidTargetDdlForAllSixDirectedSqlPairs(String sourceProvider, String targetProvider) {
        String sourceNamespace = "sqlite".equals(sourceProvider) ? "main" : "public";
        RelationalSchema schema = sampleSchema(sourceProvider, sourceNamespace);

        DdlPlan plan = PLANNER.plan(
            schema, targetProvider, TargetSchemaPolicy.CREATE, false, CONFIRMED_LOSSY);

        assertEquals(targetProvider, plan.targetProvider());
        assertFalse(plan.hasCycles());
        assertEquals(2, plan.statements().size());
        assertTrue(plan.statements().get(0).sql().contains("customers"));
        assertTrue(plan.statements().get(1).sql().contains("orders"));
        assertTrue(plan.statements().stream().noneMatch(DdlPlan.DdlStatement::destructive));
    }

    private static RelationalSchema sampleSchema(String provider, String namespace) {
        TableDefinition customers = new TableDefinition(
            namespace,
            "customers",
            List.of(
                ColumnDefinition.simple("id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 1),
                ColumnDefinition.simple("email", ColumnType.of(LogicalType.TEXT, "text"), false, 2),
                ColumnDefinition.simple("balance", ColumnType.decimal("numeric(12,2)", 12, 2), false, 3),
                ColumnDefinition.simple("active", ColumnType.of(LogicalType.BOOLEAN, "boolean"), false, 4)),
            new PrimaryKey("pk_customers", List.of("id")),
            List.of(),
            List.of(),
            List.of(),
            null,
            Map.of());
        TableDefinition orders = new TableDefinition(
            namespace,
            "orders",
            List.of(
                ColumnDefinition.simple("id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 1),
                ColumnDefinition.simple("customer_id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 2),
                ColumnDefinition.simple("created_at", ColumnType.of(LogicalType.TIMESTAMPTZ, "timestamptz"), false, 3)),
            new PrimaryKey("pk_orders", List.of("id")),
            List.of(),
            List.of(new ForeignKey("fk_orders_customer", List.of("customer_id"),
                namespace, "customers", List.of("id"),
                ForeignKeyAction.NO_ACTION, ForeignKeyAction.CASCADE, false, Map.of())),
            List.of(),
            null,
            Map.of());
        return new RelationalSchema(
            1, provider, "test", "pair_db",
            List.of(new NamespaceDefinition(namespace, List.of(orders, customers), Map.of())),
            List.of(),
            Map.of());
    }
}
