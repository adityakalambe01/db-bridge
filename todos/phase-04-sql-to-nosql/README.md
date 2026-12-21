# Phase 04 — SQL-to-NoSQL

**Status:** Completed. Both feature checklists and Docker-backed SQL-to-MongoDB pair integration tests passed.

## 01. What we will do

Migrate relational sources to document targets, initially PostgreSQL/MySQL/SQLite to MongoDB, with explicit relationship and document-shape policies.

## 02. How to implement it

Map tables to collections and columns to document paths. Require user-selected embedding/reference/junction strategies. Stream and bulk-write with deterministic IDs, explicit duplicate policy and validation.

## 03. Why this is needed

Foreign keys, joins and relational uniqueness do not translate automatically into nested documents. Embedding changes consistency and size semantics.

## 04. Architecture

```mermaid
flowchart LR
    SQL[Relational schema and rows] --> Mapper[User-defined table/field map]
    Relations[Embedding/reference rules] --> Mapper
    Mapper --> Transform[Document transformation]
    Transform --> Mongo[MongoDB bulk writer]
    Transform --> Warnings[Loss and size report]
```

## 05. Plan to build

1. Define mapping model and preview.
2. Plan relationships, IDs, cycles and fan-out.
3. Implement bounded writer, retries, validation and source-pair tests.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| Table/field mapping and relationship policy | [01-mapping-and-relationships.md](01-mapping-and-relationships.md) |
| MongoDB document loading, pair tests and validation | [02-loading-and-validation.md](02-loading-and-validation.md) |

Use the child checklists as task source; update phase and master statuses only after all supported pairs pass.

## 07. Testing

Cover 1:1, 1:N and M:N, cycles, nested values, null/missing, IDs, document-size/fan-out limits and partial bulk failures. Integration-test every initial relational source and verify resumed jobs do not duplicate data.

## 08. Deployment

Require destination allowlist, TLS where supported, explicit overwrite policy, bounded bulk size and per-job limits. No external hosted database is mandatory.

## Work in every project folder

| Folder | Phase 04 responsibility |
|---|---|
| `backend/` | Mapping validation, preview, warning confirmation and job APIs. |
| `cli/` | Config-driven SQL-to-document preview/run/report. |
| `docs/` | Relationship and embedding tradeoffs per tested pair. |
| `engine/` | Relation planner, document transformer, BSON types and bulk semantics. |
| `frontend/` | Mapping editor and explicit relationship choices/warnings. |
| `desktop/` | Same migration flow via API without renderer secrets. |
| `todos/` | Pair-by-pair status and tested limitations. |

## Exit criteria

Every source field/relation is mapped, preserved, or explicitly excluded; all three initial SQL-to-Mongo pairs pass end-to-end tests.
