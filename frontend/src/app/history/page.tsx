"use client";

import { useState } from "react";
import { Activity, Clock, Loader2, RefreshCw, Trash2 } from "lucide-react";
import { AppShell } from "@/components/app-shell";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input, Select } from "@/components/ui/input";
import {
  deleteMigrationJob,
  getMigrationTiming,
  listMigrationEvents,
  listMigrationJobs,
  type MigrationEvent,
  type MigrationJob,
  type MigrationJobStatus,
  type MigrationTiming,
} from "../migrations/migration-client";

const STATUS_OPTIONS: Array<"ALL" | MigrationJobStatus> = [
  "ALL", "CREATED", "QUEUED", "RUNNING", "VALIDATING",
  "COMPLETED", "COMPLETED_WITH_WARNINGS", "FAILED", "CANCELLED",
];

function statusVariant(status: MigrationJobStatus) {
  if (status === "COMPLETED") return "success" as const;
  if (status === "COMPLETED_WITH_WARNINGS") return "warning" as const;
  if (status === "FAILED") return "destructive" as const;
  if (status === "CANCELLED") return "outline" as const;
  return "default" as const;
}

function formatDuration(ms: number | null) {
  if (ms === null || !Number.isFinite(ms)) return "—";
  if (ms < 1000) return `${ms} ms`;
  return `${(ms / 1000).toFixed(2)} s`;
}

