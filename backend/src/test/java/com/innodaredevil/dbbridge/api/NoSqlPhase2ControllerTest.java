package com.innodaredevil.dbbridge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.DocumentEnvelopeValidator.DocumentValidationRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.KeyValueScanPolicy.BinaryPayloadPolicy;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.KeyValueScanPolicy.CollisionPolicy;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.KeyValueScanPolicy.KvScanValidationRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class NoSqlPhase2ControllerTest {
    private final NoSqlPhase2Controller controller = new NoSqlPhase2Controller();

    @Test
    void servesDocumentAndKeyValueProfiles() {
        assertEquals(7, controller.listDocumentSemantics().size());
        assertEquals(6, controller.listKeyValueSemantics().size());
        assertEquals(HttpStatus.OK, controller.getDocumentSemantics("arangodb-doc").getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.getDocumentSemantics("missing").getStatusCode());
        assertEquals(HttpStatus.OK, controller.getKeyValueSemantics("aerospike").getStatusCode());
    }

    @Test
    void validatesEnvelopesAndKeyValueScans() {
        var docRes = controller.validateDocument(new DocumentValidationRequest(
            "firestore", "u/1", "1", "2", 100, false, null, null));
        assertFalse(docRes.valid());
        assertTrue(docRes.conflict());

        var kvRes = controller.validateKeyValueScan(new KvScanValidationRequest(
            "leveldb", 100, true, true,
            BinaryPayloadPolicy.RAW_BYTES, CollisionPolicy.OVERWRITE));
        assertTrue(kvRes.allowed());
    }
}
