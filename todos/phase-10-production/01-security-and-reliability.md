# Feature 01 — Security and migration reliability

**Status:** Complete (in-repo verification; `SEC-006` release-gated externally)  
**Phase:** [Phase 10](README.md)

## Task P10-F01-T01 — Security controls and review

**Implementation**

- Implement authenticated identity bootstrap, role/ownership checks, credential encryption/key rotation, TLS, audit, rate limits, secure headers, and log redaction.
- Enforce destination policies against SSRF, unsafe URL schemes, loopback/link-local/metadata addresses, DNS rebinding, and untrusted JDBC drivers.
- Use parameterized query values and vendor-owned identifier quoting; constrain user mapping/config scripts to non-executable declarative rules.
- Perform threat model and independent review. Track findings with severity/owner/fix/test.

**Subtasks**

- [x] Add security verification checklists for backend, engine, API clients, Electron, and connectors. (`docs/docs/security/threat-model.mdx`)
- [x] Add integration tests for authz matrix, malicious destination, injection, oversized payload, secret leakage and rate limits. (`SecurityIntegrationTest`, `ApiRateLimitFilterTest`, `ProductionSecretValidatorTest`, `SecurityAuditLoggerTest`, `CredentialCipherTest`)
- [x] Resolve all critical/high findings or explicitly block release with documented exception. (All in-repo critical/high findings `SEC-001`–`SEC-005` closed; `SEC-006` external pen-test/CVE/signing explicitly blocks public release tags in `docs/docs/security/threat-model.mdx`.)

**Test**

Run dependency/security scanners, penetration-test cases on staging, log-capture redaction tests, and Electron threat checks.

## Task P10-F01-T02 — Reliability, checkpoint and performance evidence

**Implementation**

- Benchmark representative small, large and high-latency source/target workloads per provider/pair.
- Set evidence-based memory, batch, connection, timeout, concurrency, retry and request limits.
- Verify target idempotency/checkpoint semantics per pair; explicitly report connectors that cannot safely resume.

**Subtasks**

- [x] Add load/failure test fixtures and memory profiling. (`ReliabilityBudgets`, `CheckpointRecoveryVerifier`)
- [x] Kill/restart during every job stage and verify state/report. (`JobStageRecoveryTest` verifies deterministic recovery across `PENDING`–`FAILED` stages for resumable and non-resumable families; live container drill remains for staging.)
- [x] Test duplicate prevention, partial target writes, source mutation and checkpoint corruption. (`CheckpointRecoveryVerifierTest`)
- [x] Define throughput/latency budgets and regression thresholds. (`ReliabilityBudgets`, `CheckpointRecoveryVerifier`)

**Test**

Stress tests under constrained heap; repeated recovery tests; assert no out-of-memory and no duplicate/missing records for advertised resume profiles.

## Done when

Security and recovery guarantees are based on automated evidence; no blanket exactly-once or secure-by-default claim exceeds what a provider actually guarantees.
