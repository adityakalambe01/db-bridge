# Phase 02 — Connector SDK and core database connectivity

**Status:** Not started. This parent README links implementation details split by feature.

## 01. What we will do

Create the connector SDK, registry, connection/schema APIs, and tested baseline providers for PostgreSQL, MySQL, SQLite, and MongoDB.

## 02. How to implement it

Define separate SQL and document operations over common lifecycle and capability models. Implement JDBC providers and MongoDB driver provider behind the registry. Never treat a successful connection as full migration support.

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

1. Implement and contract-test connector SPI and capability registry.
2. Deliver core SQL providers and MongoDB provider.
3. Expose secure connection test and schema discovery use cases.
4. Test containers, document limitations, and add real client flows.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| Connector contracts, registry, truthful capability model | [01-connector-sdk.md](01-connector-sdk.md) |
| PostgreSQL, MySQL, SQLite and MongoDB providers | [02-core-connectors.md](02-core-connectors.md) |
| Connection/schema API, integration test and security | [03-connection-discovery-and-tests.md](03-connection-discovery-and-tests.md) |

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

All core providers pass connection, discovery, bounded read/write and security tests; no migration pair is called supported until later migration tests pass.
