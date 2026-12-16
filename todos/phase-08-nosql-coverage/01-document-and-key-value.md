# Feature 01 — Document, multi-model and key-value providers

**Status:** Not started  
**Phase:** [Phase 08](README.md)  
**Candidate source:** [Connector catalog](../CONNECTOR-CATALOG.md)

## Task P08-F01-T01 — Document and multi-model intake

**Subtasks**

- [ ] Evaluate CouchDB, Couchbase, Amazon DocumentDB, Azure Cosmos DB APIs, RavenDB, ArangoDB, OrientDB, MarkLogic, Firestore and Datastore.
- [ ] Split API/compatibility variants into separate profiles where behavior differs.
- [ ] Review SDK licensing, version, auth, TLS, local/CI test service and migration semantics.

## Task P08-F01-T02 — Implement document providers

**Implementation**

Model collection/document IDs, nested fields, revisions, attachments, indexes, validators, consistency and bulk error semantics. Do not assume a MongoDB-compatible API has identical features.

**Subtasks**

- [ ] Implement bounded cursor/page reader and batch writer.
- [ ] Preserve native values and expose unsupported features.
- [ ] Add sampling/full-scan profile rules where schemas are dynamic.

**Test**

Provider-specific tests for ID/version conflicts, paging, nested/heterogeneous docs, attachments policy, auth/TLS, partial writes and resume.

## Task P08-F01-T03 — Implement key-value providers

**Implementation**

Evaluate Redis, Valkey, DynamoDB, Aerospike, Riak KV, etcd, FoundationDB, Hazelcast, Ignite and Memcached. Model keys, data type, expiry/TTL, encoding, consistency, and whether values are ephemeral. Use cursor-based scans; never default to unbounded key enumeration.

**Subtasks**

- [ ] Define key namespace/prefix and collision strategy.
- [ ] Define per-data-type serialization or reject unsupported types.
- [ ] Decide TTL preservation and report expiry changes.
- [ ] Add rate, scan, and request quotas for hosted services.

**Test**

Test all supported key/value types, TTL/expiry, binary payloads, duplicate scans, concurrent mutation, API throttling, cancellation and restart.

## Done when

Each provider has family-specific schema/data semantics and pair support tests; no generic document/key-value abstraction hides data loss.
