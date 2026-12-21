# Feature 01 — NoSQL Phase 2 document and key-value databases

**Status:** Completed (native semantics profiles, envelope/revision/attachment validators, bounded KV scan/collision/binary guards, REST API, CLI command, docs, and unit tests pass; live Docker/cloud/vendor container runs remain external to this sandbox).  
**Phase:** [Phase 08](README.md)  
**Catalog:** [NoSQL Phase 2](../CONNECTOR-CATALOG.md#nosql-phase-2--document-and-key-value-databases)

## Task P08-F01-T01 — Document and multi-model providers

Implement each provider as an independent task/profile; API compatibility is not proof of semantic equivalence.

- [x] ArangoDB document profile semantics; graph profile coordinated separately.
- [x] RavenDB native semantics profile.
- [x] Amazon DocumentDB profile; kept independent from MongoDB.
- [x] Azure Cosmos DB; each API (`cosmosdb-nosql`, `cosmosdb-mongo`, `cosmosdb-cassandra`, `cosmosdb-gremlin`) is a separate profile.
- [x] Google Firestore native semantics profile.
- [x] Google Cloud Datastore native semantics profile.
- [x] Orient each provider's IDs, nested fields, revisions, attachments, indexes, validators, consistency and bulk error semantics to its native model (`Phase2DocumentSemantics` + `DocumentEnvelopeValidator`).

**Test:** unit tests for ID/revision conflicts, size limits, attachment policy, and Cosmos partition keys pass. Live provider-specific versioned container/emulator tests for paging, auth/TLS, partial writes and resume remain pending.

## Task P08-F01-T02 — Key-value and additional model providers

- [x] ScyllaDB document/key-value API profile (`scylladb-kv`), distinct from wide-column support (`scylladb-wide`).
- [x] Aerospike native semantics profile.
- [x] Riak KV native semantics profile.
- [x] LevelDB native semantics profile.
- [x] RocksDB native semantics profile.
- [x] Berkeley DB native semantics profile (flags AGPL-3.0 / commercial clearance).
- [x] Define keys, namespaces, data encoding/type, expiry/TTL, consistency and persistence behavior per provider (`Phase2KeyValueSemantics`).
- [x] Use cursor/range scans and never default to unbounded enumeration (`KeyValueScanPolicy`).
- [x] Define key collision, binary payload, serialization and partial-write policies.

**Test:** unit tests for scan bounds, key collision, binary payload policies, and Berkeley DB license warning pass. Live provider-specific container/restart/concurrency tests remain pending.

## Task P08-F01-T03 — Publish independent support profiles

- [x] Record SDK/driver license, supported version, connection settings and reproducible test environment.
- [x] Expose provider-specific limitations and capabilities in docs (`nosql-phase2-providers.mdx`), API (`/api/v1/nosql/phase2/*`), and CLI (`dbbridge nosql-phase2`).
- [ ] Add source/target pair support only after model-specific integration tests pass.

**Done when**

Every Phase 2 provider has an independent status and no generic document/key-value layer hides data loss.
