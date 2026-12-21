# Feature dependencies and parallel work

This file is the **master dependency map** for contributors working in parallel. Phase order in `README.md` is a delivery priority, not an instruction that every task must run sequentially. A task may start when its listed hard dependencies are complete and its interface contract is stable.

## Dependency notation

- **Hard dependency:** the dependent feature cannot be implemented or accepted without this prerequisite.
- **Contract dependency:** work can start with a reviewed/frozen interface, but merge/acceptance needs the dependency implementation.
- **Independent/parallel:** separate module/provider or documentation work can proceed concurrently if shared contracts are not changed without coordination.

Before starting work, announce ownership of task IDs in the issue/PR and avoid simultaneous edits to the same contract, registry, API schema, migration config, or phase tracker.

## Master dependency graph

```mermaid
flowchart TD
    subgraph P01["Phase 01 — Platform foundation"]
        Modules["P01-F01 Module boundaries"]
        Security["P01-F02 Security, CI, Electron shell"]
        Admin["P01-F03 Admin bootstrap and settings"]
    end

    subgraph P02["Phase 02 — Connector platform"]
        SDK["P02-F01 Connector SDK and registry"]
        SQLProviders["P02-F02 Core SQL providers"]
        NoSQLProviders["P02-F02 Core NoSQL providers"]
        Profiles["P02-F03 Connection profiles"]
    end

    subgraph P03["Phase 03 — Engine and persistence"]
        Schema["P03-F01 Canonical schema and types"]
        Executor["P03-F02 Streaming migration executor"]
        Metadata["P03-F03 Migration metadata and history"]
    end

    subgraph Expansion["Phases 07–08 — Connector expansion"]
        SQLExpansion["P07 SQL providers"]
        NoSQLExpansion["P08 NoSQL providers"]
    end

    subgraph Directions["Phases 03–06 — Migration directions"]
        SQLSQL["SQL → SQL"]
        SQLNoSQL["SQL → NoSQL"]
        NoSQLSQL["NoSQL → SQL"]
        NoSQLNoSQL["NoSQL → NoSQL"]
    end

    subgraph P09["Phase 09 — Product clients"]
        API["Versioned API and auth contract"]
        Web["Web client"]
        CLI["CLI client"]
        Desktop["Electron client"]
        HistoryUI["History UI"]
    end

    Release["Phase 10 — Production release gates"]

    Modules --> SDK
    Modules --> Schema
    Modules --> Metadata
    Admin --> Profiles
    Admin --> API
    SDK --> SQLProviders
    SDK --> NoSQLProviders
    SDK --> Profiles
    SDK --> SQLExpansion
    SDK --> NoSQLExpansion
    Schema --> Executor
    SQLProviders --> Executor
    NoSQLProviders --> Executor
    Executor --> SQLSQL
    Executor --> SQLNoSQL
    Executor --> NoSQLSQL
    Executor --> NoSQLNoSQL
    SQLProviders --> SQLSQL
    SQLProviders --> SQLNoSQL
    NoSQLProviders --> SQLNoSQL
    NoSQLProviders --> NoSQLSQL
    NoSQLProviders --> NoSQLNoSQL
    SQLExpansion --> SQLSQL
    SQLExpansion --> SQLNoSQL
    NoSQLExpansion --> NoSQLSQL
    NoSQLExpansion --> NoSQLNoSQL
    Profiles --> Web
    Profiles --> Desktop
    API --> Web
    API --> CLI
    API --> Desktop
    Security --> Desktop
    Executor --> Web
    Executor --> CLI
    Executor --> Desktop
    Metadata --> HistoryUI
    API --> HistoryUI
    SQLSQL --> Release
    SQLNoSQL --> Release
    NoSQLSQL --> Release
    NoSQLNoSQL --> Release
    SQLExpansion --> Release
    NoSQLExpansion --> Release
    Web --> Release
    CLI --> Release
    Desktop --> Release
    HistoryUI --> Release
```

Read top to bottom. Provider teams can work in parallel after the SDK contracts are stable; each migration direction needs the relevant source and target providers plus the shared executor. Web, CLI, and Electron clients can proceed against the versioned API contract. Solid arrows indicate prerequisites; the table below captures provider-specific and contract-first exceptions.

## Dependency table

