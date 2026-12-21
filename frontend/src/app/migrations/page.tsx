"use client";

import { useState } from "react";
import {
  cancelMigrationJob,
  getMigrationTiming,
  listMigrationEvents,
  listMigrationJobs,
  type MigrationEvent,
  type MigrationJob,
  type MigrationTiming
} from "./migration-client";

export default function MigrationsPage() {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [jobs, setJobs] = useState<MigrationJob[]>([]);
  const [selectedTiming, setSelectedTiming] = useState<MigrationTiming | null>(null);
  const [selectedEvents, setSelectedEvents] = useState<MigrationEvent[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  async function refreshJobs() {
    setError(null);
    setLoading(true);
    try {
      setJobs(await listMigrationJobs(username, password));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load migrations.");
    } finally {
      setLoading(false);
    }
  }

  async function inspectJob(jobId: string) {
    setError(null);
    try {
      const [timing, events] = await Promise.all([
        getMigrationTiming(username, password, jobId),
        listMigrationEvents(username, password, jobId)
      ]);
      setSelectedTiming(timing);
      setSelectedEvents(events);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load job details.");
    }
  }

  async function cancelJob(jobId: string) {
    setError(null);
    try {
      await cancelMigrationJob(username, password, jobId);
      await refreshJobs();
      await inspectJob(jobId);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to cancel job.");
    }
  }

  return (
    <main style={{ maxWidth: 960, margin: "2rem auto", padding: "0 1rem" }}>
      <h1>SQL Migrations</h1>
      <p>Live migration job status, elapsed timing, and redacted lifecycle events from the API.</p>

      <div style={{ display: "flex", gap: "0.5rem", marginBottom: "1rem" }}>
        <input
          placeholder="Username"
          value={username}
          onChange={(e) => setUsername(e.target.value)}
        />
        <input
          placeholder="Password"
          type="password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
        <button onClick={refreshJobs} disabled={loading || !username || !password}>
          {loading ? "Loading..." : "Load jobs"}
        </button>
      </div>

      {error && <p role="alert" style={{ color: "#b91c1c" }}>{error}</p>}

      <section>
        <h2>Jobs ({jobs.length})</h2>
        {jobs.length === 0 ? (
          <p>No migration jobs loaded.</p>
        ) : (
          <ul>
            {jobs.map((job) => (
              <li key={job.id} style={{ marginBottom: "0.75rem" }}>
                <strong>{job.status}</strong> — {job.id}
                {job.dryRun ? " (dry-run)" : ""} | Processed:{" "}
                {job.processedRecords} /{" "}
                {job.totalRecords === null ? "Unknown" : job.totalRecords} | Failed:{" "}
                {job.failedRecords}{" "}
                <button onClick={() => inspectJob(job.id)}>Inspect</button>{" "}
                {!["COMPLETED", "COMPLETED_WITH_WARNINGS", "FAILED", "CANCELLED"].includes(job.status) && (
                  <button onClick={() => cancelJob(job.id)}>Cancel</button>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>

      {selectedTiming && (
        <section style={{ marginTop: "1.5rem" }}>
          <h2>Timing ({selectedTiming.jobId})</h2>
          <p>
            Elapsed: {selectedTiming.elapsedMillis} ms | Rate:{" "}
            {selectedTiming.recordsPerSecond ?? "N/A"} rec/s | ETA:{" "}
            {selectedTiming.etaAvailable
              ? `${selectedTiming.estimatedRemainingMillis} ms (${selectedTiming.confidence})`
              : `Unavailable (${selectedTiming.unavailableReason ?? "N/A"})`}
          </p>
        </section>
      )}

      {selectedEvents.length > 0 && (
        <section style={{ marginTop: "1.5rem" }}>
          <h2>Events</h2>
          <ul>
            {selectedEvents.map((ev) => (
              <li key={ev.id}>
                <code>{ev.occurredAt}</code> [{ev.eventType}] {ev.fromStatus ?? ""} →{" "}
                {ev.toStatus ?? ""} {ev.message ?? ""}
              </li>
            ))}
          </ul>
        </section>
      )}
    </main>
  );
}
