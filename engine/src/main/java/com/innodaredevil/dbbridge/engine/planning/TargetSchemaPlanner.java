package com.innodaredevil.dbbridge.engine.planning;

import com.innodaredevil.dbbridge.engine.conversion.ConversionPolicy;
import com.innodaredevil.dbbridge.engine.conversion.TypeMappingRegistry;
import com.innodaredevil.dbbridge.engine.conversion.TypeMappingResult;
import com.innodaredevil.dbbridge.engine.planning.DdlPlan.DdlStatement;
import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition;
import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.schema.SchemaValidator;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKey;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKeyAction;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.Index;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.UniqueConstraint;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Generates a safe, dialect-quoted DDL execution plan from a canonical schema.
 * Handles dependency ordering, foreign-key cycles, conversion warnings, and
 * explicit non-destructive defaults.
 */
public final class TargetSchemaPlanner {
    private final TypeMappingRegistry typeRegistry;

    public TargetSchemaPlanner(TypeMappingRegistry typeRegistry) {
        this.typeRegistry = typeRegistry == null ? new TypeMappingRegistry() : typeRegistry;
    }

    public DdlPlan plan(
        RelationalSchema source,
        String targetProvider,
        TargetSchemaPolicy policy,
        boolean allowDestructive,
        ConversionPolicy conversionPolicy
    ) {
        SchemaValidator.assertValid(source);
        String target = targetProvider.trim().toLowerCase(Locale.ROOT);
        TargetSchemaPolicy effectivePolicy = policy == null ? TargetSchemaPolicy.FAIL_IF_PRESENT : policy;
        if (effectivePolicy == TargetSchemaPolicy.REPLACE_DESTRUCTIVE && !allowDestructive) {
            throw new IllegalArgumentException(
                "REPLACE_DESTRUCTIVE policy requires explicit allowDestructive=true");
        }

        List<String> warnings = new ArrayList<>();
        if (effectivePolicy == TargetSchemaPolicy.USE_EXISTING) {
            return new DdlPlan(target, effectivePolicy, List.of(), warnings, false, List.of());
        }

        List<TableDefinition> tables = source.allTables();
        TableDependencyOrder.Result order = TableDependencyOrder.resolve(tables);
        List<DdlStatement> statements = new ArrayList<>();

        if (effectivePolicy == TargetSchemaPolicy.REPLACE_DESTRUCTIVE) {
            List<TableDefinition> reverseOrder = new ArrayList<>(order.ordered());
            Collections.reverse(reverseOrder);
            for (TableDefinition table : reverseOrder) {
                String sql = "DROP TABLE IF EXISTS "
                    + DialectQuoter.qualify(target, table.namespace(), table.name());
                statements.add(new DdlStatement(
                    DdlStatement.Kind.DROP_TABLE, table.qualifiedName(), sql, true, false));
            }
        }

        List<DdlStatement> deferredFks = new ArrayList<>();
        for (TableDefinition table : order.ordered()) {
            String createSql = renderCreateTable(
                source.providerId(), target, table, order.cyclicTables(), conversionPolicy, warnings, deferredFks);
            statements.add(new DdlStatement(
                DdlStatement.Kind.CREATE_TABLE, table.qualifiedName(), createSql, false, false));
        }

        statements.addAll(deferredFks);

        for (TableDefinition table : order.ordered()) {
            for (Index index : table.indexes()) {
                statements.add(new DdlStatement(
                    DdlStatement.Kind.CREATE_INDEX,
                    table.qualifiedName(),
                    renderCreateIndex(target, table, index, warnings),
                    false,
                    false));
            }
        }

        return new DdlPlan(
            target,
            effectivePolicy,
            statements,
            warnings,
            !order.cyclicTables().isEmpty(),
            List.copyOf(order.cyclicTables()));
    }