| Work item | Hard dependency | Can proceed in parallel with |
|---|---|---|
| P01-F01 module boundaries/contracts | None | CI setup, connector intake, docs, threat model |
| P01-F02 CI/Electron foundation | Module layout for final CI wiring | P01-F01 design, database connector research |
| P01-F03 admin bootstrap/settings | Backend module, metadata DB/Flyway, auth design | Connector SPI design |
| P02-F01 connector SDK/registry | P01-F01 public module boundary | Provider-specific driver research and fixtures |
| P02 SQL providers | P02-F01 stable SPI and config schema | Each other, Mongo/NoSQL providers, connection form design |
| P02 NoSQL providers | P02-F01 stable family SPI and config schema | SQL providers; each provider can be owned independently |
| P02-F04 SQL Server/MariaDB and P02-F05 Redis/Cassandra/CouchDB/DynamoDB/Couchbase | P02-F01 provider SPI and validated config contract | Each provider can be implemented and tested independently; MongoDB follows P02-F02 |
| P02-F03 profile persistence | P02-F01 provider config contract; P01-F03 auth | Transient connection-test implementation can start earlier |
| P03-F01 schema/type model | P01-F01 engine boundary and reviewed model contract | Connector teams can map their metadata to a frozen draft |
| P03-F02 streaming executor | P03-F01 model + P02 connector reader/writer contract | Direction transformers can prototype on test fixtures |
| P03-F03 metadata/history | P01-F01 backend/engine contracts and PostgreSQL migration ownership | Connector teams; history UI starts after its API schema is stable |
| SQL-to-SQL pair tasks | P03-F01/F02 + both provider read/write capability tests | Different directed pairs once shared executor API is stable |
| SQL-to-NoSQL pair tasks | P03-F02 + relational source and NoSQL target connectors | NoSQL-to-SQL work if mapping contracts are separate |
| NoSQL-to-SQL pair tasks | P03-F02 + NoSQL source and relational target connectors | SQL-to-NoSQL work if mapping contracts are separate |
| NoSQL-to-NoSQL pair tasks | P03-F02 + source/target family connectors and compatibility policy | Different independently compatible pairs |
| P07 SQL connector expansion | P02-F01 SPI + provider CI contract; type/dialect profile standard | Providers with independent modules and test containers |
| P07-F06 generic JDBC & SQL pair matrix | `SqlDialectProfiles`, `GenericJdbcBoundary`, `SqlPairCompatibilityPlanner` (implemented) | Directed pair suites once both endpoints pass provider integration tests; see [phase-07-sql-coverage/06-generic-jdbc-and-pairs.md](phase-07-sql-coverage/06-generic-jdbc-and-pairs.md) |
| P08 NoSQL connector expansion | P02-F01 family SPI + capability profile standard | Providers from different families |
| P07/P08 individual provider tasks | The relevant SQL dialect or NoSQL model/profile contract | Distinct providers can proceed in parallel; pair enablement still requires both endpoints and the pair-specific migration tests |
| P09 Web connection UI | Auth/API contract + P02-F03 API behavior | CLI/Electron UI implementation |
| P09 CLI | Stable engine use cases or versioned API | Web/Electron client work |
| P09 Electron | P01-F02 secure shell + API/auth contract; P09 shared workflow behavior | CLI and web work, provided no duplicate business logic |
| P09 history charts | P03-F03 persistent events/timing API | Connection forms and migration mapping UI |
| P10 release acceptance | All features/providers/pairs claimed in that release have passed tests | Hardening tasks can begin earlier against completed slices |

## Parallel contributor lanes

Once P02-F01 contracts are reviewed and frozen, these lanes can proceed concurrently:

1. **SQL connector owners:** one provider per contributor (PostgreSQL, MySQL, SQL Server, MariaDB, SQLite, then later catalog entries).
2. **NoSQL connector owners:** one provider/family per contributor (MongoDB, Redis, Cassandra, CouchDB, DynamoDB, Couchbase, then later catalog entries).
3. **Engine owners:** canonical schema/type conversion, executor/checkpointing, validation/reporting. Coordinate public model changes before connector mapping work.
4. **API/security owners:** account bootstrap, credential encryption, connection profile APIs, job/history persistence.
5. **Client owners:** web, CLI, Electron. Build against a versioned API contract; use test fixtures for development but never ship fake backend responses.
6. **Documentation/QA owners:** database guides, matrix generation, fixtures, CI coverage and support evidence.

## Shared-file and merge rules

- Assign one owner for `engine` public SPI and canonical schema while a contract change is in progress.
- A provider contributor owns provider-specific files and tests; do not edit orchestration to add a provider-specific switch.
- Version API/config/schema changes and announce them before parallel client work consumes them.
- Put shared Docker service/test fixtures in a common integration-test module; provider teams contribute separate fixture classes/configs.
- Keep each source/test file at or below 250 lines as required by root `AGENTS.md`.
- Connector support status, pair status, and dependency updates are edited by the task owner with evidence; do not mark a whole category supported because one provider passed.

## When dependencies change

If implementation reveals a new hard dependency, update this file before starting dependent tasks, add the dependency to the relevant feature document, and tell contributors. If work is only a phase ordering or coordination preference, label it as such instead of blocking parallel implementation.
