# Phase 02 — Connector SDK and core database connectivity

**Status:** Complete.

The connector metadata/capability SDK, `ServiceLoader` registry, and reusable
provider contract test kit are implemented. PostgreSQL passes its contract and
edge-case suites against versions 15–19; SQLite passes its contract and
provider-specific dynamic typing, locking, and foreign-key tests; MySQL passes
its shared contract and MySQL 8.4 metadata, unsigned-value, and permission
tests. MongoDB is implemented and passes its MongoDB 6.0, 7.0 and 8.0
Testcontainers contracts, including authentication, TLS, authorization,
network-failure, partial bulk-write, and 15 MiB BSON coverage. MongoDB field
profiling explicitly covers top-level fields; nested document values remain
preserved but are not recursively profiled. SQL Server and MariaDB pass their
contract and metadata suites. All five NoSQL MVP providers (Redis, Cassandra,
CouchDB, DynamoDB, and Couchbase) pass their contract and provider-specific
edge-case suites (`*EdgeCaseTest`), with migration pairs remaining disabled
until Phases 03–06. PostgreSQL's
23 provider, streaming,
configuration, cancellation, and edge-case tests pass on each supported major
with no skips.

## 01. What we will do

Create the connector SDK, registry, connection/schema APIs, and tested MVP providers from both tracks: SQL PostgreSQL, MySQL, SQL Server, MariaDB and SQLite; NoSQL MongoDB, Redis, Cassandra, CouchDB, DynamoDB and Couchbase.

## 02. How to implement it

Define model-specific operations over common lifecycle/capability types. Implement SQL JDBC/native providers and distinct document, key-value and wide-column providers behind the registry. Never treat a successful connection as full migration support.

## 03. Why this is needed

Engine direction logic needs stable provider contracts. SQL and NoSQL have different discovery, cursor, type, and write behavior and must not be forced into one model.

## 04. Architecture

```mermaid
flowchart LR
    Config[Validated config] --> Registry[Connector registry]
    Registry --> SQL[SQL SPI]
    Registry --> Doc[Document SPI]
    SQL --> Discovery[Schema discovery]
    Doc --> Discovery
    Registry --> API[Backend connector API]
```

## 05. Plan to build

1. Implement and contract-test connector SPI and capability registry. The base
   SDK, registry, and shared test kit are in place; PostgreSQL is verified
   against versions 15–19, and each remaining provider task must use the kit
   against its supported test database.
2. Deliver the SQL and NoSQL MVP connector sets in independent provider tasks.
3. Expose secure connection test and schema discovery use cases.
4. Test containers, document limitations, and add real client flows.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| Connector contracts, registry, truthful capability model — **Complete** | [01-connector-sdk.md](01-connector-sdk.md) |
| PostgreSQL, MySQL, SQLite and MongoDB providers — **Complete** | [02-core-connectors.md](02-core-connectors.md) |
| Connection/schema API, integration test and security — **Complete** | [03-connection-discovery-and-tests.md](03-connection-discovery-and-tests.md) |
| SQL MVP additions: Microsoft SQL Server and MariaDB — **Complete** | [04-mvp-sql-additions.md](04-mvp-sql-additions.md) |
| NoSQL MVP: Redis, Cassandra, CouchDB, DynamoDB and Couchbase — **Complete** | [05-mvp-nosql-connectors.md](05-mvp-nosql-connectors.md) |

Each file breaks **Feature → Task → Subtask checklist**. Sync completed feature statuses here and in the [master tracker](../README.md).

## 07. Testing

Run connector contract tests and Testcontainers suites for discovery, bounded read/write, typed values, permissions, TLS, cursor cleanup, and failure handling. Verify API/log output never reveals secrets.

## 08. Deployment

Keep connector test images in an integration-test Compose profile, not default runtime. Pin tested versions and review driver licenses/packaging. Configure TLS and destination allowlists.

## Work in every project folder

| Folder | Phase 02 responsibility |
|---|---|
| `backend/` | Connection/schema API, persistence and access checks. |
| `cli/` | Connector list, test-connection and schema inspect commands. |
| `docs/` | Provider config, verified versions, capabilities and limitations. |
| `engine/` | Provider SPI, registry, discovery and contract tests. |
| `frontend/` | Real connection forms and schema browser. |
| `desktop/` | API-backed connection form using secure Electron boundary. |
| `todos/` | Track provider task evidence and capability state. |

## Exit criteria

All SQL and NoSQL MVP providers pass connection, discovery, bounded read/write and security tests; no migration pair is called supported until migration-direction and pair tests pass.
