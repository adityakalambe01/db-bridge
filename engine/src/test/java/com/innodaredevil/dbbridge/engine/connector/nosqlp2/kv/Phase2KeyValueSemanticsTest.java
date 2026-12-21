package com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.KeyValueScanPolicy.BinaryPayloadPolicy;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.KeyValueScanPolicy.CollisionPolicy;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.KeyValueScanPolicy.KvScanValidationRequest;
import org.junit.jupiter.api.Test;

class Phase2KeyValueSemanticsTest {
    @Test
    void publishesAllIndependentKeyValueProfilesWithScanBounds() {
        assertEquals(6, Phase2KeyValueSemantics.all().size());
        assertTrue(Phase2KeyValueSemantics.findById("scylladb-kv").isPresent());
        assertTrue(Phase2KeyValueSemantics.findById("aerospike").isPresent());
        assertTrue(Phase2KeyValueSemantics.findById("riak").isPresent());
        assertTrue(Phase2KeyValueSemantics.findById("leveldb").isPresent());
        assertTrue(Phase2KeyValueSemantics.findById("rocksdb").isPresent());
        assertTrue(Phase2KeyValueSemantics.findById("berkeleydb").isPresent());

        for (KeyValueProviderSemantics p : Phase2KeyValueSemantics.all()) {
            assertTrue(p.maxScanBatchSize() > 0);
            assertFalse(p.driverLicense().isBlank());
            assertFalse(p.testEnvironment().isBlank());
            assertFalse(p.scanMode().isBlank());
        }
    }

    @Test
    void blocksUnboundedEnumerationAndMissingBinaryOrCollisionPolicies() {
        var unbounded = KeyValueScanPolicy.validate(new KvScanValidationRequest(
            "riak", 0, false, true, null, null));
        assertFalse(unbounded.allowed());
        assertEquals(4, unbounded.errors().size());

        var valid = KeyValueScanPolicy.validate(new KvScanValidationRequest(
            "rocksdb", 500, true, true,
            BinaryPayloadPolicy.RAW_BYTES, CollisionPolicy.REJECT_IF_EXISTS));
        assertTrue(valid.allowed());
        assertTrue(valid.errors().isEmpty());

        var berkeley = KeyValueScanPolicy.validate(new KvScanValidationRequest(
            "berkeleydb", 200, true, false, null, CollisionPolicy.REJECT_IF_EXISTS));
        assertTrue(berkeley.allowed());
        assertTrue(berkeley.warnings().stream().anyMatch(w -> w.contains("AGPL-3.0")));
    }
}
