package com.innodaredevil.dbbridge.engine.execution;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Abstraction for storing and resuming per-entity migration checkpoints.
 */
public interface CheckpointStore {
    Optional<ExecutionCheckpoint> load(String entityKey);

    void save(ExecutionCheckpoint checkpoint);

    void clear(String entityKey);

    final class InMemory implements CheckpointStore {
        private final Map<String, ExecutionCheckpoint> store = new ConcurrentHashMap<>();

        @Override
        public Optional<ExecutionCheckpoint> load(String entityKey) {
            return Optional.ofNullable(store.get(entityKey));
        }

        @Override
        public void save(ExecutionCheckpoint checkpoint) {
            store.put(checkpoint.entityKey(), checkpoint);
        }

        @Override
        public void clear(String entityKey) {
            store.remove(entityKey);
        }
    }
}
