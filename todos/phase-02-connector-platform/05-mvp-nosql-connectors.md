# Feature 05 — NoSQL MVP providers

**Status:** Not started  
**Phase:** [Phase 02](README.md)  
**Track:** NoSQL Phase 1 in [connector catalog](../CONNECTOR-CATALOG.md)

MongoDB has its own provider tasks in [02-core-connectors.md](02-core-connectors.md). Implement the following providers independently; they do not share a relational table abstraction.

## Task P02-F05-T01 — Redis

**Implementation:** Use Lettuce; support bounded cursor scans (never unbounded `KEYS`), key patterns/database selection, values and data structures, TTL, binary payloads, auth/TLS, writes and per-key failures.

**Subtasks**

- [ ] Define supported Redis types and serialization policy.
- [ ] Declare scan consistency and checkpoint limitations.
- [ ] Define target overwrite/collision and TTL-preservation policy.

**Test:** Redis container tests for string/hash/list/set/zset, TTL expiry, binary values, scan interruption/repeated keys, auth/TLS and partial writes.

## Task P02-F05-T02 — Apache Cassandra

**Implementation:** Use the DataStax Java Driver; discover keyspaces/tables/columns/partition and clustering keys; stream using paging and partition-aware queries; declare consistency/TTL behavior.

**Subtasks**

- [ ] Validate contact points, port, keyspace, datacenter, authentication and TLS.
- [ ] Require safe scan/query policy and resource/time limits.
- [ ] Define paging checkpoint and retry semantics.

**Test:** Container-backed discovery, partition keys, paging state, TTL, consistency errors, permissions and network interruption.

## Task P02-F05-T03 — Apache CouchDB

**Implementation:** Use an HTTP client with TLS verification; discover databases/documents; support bounded pagination/change-feed profile and bulk writes; parse per-document revision/conflict errors.

**Subtasks**

- [ ] Define `_rev`, attachment and document-ID handling.
- [ ] Validate database name/auth/TLS and API limits.
- [ ] Declare which update/conflict capabilities are supported.

**Test:** Test pagination, revisions, attachment policy, auth/TLS, partial `_bulk_docs` failures and restart behavior.

## Task P02-F05-T04 — Amazon DynamoDB

**Implementation:** Use the AWS SDK; model tables, keys, indexes, attribute values, pagination, throughput, retry/throttling and region/endpoint configuration.

**Subtasks**

- [ ] Support standard AWS credential-provider chain and explicit local endpoint for development; never persist access keys in renderer config.
- [ ] Add scan/query limits and throttling-aware backoff.
- [ ] Define binary, set, nested map/list and key-schema conversion.

**Test:** DynamoDB Local or approved AWS integration profile for pagination, key schema, types, throttling, IAM denial, retries and local endpoint safety.

## Task P02-F05-T05 — Couchbase

**Implementation:** Use the maintained Couchbase Java SDK; distinguish buckets, scopes, collections, documents, KV and SQL++ discovery/query capabilities; avoid advertising SQL++ DDL if unsupported.

**Subtasks**

- [ ] Define cluster/auth/TLS/timeouts and collection selection.
- [ ] Implement bounded KV/query reads and batch upserts with conflict policy.
- [ ] Declare indexes, transactions and checkpoint capabilities separately.

**Test:** Test cluster/collection discovery, nested JSON, CAS/conflict behavior, pagination, TLS/auth, partial writes and resource closure.

## Task P02-F05-T06 — Contract, security and support evidence

- [ ] Extend `ConnectorProviderContractTest` for every NoSQL provider and run close, cancellation, bounded-memory, typed-error and capability-honesty checks against its supported test service.
- [ ] Document service/container versions, local setup, network and credentials.
- [ ] Add each provider to UI/CLI registry only after tests pass.
- [ ] Leave all source-target migration pairs disabled until direction-specific integration tests pass.
