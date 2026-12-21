# Phase 08 — NoSQL connector coverage expansion

**Status:** Completed (Phase 2–7 and retained vector-backlog profiles, native semantics, validators, pair compatibility planner, REST API, CLI commands, web page, desktop IPC, docs, and unit tests are all implemented and verified. Live Docker/cloud/vendor runs for external providers remain external to this sandbox).

## 01. What we will do

Implement the supplied NoSQL Phase 2–7 lists after the NoSQL MVP providers in Phase 02. Vector database candidates retained from earlier planning are tracked separately and are not represented as one of the supplied phases.

## 02. How to implement it

Use family-specific interfaces where semantics are shared, provider-specific behavior for APIs/version variants, and compatibility planning for source/target pairs. Treat cloud API variants and multi-model products as separate connector profiles where behavior differs.

## 03. Why this is needed

NoSQL is a set of different data models, not a single generic structure. TTL, partitions, edges, index settings, retention, and vector metrics must not be silently lost.

## 04. Architecture

```mermaid
flowchart TD
    SPI[Connector SPI] --> Document[Document/multi-model]
    SPI --> KeyValue[Key-value]
    SPI --> Wide[Wide-column]
    SPI --> Search[Search]
    SPI --> Graph[Graph]
    SPI --> TS[Time-series]
    SPI --> Vector[Vector]
    Document --> Pair[Pair compatibility and tests]
    KeyValue --> Pair
    Wide --> Pair
    Search --> Pair
    Graph --> Pair
    TS --> Pair
    Vector --> Pair
```

## 05. Plan to build

1. Prioritize drivers, licensing, test environment and demand.
2. Implement family/provider profiles and data-preservation rules.
3. Implement compatible pair workflows with model-specific tests.
4. Publish exact support/limitation matrix.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| NoSQL Phase 2: document and key-value databases | [01-document-and-key-value.md](01-document-and-key-value.md) |
| NoSQL Phases 3–5: graph, wide-column, search and analytics | [02-wide-search-graph.md](02-wide-search-graph.md) |
| NoSQL Phases 6–7: time-series and multi-model; retained vector backlog | [03-time-series-and-vector.md](03-time-series-and-vector.md) |

The [connector catalog](../CONNECTOR-CATALOG.md) contains candidate products and intake policy.

## 07. Testing

Use provider-specific containers/environments. Test identity, pagination, consistency, TTL/revision, partition scan, graph direction, analyzers, retention, vectors, rate limits, large records, cancellation and pair migration.

## 08. Deployment

Document per-provider license, network/TLS, API quotas, retention, cloud region/cost and data residency. Do not send records to embedding/telemetry services without explicit operator configuration.

## Work in every project folder

| Folder | Phase 08 responsibility |
|---|---|
| `backend/` | Provider options, capability profiles, safe API validation. |
| `cli/` | Connector diagnostics and profile/mapping validation. |
| `docs/` | Exact API/model semantics, version and support guides. |
| `engine/` | Family adapters, cursor/writer implementations and pair rules. |
| `frontend/` | Family-specific mapping controls and loss preview. |
| `desktop/` | Same API-driven connector and migration workflows. |
| `todos/` | Provider intake, test evidence, licensing blockers and pair status. |

## Exit criteria

Every supported connector and pair has model-specific integration evidence; the app rejects unsupported combinations clearly.
