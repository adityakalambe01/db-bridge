# Architecture

## Goals

- Keep migration logic independent of Spring Web.
- Support SQL and NoSQL systems through an explicit connector contract.
- Stream records in bounded batches.
- Preserve source metadata and report unsupported target features.
- Store credentials encrypted and never expose them to frontend clients.

## Modules

### Engine

The engine is a Java library containing canonical schemas, connector abstractions, extraction/loading interfaces, transformations, validation, checkpoints, and reporting.

### Backend

The Spring Boot application provides REST APIs, authentication, authorization, metadata persistence, SSE progress, and background job integration. It delegates migration behavior to the engine.

### Frontend

The Next.js application provides connection management, migration configuration, visual mapping, execution monitoring, and reports.

### CLI

The CLI uses the same engine directly and can operate against engine configuration files without Spring.

### Desktop

The planned Electron desktop client is a client of the backend API, not a second migration engine. Its renderer must use a narrow preload bridge with context isolation, sandboxing, and Node integration disabled. Database credentials must not be exposed to renderer JavaScript or stored in renderer storage.

## Connector contract

Connectors declare capabilities explicitly and implement:

- connection testing
- schema discovery
- bounded data reading
- bounded data writing
- database-specific metadata conversion

Connector implementations must not require changes to central orchestration code.

The connector catalog is maintained in `todos/CONNECTOR-CATALOG.md`. It is a non-exhaustive candidate list; third-party and future database systems enter through the connector SDK, capability profile, and integration-test process.

## Data model

The canonical schema preserves tables/collections, fields, nested structures, keys, indexes, constraints, defaults, relationships, and database-specific metadata. Conversion warnings and loss assessments are first-class results.

## Execution

Migration jobs read source batches, transform records, write target batches, persist checkpoints, and emit progress and validation events. A migration must be resumable without blindly duplicating prior writes.
