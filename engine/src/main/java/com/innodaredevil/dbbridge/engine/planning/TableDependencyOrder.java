package com.innodaredevil.dbbridge.engine.planning;

import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKey;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Computes a topological creation order for relational tables and identifies
 * tables participating in foreign-key dependency cycles.
 */
final class TableDependencyOrder {
    private TableDependencyOrder() {
    }

    record Result(List<TableDefinition> ordered, Set<String> cyclicTables) {
    }

    static Result resolve(List<TableDefinition> tables) {
        Map<String, TableDefinition> byKey = new LinkedHashMap<>();
        Map<String, Integer> inDegree = new HashMap<>();
        Map<String, List<String>> dependents = new HashMap<>();

        for (TableDefinition table : tables) {
            String key = table.qualifiedName();
            byKey.put(key, table);
            inDegree.put(key, 0);
            dependents.put(key, new ArrayList<>());
        }

        for (TableDefinition table : tables) {
            String src = table.qualifiedName();
            for (ForeignKey fk : table.foreignKeys()) {
                String targetNs = (fk.targetNamespace() == null || fk.targetNamespace().isBlank())
                    ? table.namespace() : fk.targetNamespace();
                String targetKey = (targetNs == null || targetNs.isBlank())
                    ? fk.targetTable() : targetNs + "." + fk.targetTable();
                if (byKey.containsKey(targetKey) && !targetKey.equals(src)) {
                    dependents.get(targetKey).add(src);
                    inDegree.put(src, inDegree.get(src) + 1);
                }
            }
        }

        Deque<String> queue = new ArrayDeque<>();
        for (var entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                queue.add(entry.getKey());
            }
        }

        List<TableDefinition> ordered = new ArrayList<>();
        while (!queue.isEmpty()) {
            String key = queue.removeFirst();
            ordered.add(byKey.get(key));
            for (String dep : dependents.get(key)) {
                int next = inDegree.get(dep) - 1;
                inDegree.put(dep, next);
                if (next == 0) {
                    queue.addLast(dep);
                }
            }
        }

        Set<String> cyclic = inDegree.entrySet().stream()
            .filter(entry -> entry.getValue() > 0)
            .map(Map.Entry::getKey)
            .collect(Collectors.toSet());
        for (String key : cyclic) {
            ordered.add(byKey.get(key));
        }

        return new Result(ordered, cyclic);
    }
}