    private String renderCreateTable(
        String sourceProvider,
        String target,
        TableDefinition table,
        Set<String> cyclicTables,
        ConversionPolicy conversionPolicy,
        List<String> warnings,
        List<DdlStatement> deferredFks
    ) {
        List<String> items = new ArrayList<>();
        for (ColumnDefinition column : table.columns()) {
            TypeMappingResult mapped = typeRegistry.map(sourceProvider, column.type(), target);
            String colRef = table.qualifiedName() + "." + column.name();
            TypeMappingRegistry.enforcePolicy(colRef, mapped, conversionPolicy);
            if (mapped.warningCode() != null) {
                warnings.add(colRef + " [" + mapped.warningCode() + "]: " + mapped.message());
            }
            String sqlType = mapped.targetType() != null ? mapped.targetType().nativeType() : "TEXT";
            StringBuilder def = new StringBuilder();
            def.append(DialectQuoter.quote(target, column.name())).append(' ').append(sqlType);
            if (!column.nullable()) {
                def.append(" NOT NULL");
            }
            if (column.defaultExpression() != null && !column.defaultExpression().isBlank()) {
                warnings.add(colRef + " [DEFAULT_REVIEW]: default expression '"
                    + column.defaultExpression() + "' copied for review");
                def.append(" DEFAULT ").append(column.defaultExpression());
            }
            if (column.generated() != ColumnDefinition.GeneratedBehavior.NONE) {
                warnings.add(colRef + " [GENERATED_REVIEW]: generated behavior "
                    + column.generated() + " requires explicit target dialect DDL");
            }
            items.add(def.toString());
        }

        if (table.primaryKey() != null) {
            String cols = joinQuoted(target, table.primaryKey().columns());
            items.add("PRIMARY KEY (" + cols + ")");
        }
        for (UniqueConstraint uk : table.uniqueConstraints()) {
            items.add("CONSTRAINT " + DialectQuoter.quote(target, uk.name())
                + " UNIQUE (" + joinQuoted(target, uk.columns()) + ")");
        }
        for (ForeignKey fk : table.foreignKeys()) {
            String targetNs = (fk.targetNamespace() == null || fk.targetNamespace().isBlank())
                ? table.namespace() : fk.targetNamespace();
            String clause = "CONSTRAINT " + DialectQuoter.quote(target, fk.name())
                + " FOREIGN KEY (" + joinQuoted(target, fk.columns()) + ") REFERENCES "
                + DialectQuoter.qualify(target, targetNs, fk.targetTable())
                + " (" + joinQuoted(target, fk.targetColumns()) + ")"
                + renderAction("ON UPDATE", fk.onUpdate())
                + renderAction("ON DELETE", fk.onDelete());
            if (cyclicTables.contains(table.qualifiedName())) {
                if ("sqlite".equals(target)) {
                    warnings.add(table.qualifiedName() + "." + fk.name()
                        + " [SQLITE_CYCLIC_FK]: SQLite cannot add cyclic FK via ALTER TABLE; inline emitted");
                    items.add(clause);
                } else {
                    String alter = "ALTER TABLE " + DialectQuoter.qualify(target, table.namespace(), table.name())
                        + " ADD " + clause;
                    deferredFks.add(new DdlStatement(
                        DdlStatement.Kind.ADD_FOREIGN_KEY, table.qualifiedName(), alter, false, true));
                }
            } else {
                items.add(clause);
            }
        }

        return "CREATE TABLE " + DialectQuoter.qualify(target, table.namespace(), table.name())
            + " (" + String.join(", ", items) + ")";
    }

    private String renderCreateIndex(
        String target,
        TableDefinition table,
        Index index,
        List<String> warnings
    ) {
        if (index.filterExpression() != null && "mysql".equals(target)) {
            warnings.add(table.qualifiedName() + "." + index.name()
                + " [FILTERED_INDEX_UNSUPPORTED]: MySQL does not support partial index filters");
        }
        return "CREATE " + (index.unique() ? "UNIQUE " : "") + "INDEX "
            + DialectQuoter.quote(target, index.name())
            + " ON " + DialectQuoter.qualify(target, table.namespace(), table.name())
            + " (" + joinQuoted(target, index.columns()) + ")";
    }

    private static String renderAction(String prefix, ForeignKeyAction action) {
        if (action == null || action == ForeignKeyAction.NO_ACTION) {
            return "";
        }
        return " " + prefix + " " + action.name().replace('_', ' ');
    }

    private static String joinQuoted(String target, List<String> columns) {
        return columns.stream()
            .map(col -> DialectQuoter.quote(target, col))
            .collect(Collectors.joining(", "));
    }
}
