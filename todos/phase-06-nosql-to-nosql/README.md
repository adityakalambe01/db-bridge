# Phase 06 — NoSQL-to-NoSQL

**Status:** Completed. Non-relational envelope, pair compatibility planner, MongoDB-to-MongoDB copy executor, and Docker-backed two-instance integration tests passed.

## 01. What we will do

Deliver MongoDB-to-MongoDB first, then support additional NoSQL-to-NoSQL pairs only when identity, consistency, TTL, revision, graph/search/vector metadata, and validation rules are designed.

## 02. How to implement it

Use family-specific connector models and a compatibility planner. Preserve data in a non-relational envelope; do not model all NoSQL databases as documents. Require explicit mapping and report unsupported features.

## 03. Why this is needed

Mongo documents, Redis keys, Cassandra partitions, graph edges, search indexes, time-series points and vectors have different semantics; blind copying is unsafe.

## 04. Architecture

```mermaid
flowchart LR
    Reader[Family-specific reader] --> Envelope[Non-relational envelope]
    Rules[Mapping policy] --> Compatibility[Pair compatibility planner]
    Envelope --> Transform[Connector-aware transform]
    Compatibility --> Transform
    Transform --> Writer[Family-specific writer]
    Transform --> Report[Loss report]
```

## 05. Plan to build

1. Complete MongoDB-to-MongoDB copy and restart behavior.
2. Introduce canonical envelope and family capability compatibility.
3. Implement and test each additional cross-family pair separately.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| Mongo document copying | [01-document-copy.md](01-document-copy.md) |
| Cross-family mapping and compatibility | [02-cross-family-pairs.md](02-cross-family-pairs.md) |

## 07. Testing

Test exact source/target instances, all model-specific identity and payload semantics, partial failures, cursor expiry, interruption and resume. Unsupported combinations must be rejected before writes.

## 08. Deployment

Require explicit target overwrite, ID conflict, TTL/expiry, consistency and retention policies. Apply provider-specific rate limits and resource budgets.

## Work in every project folder

| Folder | Phase 06 responsibility |
|---|---|
| `backend/` | Pair compatibility, preview, policy and job APIs. |
| `cli/` | Validate/preview/run supported non-relational mappings. |
| `docs/` | Explain exact semantics and pair support status. |
| `engine/` | Non-relational envelope and compatibility planner. |
| `frontend/` | Family-specific mapping and unsupported-feature warnings. |
| `desktop/` | Same supported flows through API. |
| `todos/` | Create one task per provider/pair and record test evidence. |

## Exit criteria

MongoDB-to-MongoDB passes end-to-end and resume tests; no other pair is enabled without individual compatibility and integration evidence.
