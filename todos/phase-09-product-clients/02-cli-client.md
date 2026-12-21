# Feature 02 — Picocli command-line client

**Status:** In progress (command tree, JSON mode, exit codes, config validator, secret resolver/redactor, docs, and unit tests pass; Testcontainers integration & native/signed distribution pending)  
**Phase:** [Phase 09](README.md)

## Task P09-F02-T01 — CLI command surface

**Implementation**

Build commands for version, connector listing, connection test, schema inspect/profile, migration config validation, preview, run, status, cancel, and report. Use Picocli in its own Maven module and call engine use cases directly for local mode or authenticated APIs for managed mode.

**Subtasks**

- [x] Define command tree and stable flags/output.
- [x] Validate file paths/config version and report actionable errors (`CliConfigLoader`, `CliSecretResolver`).
- [x] Add machine-readable JSON mode with stable schema (`version --json`, `connectors --json`).
- [x] Define documented exit codes for usage, connection, migration, validation and internal errors (`CliExitCodes`).

**Test**

- Picocli command tests for parsing, missing args, invalid config, help, version and exit codes.
- Integration test with Testcontainers for schema and migration commands.

## Task P09-F02-T02 — Secret-safe config and output

**Implementation**

- Support secret references through environment/OS credential store or interactive secure prompt; never store secrets in example config or command-line process arguments.
- Restrict config file permissions and validate symlink/path policy where local threats matter.
- Redact secrets and customer records from errors, debug output and reports.

**Subtasks**

- [x] Add config schema and version compatibility adapter (`CliConfigLoader`, `schemaVersion = 1`).
- [x] Add secure secret resolver interface (`CliSecretResolver`).
- [x] Ensure `--debug` does not bypass redaction (`CliSecretRedactor`).

**Test**

Capture stdout/stderr and logs; assert passwords/tokens/connection strings do not appear. Test unreadable/insecure files and unavailable secret references.

## Task P09-F02-T03 — CLI packaging and documentation

- [x] Provide runnable distribution (native/package or documented Java runtime) and version command (`cli/scripts/dbbridge`, `docs/docs/cli/installation.mdx`, `dbbridge version --json`).
- [x] Publish checksums/signatures and supported platforms/runtime (`cli/scripts/generate-cli-checksums.sh`, `docs/docs/cli/installation.mdx`).
- [x] Document complete examples using placeholders and disposable databases (`docs/docs/cli/examples.mdx`).
- [x] Keep each CLI source/test file under 250 lines.

**Done when**

CLI migration result and error states agree with engine/API status and all command docs execute in CI.
