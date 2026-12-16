# Feature 01 — NoSQL Phase 2 document and key-value databases

**Status:** Not started  
**Phase:** [Phase 08](README.md)  
**Catalog:** [NoSQL Phase 2](../CONNECTOR-CATALOG.md#nosql-phase-2--document-and-key-value-databases)

## Task P08-F01-T01 — Document and multi-model providers

Implement each provider as an independent task/profile; API compatibility is not proof of semantic equivalence.

- [ ] ArangoDB document profile; coordinate graph profile separately.
- [ ] RavenDB.
- [ ] Amazon DocumentDB; test independently from MongoDB.
- [ ] Azure Cosmos DB; make each API a separate profile.
- [ ] Google Firestore.
- [ ] Google Cloud Datastore.
- [ ] Orient each provider's IDs, nested fields, revisions, attachments, indexes, validators, consistency and bulk error semantics to its native model.

**Test:** provider-specific versioned tests for ID/version conflicts, paging, nested/heterogeneous documents, attachment policy, auth/TLS, partial writes and resume.

## Task P08-F01-T02 — Key-value and additional model providers

- [ ] ScyllaDB document/key-value API profile, distinct from wide-column support.
- [ ] Aerospike.
- [ ] Riak KV.
- [ ] LevelDB.
- [ ] RocksDB.
- [ ] Berkeley DB.
- [ ] Define keys, namespaces, data encoding/type, expiry/TTL, consistency and persistence behavior per provider.
- [ ] Use cursor/range scans and never default to unbounded enumeration.
- [ ] Define key collision, binary payload, serialization and partial-write policies.

**Test:** key/value types, TTL/expiry, binary values, repeated/concurrent scans, API errors, cancellation and restart.

## Task P08-F01-T03 — Publish independent support profiles

- [ ] Record SDK/driver license, supported version, connection settings and reproducible test environment.
- [ ] Expose provider-specific limitations and capabilities in docs, UI and CLI.
- [ ] Add source/target pair support only after model-specific integration tests.

**Done when**

Every Phase 2 provider has an independent status and no generic document/key-value layer hides data loss.
