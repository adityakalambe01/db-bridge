package com.innodaredevil.dbbridge.engine.sql2nosql;

import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.schema.RelationshipDefinition;
import com.innodaredevil.dbbridge.engine.schema.RelationshipDefinition.Cardinality;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.RelationshipPolicy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.RelationshipStrategy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates SQL-to-document relationship policies, detects cycles, flags unresolved
 * relationships, and computes deterministic read/write ordering.
 */
public final class RelationshipPlanner {
    private RelationshipPlanner() {}

    public record RelationshipPlan(
        List<String> unresolvedRelationships,
        List<String> cycles,
        List<String> readOrder,
        List<String> warnings,
        boolean readyToExecute
    ) {}

    public static RelationshipPlan plan(RelationalSchema schema, DocumentMappingSpec spec) {
        Map<String, RelationshipPolicy> policyByName = new HashMap<>();
        for (RelationshipPolicy policy : spec.relationships()) {
            if (policyByName.putIfAbsent(policy.relationshipName(), policy) != null) {
                throw new IllegalArgumentException(
                    "Duplicate relationship policy: " + policy.relationshipName());
            }
        }

        List<String> unresolved = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, Set<String>> embedGraph = new LinkedHashMap<>();

        for (RelationshipDefinition rel : schema.relationships()) {
            String source = qualify(rel.sourceNamespace(), rel.sourceTable());
            String target = qualify(rel.targetNamespace(), rel.targetTable());
            embedGraph.computeIfAbsent(source, k -> new LinkedHashSet<>());
            embedGraph.computeIfAbsent(target, k -> new LinkedHashSet<>());

            RelationshipPolicy policy = policyByName.get(rel.name());
            if (policy == null) {
                unresolved.add(rel.name());
                continue;
            }
            validateStrategyForCardinality(rel, policy, warnings);
            if (policy.strategy() == RelationshipStrategy.EMBED_ONE
                || policy.strategy() == RelationshipStrategy.EMBED_MANY) {
                embedGraph.get(source).add(target);
                warnings.add("Embedding relationship '" + rel.name()
                    + "' duplicates data and changes referential consistency semantics");
            }
            if (rel.cardinality() == Cardinality.ONE_TO_MANY
                && policy.strategy() == RelationshipStrategy.EMBED_MANY) {
                warnings.add("Embedded 1:N relationship '" + rel.name()
                    + "' is bounded by maxEmbeddedFanOut=" + spec.maxEmbeddedFanOut()
                    + " and maxDocumentBytes=" + spec.maxDocumentBytes());
            }
        }

        List<String> cycles = detectCycles(embedGraph);
        List<String> readOrder = topologicalOrder(schema, embedGraph);
        boolean ready = unresolved.isEmpty() && cycles.isEmpty();
        return new RelationshipPlan(
            List.copyOf(unresolved),
            List.copyOf(cycles),
            List.copyOf(readOrder),
            List.copyOf(warnings),
            ready
        );
    }

    private static void validateStrategyForCardinality(
        RelationshipDefinition rel,
        RelationshipPolicy policy,
        List<String> warnings
    ) {
        if (rel.cardinality() == Cardinality.MANY_TO_MANY
            && policy.strategy() == RelationshipStrategy.EMBED_ONE) {
            throw new IllegalArgumentException(
                "EMBED_ONE is invalid for MANY_TO_MANY relationship: " + rel.name());
        }
        if (rel.cardinality() == Cardinality.ONE_TO_MANY
            && policy.strategy() == RelationshipStrategy.EMBED_ONE) {
            warnings.add("EMBED_ONE selected for ONE_TO_MANY relationship '"
                + rel.name() + "'; verify uniqueness before execution");
        }
    }

    private static List<String> detectCycles(Map<String, Set<String>> graph) {
        List<String> cycles = new ArrayList<>();
        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        for (String node : graph.keySet()) {
            if (!visited.contains(node)) {
                dfs(node, graph, visiting, visited, new ArrayDeque<>(), cycles);
            }
        }
        return cycles;
    }

    private static void dfs(
        String node,
        Map<String, Set<String>> graph,
        Set<String> visiting,
        Set<String> visited,
        Deque<String> path,
        List<String> cycles
    ) {
        visiting.add(node);
        path.addLast(node);
        for (String next : graph.getOrDefault(node, Set.of())) {
            if (visiting.contains(next)) {
                cycles.add(String.join(" -> ", path) + " -> " + next);
            } else if (!visited.contains(next)) {
                dfs(next, graph, visiting, visited, path, cycles);
            }
        }
        path.removeLast();
        visiting.remove(node);
        visited.add(node);
    }

    private static List<String> topologicalOrder(
        RelationalSchema schema,
        Map<String, Set<String>> graph
    ) {
        List<String> ordered = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        for (var table : schema.allTables()) {
            String key = table.qualifiedName();
            if (!visited.contains(key)) {
                postOrder(key, graph, visited, ordered);
            }
        }
        return ordered;
    }

    private static void postOrder(
        String node,
        Map<String, Set<String>> graph,
        Set<String> visited,
        List<String> ordered
    ) {
        visited.add(node);
        for (String next : graph.getOrDefault(node, Set.of())) {
            if (!visited.contains(next)) {
                postOrder(next, graph, visited, ordered);
            }
        }
        ordered.add(node);
    }

    private static String qualify(String namespace, String table) {
        return (namespace == null || namespace.isBlank()) ? table : namespace + "." + table;
    }
}
