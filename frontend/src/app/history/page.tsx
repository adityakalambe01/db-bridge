"use client";

import { useState } from "react";
import { Clock, Download } from "lucide-react";
import { AppShell } from "@/components/app-shell";
import { useCredentials } from "@/components/credentials-context";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { isStale, paginate } from "@/lib/api-client";
import {
  deleteMigrationJob, downloadMigrationReport, getMigrationSummary, getMigrationTiming,
  listMigrationEvents, listMigrationJobs, type MigrationEvent, type MigrationJob,
  type MigrationJobStatus, type MigrationSummary, type MigrationTiming,
} from "../migrations/migration-client";
import { HistoryFilters } from "./history-filters";
import { HistoryJobsTable } from "./history-jobs-table";
import { HistorySummary } from "./history-summary";
import { RetentionControls } from "./retention-controls";

const PAGE_SIZE = 20;
const STALE_AFTER_MS = 60_000;
const STATUS_TABS: Array<{ id: "ALL" | MigrationJobStatus; label: string }> = [
  { id: "ALL", label: "All" },
  { id: "RUNNING", label: "Running" },
  { id: "COMPLETED", label: "Completed" },
  { id: "FAILED", label: "Failed" },
  { id: "CANCELLED", label: "Cancelled" },
];

function formatDuration(ms: number | null) {
  if (ms === null || !Number.isFinite(ms)) return "—";
  if (ms < 1000) return `${ms} ms`;
  return `${(ms / 1000).toFixed(2)} s`;
}

export default function MigrationHistoryPage() {
  const { username, password, setUsername, setPassword } = useCredentials();
  const [jobs, setJobs] = useState<MigrationJob[]>([]);
  const [summary, setSummary] = useState<MigrationSummary | null>(null);
  const [statusFilter, setStatusFilter] = useState<"ALL" | MigrationJobStatus>("ALL");
  const [search, setSearch] = useState("");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");
  const [page, setPage] = useState(1);
  const [loadedAt, setLoadedAt] = useState<number | null>(null);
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
      const fromIso = fromDate ? `${fromDate}T00:00:00Z` : undefined;
      const toIso = toDate ? `${toDate}T23:59:59Z` : undefined;
      const [loaded, loadedSummary] = await Promise.all([
        listMigrationJobs(username, password),
        getMigrationSummary(username, password, { status: statusFilter, from: fromIso, to: toIso, query: search }),
      ]);
      setJobs(loaded);
      setSummary(loadedSummary);
      setLoadedAt(Date.now());
      setPage(1);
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

  async function downloadReport(jobId: string, format: "json" | "csv") {
    setError("");
    try {
      await downloadMigrationReport(username, password, jobId, format);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not download report.");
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

  const needle = search.trim().toLowerCase();
  const filtered = jobs.filter((job) => {
    if (statusFilter === "COMPLETED") {
      if (!job.status.startsWith("COMPLETED")) return false;
    } else if (statusFilter !== "ALL" && job.status !== statusFilter) {
      return false;
    }
    if (fromDate && job.createdAt < `${fromDate}T00:00:00Z`) return false;
    if (toDate && job.createdAt > `${toDate}T23:59:59Z`) return false;
    if (!needle) return true;
    return job.id.toLowerCase().includes(needle)
      || job.definitionId.toLowerCase().includes(needle)
      || job.status.toLowerCase().includes(needle);
  });
  const paged = paginate(filtered, page, PAGE_SIZE);
  const stale = isStale(loadedAt, STALE_AFTER_MS);

  return (
    <AppShell>
      <div className="space-y-6">
        <header className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h1 className="text-2xl font-semibold tracking-tight">Migration History</h1>
            <p className="mt-1 text-sm text-muted-text">
              Persisted run metadata, stage timings, elapsed duration, and audit-safe event history
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            {stale && <Badge variant="warning">Stale — refresh</Badge>}
            <div className="inline-flex flex-wrap gap-1 rounded-lg border border-subtle bg-input p-1">
              {STATUS_TABS.map((tab) => (
                <button
                  key={tab.id}
                  type="button"
                  onClick={() => { setStatusFilter(tab.id); setPage(1); }}
                  className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${statusFilter === tab.id ? "bg-muted text-primary" : "text-muted-text hover:text-primary"}`}
                >
                  {tab.label}
                </button>
              ))}
            </div>
          </div>
        </header>

        <HistoryFilters
          username={username} password={password} statusFilter={statusFilter}
          search={search} fromDate={fromDate} toDate={toDate} loading={loading}
          onUsername={setUsername} onPassword={setPassword} onStatus={setStatusFilter}
          onSearch={setSearch} onFromDate={setFromDate} onToDate={setToDate} onLoad={loadHistory}
        />

        {error && <p role="alert" className="rounded-md border border-red-800/50 bg-red-950/20 px-4 py-2 text-sm text-red-500">{error}</p>}
        {message && <p role="status" className="rounded-md border border-strong bg-card px-4 py-2 text-sm text-secondary">{message}</p>}

        <HistorySummary summary={summary} />

        <RetentionControls
          username={username} password={password} jobs={jobs}
          onPurged={(ids) => {
            const removed = new Set(ids);
            setJobs((curr) => curr.filter((job) => !removed.has(job.id)));
            setMessage(`Purged ${ids.length} expired terminal job(s).`);
          }}
          onError={setError}
        />

        <HistoryJobsTable
          totalCount={filtered.length}
          items={paged.items}
          page={paged.page}
          totalPages={paged.totalPages}
          onPageChange={setPage}
          onInspect={inspect}
          onDelete={remove}
        />

        {selectedTiming && (
          <Card>
            <CardHeader className="flex flex-row items-center justify-between gap-2">
              <CardTitle className="flex items-center gap-2 text-sm">
                <Clock className="h-4 w-4 text-accent-text" />
                Timing ({selectedTiming.jobId})
              </CardTitle>
              <div className="flex gap-1.5">
                <Button size="sm" variant="outline" onClick={() => downloadReport(selectedTiming.jobId, "json")}><Download className="h-3.5 w-3.5" /> JSON</Button>
                <Button size="sm" variant="outline" onClick={() => downloadReport(selectedTiming.jobId, "csv")}><Download className="h-3.5 w-3.5" /> CSV</Button>
              </div>
            </CardHeader>
            <CardContent className="space-y-3 text-xs text-secondary">
              <p>
                Elapsed: <strong>{formatDuration(selectedTiming.elapsedMillis)}</strong> · Rate:{" "}
                <strong>{selectedTiming.recordsPerSecond ?? "N/A"} rec/s</strong> · ETA:{" "}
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
