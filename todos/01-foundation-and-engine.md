# Foundation and migration engine

This plan creates a Java engine independent of Spring controllers. Code examples are architectural guidance, not existing APIs; settle names and package boundaries before writing implementation classes.

## BASE-01 — Establish runnable Maven modules and CI

**Prerequisites:** none.

**Implement**

- Convert the root Maven POM into the reactor parent and add `engine`, `backend`, and `cli` modules. Keep dependencies flowing from backend/CLI to engine, never the reverse.
- Give `engine` a small Java-library POM and package namespaces such as `...engine.model`, `...engine.connector`, `...engine.execution`; keep it free of Spring Web.
- Add a Maven wrapper at the repository root or document and test the existing backend wrapper usage consistently.
- Add GitHub Actions for Java 21 Maven tests, frontend lint/typecheck/build, and docs build. Cache dependencies and fail on any failing step.
- Add architecture boundary tests or a dependency rule preventing engine imports from Spring and connector-specific implementation packages.

**Tests / acceptance**

- `mvn -B verify` from root builds all modules.
- Backend, frontend, and docs checks pass in CI from a clean checkout.
- Verify engine dependency tree contains no `spring-boot-starter-web*`.

## BASE-02 — Define migration domain model and canonical schema

**Prerequisites:** `BASE-01`.

**Implement**

- Model database family, namespace, table/collection, field/column, logical type, nullability, default, keys, indexes, constraints, and relationship metadata.
- Represent nested document fields and arrays without coercing them into relational columns.
- Include vendor-specific metadata in a typed or structured extension that survives round trips.
- Define immutable migration configuration, mapping rules, warnings, loss assessments, progress, checkpoint, validation result, and report values.
- Keep secrets out of schema/config objects that may be serialized to browser responses or logs.

**Tests / acceptance**

- Unit tests serialize/deserialize representative relational and nested-document schemas without losing metadata.
- Test nullability, missing-vs-null document fields, arrays, nested objects, large numeric/decimal metadata, and vendor extensions.
- Verify conversion warnings can identify unsupported constructs without discarding them.

## BASE-03 — Define typed connector contracts and capability model

**Prerequisites:** `BASE-02`.

**Implement**

- Use separate SQL and document/key-value interfaces where operations truly differ, sharing only common lifecycle/capability abstractions.
- Define explicit connector operations: type identity, capabilities, connection validation, database/schema discovery, metadata discovery, bounded reader creation, writer creation, and resource cleanup.
- Make reads cursor/iterator based and writes batch-oriented; define transaction and idempotency behavior per connector.
- Model capabilities (read, write, schema DDL, indexes, transactions, bulk operations, pagination/cursors, change tracking) as truthful declarations.
- Return typed errors with safe diagnostics; redact credentials and sampled values.

**Tests / acceptance**

- Contract tests use fake test implementations only to verify contract semantics, not to claim real database support.
- Test resource closure on success, failure, cancellation, and partial startup.
- Test a connector cannot claim a capability it has not implemented through registry validation.

## BASE-04 — Implement connector registry and capability validation

**Prerequisites:** `BASE-03`.

**Implement**

- Use Java `ServiceLoader` or the project’s dependency-injection approach to discover connector implementations without editing orchestration code.
- Reject duplicate connector IDs and invalid descriptors at startup with actionable errors.
- Provide lookup by stable connector ID and capability query.
- Make optional drivers isolated so installing one connector does not force unused drivers into every runtime if packaging strategy allows.

**Tests / acceptance**

- Registry discovers a connector from a test provider.
- Duplicate ID, absent provider, and invalid capabilities fail explicitly.
- Adding a test connector does not require changing migration orchestration or switch statements.

## BASE-05 — Implement type mapping, schema conversion, and loss reporting

**Prerequisites:** `BASE-02`, `BASE-03`.

**Implement**

- Build a source-type/target-type mapping registry keyed by database type and native type.
- Convert columns/fields, defaults, generated keys, constraints, indexes, and relationships only when the target can represent them.
- Produce structured warnings for narrowing, precision loss, timezone changes, unsupported indexes/constraints, and required user decisions.
- Require explicit policy for potentially lossy conversions; never silently cast, omit, truncate, or drop data.
- Generate target DDL only through safe, connector-owned identifier quoting and parameter-safe metadata handling; do not concatenate user-supplied SQL identifiers unsafely.

**Tests / acceptance**

- Table-driven unit tests cover numeric overflow/precision, temporal zones, binary, text, nulls, booleans, arrays, JSON, generated values, and unsupported types.
- Assert lossy mappings fail or produce a required confirmation rather than silently proceeding.
- Verify identifier quoting for reserved words and special characters per dialect.

## BASE-06 — Implement streaming data pipeline and transformation layer

**Prerequisites:** `BASE-03`, `BASE-05`.

**Implement**

- Define a bounded batch pipeline: source reader -> mapping/transform -> target writer; avoid loading complete tables/collections into memory.
- Keep transformations deterministic and type checked. Provide built-in field rename, cast-with-policy, default, filter, and nested-field mapping operations.
- Enforce maximum batch size, record size, and transformation resource limits.
- Treat user-authored scripts as out of scope until an isolated sandbox exists; never evaluate arbitrary scripts in the backend JVM.
- Preserve per-record error context with redaction and configurable fail/skip/quarantine policy. Do not silently drop records.

**Tests / acceptance**

- Unit tests verify transforms, missing/null distinctions, filtering counts, deterministic results, and errors.
- Streaming test processes a generated large input while asserting bounded in-flight batches.
- Test cancellation closes cursors and does not leave an unbounded queue.

## BASE-07 — Implement migration orchestration, checkpointing, and cancellation

**Prerequisites:** `BASE-04`, `BASE-06`.

**Implement**

- Define migration job state transitions, validated configuration snapshot, selected entities, batch size, and execution policies.
- Persist job state and per-entity checkpoints in PostgreSQL using Flyway migrations; never store source/target passwords in plaintext.
- Make checkpoints connector-specific: use stable keyset/cursor positions where safe, otherwise declare resumability unsupported.
- Require target idempotency strategy for resume (upsert/key mapping, staging table, or safe replay proof). Do not promise exactly-once semantics by default.
- Implement cancellation, retryable vs terminal errors, bounded retries with backoff, and concurrent-job limits.
- Emit progress events from persisted state, not inferred/fake UI counters.

**Tests / acceptance**

- Test job state machine transitions and illegal transitions.
- Integration test interruption and restart at a committed batch without duplicate records.
- Test cancellation, transient failure retry, permanent failure, checkpoint corruption, and non-resumable connector behavior.

## BASE-08 — Implement validation and migration reports

**Prerequisites:** `BASE-07`.

**Implement**

- Offer validation levels: counts, key coverage/uniqueness, selected field comparisons, null/missing checks, and relational integrity when supported.
- Use streaming hashes or chunked comparison for large datasets; document any probabilistic checks and never present them as exact validation.
- Generate immutable reports with source/target identifiers (not credentials), time, duration, processed/succeeded/skipped/failed counts, warnings, and validation details.
- Export JSON and CSV with correct escaping and size limits.

**Tests / acceptance**

- Test count mismatches, duplicate/missing keys, null handling, decimal/date conversion, and failed rows.
- Test report JSON/CSV escaping, large exports, and sensitive-value redaction.
- Ensure a validation failure changes job/report status and is visible to API/UI.
