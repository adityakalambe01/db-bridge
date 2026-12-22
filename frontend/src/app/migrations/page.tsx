"use client";

import { useEffect, useState } from "react";
import { AppShell } from "@/components/app-shell";
import { AuthBar } from "@/components/auth-bar";
import { useCredentials } from "@/components/credentials-context";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { listConnections, type ConnectionProfile } from "../connections/connection-client";
import {
  cancelMigrationJob, getMigrationTiming, listMigrationDefinitions,
  listMigrationEvents, listMigrationJobs, startMigrationJob, type MigrationDefinition,
  type MigrationEvent, type MigrationJob, type MigrationTiming,
} from "./migration-client";
import { JobTimingCard } from "./job-timing-card";
import { JobsTableCard } from "./jobs-table-card";
import { MigrationWizard } from "./migration-wizard";

const terminalStatuses = ["COMPLETED", "COMPLETED_WITH_WARNINGS", "FAILED", "CANCELLED"];

export default function MigrationsPage() {
  const { username, password } = useCredentials();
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
        <header className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <h1 className="text-2xl font-semibold tracking-tight">Migrations</h1>
            <p className="mt-1 text-sm text-muted-text">
              Map collections &amp; tables, execute bounded batch transfers, and monitor live jobs
            </p>
          </div>
          <label className="flex cursor-pointer items-center gap-2 rounded-lg border border-subtle bg-card px-3 py-2 text-xs text-secondary">
            <input
              type="checkbox"
              className="accent-blue-600"
              checked={autoRefresh}
              onChange={(e) => setAutoRefresh(e.target.checked)}
            />
            Auto-refresh active jobs (5s)
          </label>
        </header>

        <AuthBar actionLabel="Load connections & jobs" loading={loading} onLoad={refreshAll} error={error} />

        {message && (
          <p role="status" className="rounded-lg border border-emerald-500/35 bg-emerald-500/10 px-4 py-2.5 text-sm text-emerald-400">
            {message}
          </p>
        )}

        <MigrationWizard
          username={username}
          password={password}
          profiles={profiles}
          onCreated={refreshAll}
          onMessage={setMessage}
          onError={setError}
        />

        <JobsTableCard
          jobs={jobs}
          definitions={definitions}
          onInspect={(id) => void inspectJob(id)}
          onStart={(id) => void startJob(id)}
          onCancel={(id) => void cancelJob(id)}
        />

        {selectedTiming && (
          <JobTimingCard
            username={username}
            password={password}
            timing={selectedTiming}
            events={selectedEvents}
            onError={setError}
          />
        )}

        <Card>
          <CardHeader>
            <CardTitle>Saved definitions ({definitions.length})</CardTitle>
            <CardDescription>Reusable migration plans and mapping revisions.</CardDescription>
          </CardHeader>
          <CardContent className="p-0">
            {definitions.length === 0 ? (
              <p className="px-5 py-6 text-sm text-muted-text">No migration definitions loaded.</p>
            ) : (
              <div className="divide-y divide-subtle/70 border-t border-subtle">
                {definitions.map((def) => (
                  <div key={def.id} className="flex flex-wrap items-center justify-between gap-2 px-5 py-3 text-xs hover:bg-muted/30">
                    <div className="min-w-0">
                      <span className="font-medium text-primary">{def.displayName}</span>
                      <span className="ml-2 font-mono text-[11px] text-faint">#{def.id.slice(0, 8)}</span>
                    </div>
                    <Badge variant="secondary">rev {def.mappingRevision}</Badge>
                  </div>
                ))}
              </div>
            )}
          </CardContent>
        </Card>
      </div>
    </AppShell>
  );
}
