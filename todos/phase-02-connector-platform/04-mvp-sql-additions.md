# Feature 04 — SQL MVP additions: SQL Server and MariaDB

**Status:** Not started  
**Phase:** [Phase 02](README.md)  
**Track:** SQL Phase 1 in [connector catalog](../CONNECTOR-CATALOG.md)

## Task P02-F04-T01 — Microsoft SQL Server provider

**Implementation**

- Select and pin the Microsoft JDBC driver; verify redistribution, supported Java, and test-server version.
- Implement server/database/schema discovery, tables/columns, keys, indexes, constraints, identity/computed columns and supported metadata.
- Support bounded reads/writes, prepared parameters, transaction boundaries, paging, resource closure, TLS and authentication modes.
- Preserve native SQL Server types and report unsupported spatial/CLR/temporal constructs rather than coercing silently.

**Subtasks**

- [ ] Add validated connection fields: host, port, database/catalog, schema, auth mode, username/password or secret ref, TLS/encryption/trust settings, timeouts and provider options.
- [ ] Implement dialect-owned identifier quoting and SQL Server paging/read strategy.
- [ ] Declare DDL, transaction, bulk, checkpoint and validation capabilities separately.
- [ ] Add documented least-privilege requirements.

**Test**

- Extend `ConnectorProviderContractTest` with SQL Server container operations and run connection, discovery, bounded read/write, typed-error, and cleanup checks.
- Container/vendor-backed discovery and read/write with identity, computed values, `uniqueidentifier`, decimal/date/time types, reserved names, composite keys, permissions, TLS and interrupted reads.
- Test that unsupported provider-specific types return structured warnings/errors.

## Task P02-F04-T02 — MariaDB provider

**Implementation**

- Select MariaDB Java Client or Connector/J only after protocol, license, and compatibility review.
- Treat MariaDB as its own dialect/profile; do not inherit MySQL capabilities without tests.
- Implement metadata, bounded read/write, schema/type handling, session SQL mode, charset/collation and transaction behavior.

**Subtasks**

- [ ] Add MariaDB-specific connector ID/config schema and driver dependency.
- [ ] Validate TLS mode and server options with provider-specific names.
- [ ] Add MariaDB profile to registry and capability catalogue.

**Test**

- Extend `ConnectorProviderContractTest` with MariaDB container operations; do not assume the MySQL contract run covers MariaDB semantics.
- Test MariaDB server versions, type metadata, generated columns, collations/Unicode, SQL mode, transactions, duplicate policy, TLS and permissions.
- Differential test overlapping MySQL behavior without assuming full equivalence.

## Task P02-F04-T03 — Publish profiles

- [ ] Add SQL Server and MariaDB provider version/capability docs.
- [ ] Add the providers to connection selectors only after connection/discovery/write tests pass.
- [ ] Do not enable a migration pair until Phase 03 pair tests pass.
