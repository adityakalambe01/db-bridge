# Phase 05 — NoSQL-to-SQL

**Status:** Completed. Profiling, conservative inference, normalization, parameterized SQL loader, API, and Docker-backed MongoDB -> PostgreSQL/MySQL/SQLite integration tests passed.

## 01. What we will do

Migrate heterogeneous document data to relational databases while preserving nested data, missing-vs-null semantics, and fields that do not fit inferred columns.

## 02. How to implement it

Profile documents by sample or full scan, report coverage/confidence, let users choose normalization (JSON/JSONB, flatten, child table, nullable columns, split entities), persist mapping, and stream bounded batches.

## 03. Why this is needed

Document shapes may vary within a collection and change over time. Automatic narrow inference can drop fields or truncate values.

## 04. Architecture

```mermaid
flowchart LR
    Cursor[Document cursor] --> Profile[Shape profile and confidence]
    Profile --> Policy[User normalization policy]
    Policy --> DDL[SQL schema planner]
    Cursor --> Transform[Persisted field mapping]
    DDL --> Writer[Bounded SQL writer]
    Transform --> Writer
    Writer --> Validate[Coverage and consistency report]
```

## 05. Plan to build

1. Add shape profiler and fixed/persisted inference.
2. Implement nested normalization and unknown-field policies.
3. Add target SQL writers and full integration/recovery tests.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| Heterogeneous shape profiling and type inference | [01-profiling-and-inference.md](01-profiling-and-inference.md) |
| Normalization, loading, target pairs and validation | [02-normalization-and-loading.md](02-normalization-and-loading.md) |

Child docs define **Feature → Task → Subtask checklist** and implementation/test details.

## 07. Testing

Test heterogeneous and evolving docs, absent/null, arrays, nested objects, mixed types, ObjectId, Decimal128, dates, binary, duplicate keys, partial failures and resumability. Run MongoDB to each core SQL target.

## 08. Deployment

Bound profile scans and runtime. Show approximate inference explicitly. Configure schema-write privileges and choose whether unknown shapes fail, quarantine, or use explicit JSON fallback.

## Work in every project folder

| Folder | Phase 05 responsibility |
|---|---|
| `backend/` | Profile, mapping, and migration policy APIs/persistence. |
| `cli/` | Inspect/profile, validate config, run and export machine-readable warnings. |
| `docs/` | Inference/normalization policies and tested targets. |
| `engine/` | Shape model, inference, SQL normalizer, stable IDs, unknown-field handling. |
| `frontend/` | Profile confidence, nested mapping and per-field decisions. |
| `desktop/` | Same profile and mapping workflow using secure client APIs. |
| `todos/` | Record target pair test evidence and schema evolution cases. |

## Exit criteria

No discovered source field disappears without explicit user exclusion; each target SQL pair passes migration and data validation tests.
