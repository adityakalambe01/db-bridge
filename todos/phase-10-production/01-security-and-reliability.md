# Feature 01 — Security and migration reliability

**Status:** Not started  
**Phase:** [Phase 10](README.md)

## Task P10-F01-T01 — Security controls and review

**Implementation**

- Implement authenticated identity bootstrap, role/ownership checks, credential encryption/key rotation, TLS, audit, rate limits, secure headers, and log redaction.
- Enforce destination policies against SSRF, unsafe URL schemes, loopback/link-local/metadata addresses, DNS rebinding, and untrusted JDBC drivers.
- Use parameterized query values and vendor-owned identifier quoting; constrain user mapping/config scripts to non-executable declarative rules.
- Perform threat model and independent review. Track findings with severity/owner/fix/test.

**Subtasks**

- [ ] Add security verification checklists for backend, engine, API clients, Electron, and connectors.
- [ ] Add integration tests for authz matrix, malicious destination, injection, oversized payload, secret leakage and rate limits.
- [ ] Resolve all critical/high findings or explicitly block release with documented exception.

**Test**

Run dependency/security scanners, penetration-test cases on staging, log-capture redaction tests, and Electron threat checks.

## Task P10-F01-T02 — Reliability, checkpoint and performance evidence

**Implementation**

- Benchmark representative small, large and high-latency source/target workloads per provider/pair.
- Set evidence-based memory, batch, connection, timeout, concurrency, retry and request limits.
- Verify target idempotency/checkpoint semantics per pair; explicitly report connectors that cannot safely resume.

**Subtasks**

- [ ] Add load/failure test fixtures and memory profiling.
- [ ] Kill/restart during every job stage and verify state/report.
- [ ] Test duplicate prevention, partial target writes, source mutation and checkpoint corruption.
- [ ] Define throughput/latency budgets and regression thresholds.

**Test**

Stress tests under constrained heap; repeated recovery tests; assert no out-of-memory and no duplicate/missing records for advertised resume profiles.

## Done when

Security and recovery guarantees are based on automated evidence; no blanket exactly-once or secure-by-default claim exceeds what a provider actually guarantees.
