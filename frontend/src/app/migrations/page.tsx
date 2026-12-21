"use client";

import { useEffect, useState } from "react";
import { Activity, Clock, Download, Loader2, Play, RefreshCw, Square, XCircle } from "lucide-react";
import { AppShell } from "@/components/app-shell";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { listConnections, type ConnectionProfile } from "../connections/connection-client";
import {
  cancelMigrationJob, downloadMigrationReport, getMigrationTiming, listMigrationDefinitions,
  listMigrationEvents, listMigrationJobs, startMigrationJob, type MigrationDefinition,
  type MigrationEvent, type MigrationJob, type MigrationJobStatus, type MigrationTiming,
} from "./migration-client";
import { MigrationWizard } from "./migration-wizard";

const terminalStatuses = ["COMPLETED", "COMPLETED_WITH_WARNINGS", "FAILED", "CANCELLED"];

function statusVariant(status: MigrationJobStatus) {
  if (status === "COMPLETED") return "success" as const;
  if (status === "COMPLETED_WITH_WARNINGS") return "warning" as const;
  if (status === "FAILED") return "destructive" as const;
  if (status === "CANCELLED") return "outline" as const;
  return "default" as const;
}

export default function MigrationsPage() {
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");
  const [profiles, setProfiles] = useState<ConnectionProfile[]>([]);
  const [definitions, setDefinitions] = useState<MigrationDefinition[]>([]);
  const [jobs, setJobs] = useState<MigrationJob[]>([]);
  const [selectedTiming, setSelectedTiming] = useState<MigrationTiming | null>(null);
  const [selectedEvents, setSelectedEvents] = useState<MigrationEvent[]>([]);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [autoRefresh, setAutoRefresh] = useState(false);

  const hasActiveJob = jobs.some((job) => !terminalStatuses.includes(job.status));

  useEffect(() => {
    if (!autoRefresh || !hasActiveJob || !username || !password) return;
    const timer = window.setInterval(() => {
      void listMigrationJobs(username, password).then(setJobs).catch(() => undefined);
    }, 5000);
    return () => window.clearInterval(timer);
  }, [autoRefresh, hasActiveJob, username, password]);

  async function refreshAll() {
    setError("");
    setLoading(true);
    try {
      const [loadedProfiles, loadedDefinitions, loadedJobs] = await Promise.all([
        listConnections(username, password),
        listMigrationDefinitions(username, password),
        listMigrationJobs(username, password),
      ]);
      setProfiles(loadedProfiles);
      setDefinitions(loadedDefinitions);
      setJobs(loadedJobs);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load migrations.");
    } finally {
      setLoading(false);
    }
  }

  async function inspectJob(jobId: string) {
    setError("");
    try {
      const [timing, events] = await Promise.all([
        getMigrationTiming(username, password, jobId),
        listMigrationEvents(username, password, jobId),
      ]);
      setSelectedTiming(timing);
      setSelectedEvents(events);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load job details.");
    }
  }

  async function startJob(jobId: string) {
    setError("");
    try {
      await startMigrationJob(username, password, jobId);
      await refreshAll();
      await inspectJob(jobId);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to start job.");
    }
  }

  async function cancelJob(jobId: string) {
    setError("");
    try {
      await cancelMigrationJob(username, password, jobId);
      await refreshAll();
      await inspectJob(jobId);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to cancel job.");
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <header>
          <h1 className="text-2xl font-semibold tracking-tight">Migrations</h1>
          <p className="mt-1 text-sm text-muted-text">
            Create migration definitions, queue dry-run or live jobs, and inspect live
            status, timing, and redacted lifecycle events from the API.
          </p>
        </header>

        <Card>
          <CardContent className="flex flex-wrap gap-3 p-4">
            <Input className="max-w-[180px]" placeholder="Username" value={username} onChange={(e) => setUsername(e.target.value)} />
            <Input className="max-w-[220px]" placeholder="Password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} />
            <Button variant="secondary" onClick={refreshAll} disabled={loading || !username || !password}>
              {loading ? <Loader2 className="h-4 w-4 animate-spin" /> : <RefreshCw className="h-4 w-4" />}
              {loading ? "Loading..." : "Load connections & jobs"}
            </Button>
            <label className="flex items-center gap-2 text-xs text-secondary">
              <input type="checkbox" checked={autoRefresh} onChange={(e) => setAutoRefresh(e.target.checked)} />
              Auto-refresh active jobs (5s)
            </label>
          </CardContent>
        </Card>

        {error && <p role="alert" className="rounded-md border border-red-800/50 bg-red-950/20 px-4 py-2 text-sm text-red-500">{error}</p>}
        {message && <p className="rounded-md border border-emerald-800/50 bg-emerald-950/20 px-4 py-2 text-sm text-emerald-500">{message}</p>}

        <MigrationWizard
          username={username} password={password} profiles={profiles}
          onCreated={refreshAll} onMessage={setMessage} onError={setError}
        />

        <Card>
          <CardHeader><CardTitle>Definitions ({definitions.length})</CardTitle></CardHeader>
          <CardContent>
            {definitions.length === 0 ? (
              <p className="text-sm text-muted-text">No migration definitions loaded.</p>
            ) : (
              <ul className="space-y-2 text-sm text-secondary">
                {definitions.map((def) => (
                  <li key={def.id} className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-subtle bg-input px-3 py-2">
                    <span>
                      <span className="font-medium text-primary">{def.displayName}</span>{" "}
                      <span className="text-xs text-faint">({def.id})</span>
                    </span>
                    <Badge variant="secondary">rev {def.mappingRevision}</Badge>
                  </li>
                ))}
              </ul>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader><CardTitle>Jobs ({jobs.length})</CardTitle></CardHeader>
          <CardContent>
            {jobs.length === 0 ? (
              <p className="text-sm text-muted-text">No migration jobs loaded.</p>
            ) : (
              <ul className="space-y-3 text-sm">
                {jobs.map((job) => (
                  <li key={job.id} className="flex flex-wrap items-center justify-between gap-3 rounded-md border border-subtle bg-input px-4 py-3">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <Badge variant={statusVariant(job.status)}>{job.status}</Badge>
                        {job.dryRun && <Badge variant="outline">dry-run</Badge>}
                        <span className="font-mono text-xs text-muted-text">{job.id}</span>
                      </div>
                      <p className="mt-1.5 text-xs text-muted-text">
                        Processed: {job.processedRecords} /{" "}
                        {job.totalRecords === null ? "Unknown" : job.totalRecords} | Failed: {job.failedRecords}
                      </p>
                    </div>
                    <div className="flex gap-2">
                      <Button size="sm" variant="outline" onClick={() => inspectJob(job.id)}>
                        <Activity className="h-3.5 w-3.5" /> Inspect
                      </Button>
                      {job.status === "CREATED" && (
                        <Button size="sm" onClick={() => startJob(job.id)}>
                          <Play className="h-3.5 w-3.5" /> Start
                        </Button>
                      )}
                      {!terminalStatuses.includes(job.status) && (
                        <Button size="sm" variant="destructive" onClick={() => cancelJob(job.id)}>
                          {job.status === "RUNNING" ? <Square className="h-3.5 w-3.5" /> : <XCircle className="h-3.5 w-3.5" />}
                          Cancel
                        </Button>
                      )}
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </CardContent>
        </Card>

        {selectedTiming && (
          <Card>
            <CardHeader className="flex flex-row items-center justify-between gap-2">
              <CardTitle className="flex items-center gap-2">
                <Clock className="h-4 w-4 text-accent-text" /> Timing ({selectedTiming.jobId})
              </CardTitle>
              <div className="flex gap-1.5">
                <Button size="sm" variant="outline" onClick={() => void downloadMigrationReport(username, password, selectedTiming.jobId, "json").catch((e) => setError(e instanceof Error ? e.message : "Report download failed."))}>
                  <Download className="h-3.5 w-3.5" /> JSON
                </Button>
                <Button size="sm" variant="outline" onClick={() => void downloadMigrationReport(username, password, selectedTiming.jobId, "csv").catch((e) => setError(e instanceof Error ? e.message : "Report download failed."))}>
                  <Download className="h-3.5 w-3.5" /> CSV
                </Button>
              </div>
            </CardHeader>
            <CardContent className="text-sm text-secondary">
              Elapsed: {selectedTiming.elapsedMillis} ms | Rate: {selectedTiming.recordsPerSecond ?? "N/A"} rec/s | ETA:{" "}
              {selectedTiming.etaAvailable
                ? `${selectedTiming.estimatedRemainingMillis} ms (${selectedTiming.confidence})`
                : `Unavailable (${selectedTiming.unavailableReason ?? "N/A"})`}
            </CardContent>
          </Card>
        )}

        {selectedEvents.length > 0 && (
          <Card>
            <CardHeader><CardTitle>Events</CardTitle></CardHeader>
            <CardContent>
              <ul className="space-y-1.5 text-xs text-secondary">
                {selectedEvents.map((ev) => (
                  <li key={ev.id}>
                    <code className="text-faint">{ev.occurredAt}</code> [{ev.eventType}]{" "}
                    {ev.fromStatus ?? ""} → {ev.toStatus ?? ""} {ev.message ?? ""}
                  </li>
                ))}
              </ul>
            </CardContent>
          </Card>
        )}
      </div>
    </AppShell>
  );
}