export default function MigrationHistoryPage() {
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");
  const [jobs, setJobs] = useState<MigrationJob[]>([]);
  const [statusFilter, setStatusFilter] = useState<"ALL" | MigrationJobStatus>("ALL");
  const [search, setSearch] = useState("");
  const [selectedTiming, setSelectedTiming] = useState<MigrationTiming | null>(null);
  const [selectedEvents, setSelectedEvents] = useState<MigrationEvent[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  async function loadHistory() {
    setError("");
    setMessage("");
    setLoading(true);
    try {
      const loaded = await listMigrationJobs(username, password);
      setJobs(loaded);
      setMessage(`Loaded ${loaded.length} migration jobs.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load migration history.");
    } finally {
      setLoading(false);
    }
  }

  async function inspect(jobId: string) {
    setError("");
    try {
      const [timing, events] = await Promise.all([
        getMigrationTiming(username, password, jobId),
        listMigrationEvents(username, password, jobId),
      ]);
      setSelectedTiming(timing);
      setSelectedEvents(events);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load job details.");
    }
  }

  async function remove(jobId: string) {
    if (!window.confirm(`Delete migration job ${jobId} and its history metadata?`)) return;
    setError("");
    try {
      await deleteMigrationJob(username, password, jobId);
      setJobs((current) => current.filter((job) => job.id !== jobId));
      if (selectedTiming?.jobId === jobId) {
        setSelectedTiming(null);
        setSelectedEvents([]);
      }
      setMessage(`Deleted migration job ${jobId}.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not delete migration job.");
    }
  }

  const query = search.trim().toLowerCase();
  const filtered = jobs.filter((job) => {
    if (statusFilter !== "ALL" && job.status !== statusFilter) return false;
    if (!query) return true;
    return (
      job.id.toLowerCase().includes(query) ||
      job.definitionId.toLowerCase().includes(query) ||
      job.status.toLowerCase().includes(query)
    );
  });

  return (
    <AppShell>
      <div className="space-y-6">
        <header>
          <h1 className="text-2xl font-semibold tracking-tight">Migration History</h1>
          <p className="mt-1 text-sm text-muted-text">
            Persisted runs, elapsed durations, record totals, and redacted lifecycle events.
          </p>
        </header>

        <Card>
          <CardContent className="flex flex-wrap gap-3 p-4">
            <Input className="max-w-[180px]" placeholder="Username" value={username} onChange={(e) => setUsername(e.target.value)} />
            <Input className="max-w-[220px]" type="password" placeholder="Password" value={password} onChange={(e) => setPassword(e.target.value)} />
            <Button variant="secondary" onClick={loadHistory} disabled={loading || !username || !password}>
              {loading ? <Loader2 className="h-4 w-4 animate-spin" /> : <RefreshCw className="h-4 w-4" />}
              Load history
            </Button>
            <Select
              className="max-w-[200px]"
              aria-label="Filter by status"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as "ALL" | MigrationJobStatus)}
            >
              {STATUS_OPTIONS.map((status) => (
                <option key={status} value={status}>
                  {status === "ALL" ? "All statuses" : status}
                </option>
              ))}
            </Select>
            <Input
              className="max-w-[220px]"
              placeholder="Search ID or definition..."
              aria-label="Search history"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </CardContent>
        </Card>

        {error && (
          <p role="alert" className="rounded-md border border-red-800/50 bg-red-950/20 px-4 py-2 text-sm text-red-500">
            {error}
          </p>
        )}
        {message && (
          <p role="status" className="rounded-md border border-strong bg-card px-4 py-2 text-sm text-secondary">
            {message}
          </p>
        )}

        <Card>
          <CardHeader>
            <CardTitle>Jobs ({filtered.length})</CardTitle>
          </CardHeader>
          <CardContent className="overflow-x-auto">
            {filtered.length === 0 ? (
              <p className="text-sm text-muted-text">No matching migration jobs.</p>
            ) : (
              <table className="w-full border-collapse text-left text-xs">
                <thead>
                  <tr className="border-b border-subtle text-[11px] uppercase tracking-wider text-faint">
                    <th className="py-2 pr-3 font-medium">Job ID</th>
                    <th className="py-2 pr-3 font-medium">Status</th>
                    <th className="py-2 pr-3 font-medium">Processed / Total</th>
                    <th className="py-2 pr-3 font-medium">Duration</th>
                    <th className="py-2 pr-3 font-medium">Created</th>
                    <th className="py-2 font-medium">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {filtered.map((job) => (
                    <tr key={job.id} className="border-b border-subtle/60 last:border-0">
                      <td className="py-2.5 pr-3 font-mono text-primary">{job.id}</td>
                      <td className="py-2.5 pr-3">
                        <Badge variant={statusVariant(job.status)}>{job.status}</Badge>
                        {job.dryRun && <Badge variant="outline" className="ml-1 text-[10px]">dry-run</Badge>}
                      </td>
                      <td className="py-2.5 pr-3 font-mono text-secondary">
                        {job.processedRecords} / {job.totalRecords === null ? "Unknown" : job.totalRecords}
                      </td>
                      <td className="py-2.5 pr-3 font-mono text-secondary">
                        {formatDuration(job.durationMillis)}
                      </td>
                      <td className="py-2.5 pr-3 font-mono text-faint">{job.createdAt}</td>
                      <td className="py-2.5">
                        <div className="flex gap-1.5">
                          <Button size="sm" variant="outline" onClick={() => inspect(job.id)}>
                            <Activity className="h-3.5 w-3.5" /> Details
                          </Button>
                          <Button size="sm" variant="destructive" onClick={() => remove(job.id)}>
                            <Trash2 className="h-3.5 w-3.5" /> Delete
                          </Button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </CardContent>
        </Card>

        {selectedTiming && (
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2 text-sm">
                <Clock className="h-4 w-4 text-accent-text" />
                Timing ({selectedTiming.jobId})
              </CardTitle>
            </CardHeader>
            <CardContent className="space-y-3 text-xs text-secondary">
              <p>
                Elapsed: <strong>{formatDuration(selectedTiming.elapsedMillis)}</strong> | Rate:{" "}
                <strong>{selectedTiming.recordsPerSecond ?? "N/A"} rec/s</strong> | ETA:{" "}
                <strong>
                  {selectedTiming.etaAvailable
                    ? `${formatDuration(selectedTiming.estimatedRemainingMillis)} (${selectedTiming.confidence})`
                    : `Unavailable (${selectedTiming.unavailableReason ?? "N/A"})`}
                </strong>
              </p>
              {selectedEvents.length > 0 && (
                <ul className="space-y-1 border-t border-subtle pt-3">
                  {selectedEvents.map((ev) => (
                    <li key={ev.id}>
                      <code className="text-faint">{ev.occurredAt}</code> [{ev.eventType}]{" "}
                      {ev.fromStatus ?? ""} → {ev.toStatus ?? ""} {ev.message ?? ""}
                    </li>
                  ))}
                </ul>
              )}
            </CardContent>
          </Card>
        )}
      </div>
    </AppShell>
  );
}
