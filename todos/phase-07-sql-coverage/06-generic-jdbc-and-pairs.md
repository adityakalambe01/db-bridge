# Feature 06 — Generic JDBC boundaries and pair compatibility

**Status:** Not started  
**Phase:** [Phase 07](README.md)

## Task P07-F06-T01 — Restricted generic JDBC fallback

Allow explicit JDBC URL/driver only for trusted self-host deployments. Provide limited connection and user-configured read/write query support. Do not generate DDL, infer dialect behavior, or promise safe resume for unknown vendors.

**Subtasks**

- [ ] Apply an allowlist for driver class/JDBC URL; prevent unsafe driver loading and file/network access.
- [ ] Limit credentials, query time, result size, memory and privileges.
- [ ] Require a named compatibility profile to enable DDL, type conversion or resume.
- [ ] Return unsupported capability explanations in UI/CLI/API.

**Test:** An unknown JDBC driver must not imply DDL or pair support; test URL restrictions and query timeout.

## Task P07-F06-T02 — Directed SQL pair matrix

- [ ] Define source/target support from declared provider capabilities, not connection success.
- [ ] Add separate tests for schema, types, records, transactions, checkpoints, validation and restart.
- [ ] Exercise lossy conversions and require an explicit operator policy.
- [ ] Keep unsupported pairs disabled with a specific reason.
- [ ] Link each pair's task and evidence from [dependency map](../dependent_features.md).

**Done when**

Generic JDBC remains limited and every enabled source-target direction has matching implementation and integration evidence.
