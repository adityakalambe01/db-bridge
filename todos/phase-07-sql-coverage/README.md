# Phase 07 — SQL connector coverage expansion

**Status:** Not started. The candidate catalog is broad and non-exhaustive; feature files divide provider families.

## 01. What we will do

Expand SQL coverage across relational derivatives, embedded systems, enterprise products, analytical databases, warehouses, and query engines.

## 02. How to implement it

Prioritize by driver maintenance, licensing, test availability, demand, and semantics. Reuse shared JDBC transport only where valid; build provider/dialect capability profiles and verify every product independently. Generic JDBC is limited, not universal support.

## 03. Why this is needed

SQL syntax does not guarantee common data types, metadata, transaction behavior, DDL, or bulk loading. Separate tested provider profiles prevent false compatibility claims.

## 04. Architecture

```mermaid
flowchart TD
    SPI[Connector SPI] --> JDBC[Shared JDBC transport where valid]
    JDBC --> Dialect[Provider dialect/capability profile]
    Dialect --> OLTP[Relational OLTP]
    Dialect --> Embedded[Embedded]
    Dialect --> Warehouse[Analytics / warehouse]
    Dialect --> Test[Versioned compatibility suite]
```

## 05. Plan to build

1. Evaluate driver/license/testability for each candidate.
2. Deliver prioritized relational providers, then embedded/analytical/warehouse profiles.
3. Add pair compatibility and end-to-end migration tests.
4. Publish version/capability status with unsupported behaviors.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| Open-source and compatible relational systems | [01-open-relational.md](01-open-relational.md) |
| Commercial/enterprise relational systems | [02-enterprise-relational.md](02-enterprise-relational.md) |
| Analytical, warehouse, query engines and generic JDBC | [03-analytics-and-generic-jdbc.md](03-analytics-and-generic-jdbc.md) |

The complete candidate list is in [connector catalog](../CONNECTOR-CATALOG.md).

## 07. Testing

Run provider contract, version-specific integration, TLS/auth, schema/type/read/write, transaction, paging and error tests. Test every advertised directed pair. Mark manual vendor tests separately from CI evidence.

## 08. Deployment

Document driver licenses, image/runtime dependencies, cloud region/cost, TLS, staging/bulk-load and native driver requirements. Ship only drivers needed for enabled profiles.

## Work in every project folder

| Folder | Phase 07 responsibility |
|---|---|
| `backend/` | Expose provider versions, capabilities and compatibility choices. |
| `cli/` | Add diagnostics and report unsupported operation details. |
| `docs/` | Provider guides, exact tested versions and limitations. |
| `engine/` | Dialect profiles, JDBC limits and compatibility planner. |
| `frontend/` | Offer only tested provider capabilities. |
| `desktop/` | Same profile-driven connection and migration options. |
| `todos/` | Track vendor intake, provider tasks, pair statuses and evidence. |

## Exit criteria

Every catalog entry has a status and rationale. No database or pair is described as supported based on JDBC connection alone.
