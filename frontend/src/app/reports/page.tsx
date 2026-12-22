"use client";

import { useState } from "react";
import { Download } from "lucide-react";
import { toast } from "sonner";
import { AppShell } from "@/components/app-shell";
import { AuthBar } from "@/components/auth-bar";
import { useCredentials } from "@/components/credentials-context";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import {
  downloadMigrationReport,
  getMigrationSummary,
  listMigrationJobs,
  type MigrationJob,
  type MigrationSummary,
} from "../migrations/migration-client";

function formatDuration(ms: number | null) {
  if (ms === null || !Number.isFinite(ms)) return "—";
  if (ms < 1000) return `${ms} ms`;
  return `${(ms / 1000).toFixed(2)} s`;
}

function resultBadge(job: MigrationJob) {
  if (job.status === "COMPLETED") return { label: "Passed", variant: "success" as const };
  if (job.status === "COMPLETED_WITH_WARNINGS") return { label: "Warnings", variant: "warning" as const };
  if (job.status === "FAILED") return { label: "Failed", variant: "destructive" as const };
  return { label: job.status.replaceAll("_", " "), variant: "outline" as const };
}

export default function ReportsPage() {
  const { username, password } = useCredentials();
  const [jobs, setJobs] = useState<MigrationJob[]>([]);
  const [summary, setSummary] = useState<MigrationSummary | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  async function loadReports() {
    setError("");
    setMessage("");
    setLoading(true);
    try {
      const [jobList, sum] = await Promise.all([
        listMigrationJobs(username, password),
        getMigrationSummary(username, password),
      ]);
      setJobs(jobList);
      setSummary(sum);
      setMessage(`Loaded ${jobList.length} migration report(s).`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load validation reports.");
    } finally {
      setLoading(false);
    }
  }

  async function exportReport(jobId: string, format: "json" | "csv") {
    setError("");
    try {
      await downloadMigrationReport(username, password, jobId, format);
      const msg = `Downloaded ${jobId}.${format}`;
      setMessage(msg);
      toast.success(msg);
    } catch (err) {
      const msg = err instanceof Error ? err.message : `Could not export ${format.toUpperCase()} report.`;
      setError(msg);
      toast.error(msg);
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <header>
          <h1 className="text-2xl font-semibold tracking-tight">Reports</h1>
          <p className="mt-1 text-sm text-muted-text">
            Post-migration validation outcomes, checksums, warnings, and exportable audit summaries
          </p>
        </header>

        <AuthBar actionLabel="Load reports" loading={loading} onLoad={loadReports} error={error} />

        {message && (
          <p role="status" className="rounded-md border border-strong bg-card px-4 py-2 text-sm text-secondary">
            {message}
          </p>
        )}

        <section className="grid gap-4 sm:grid-cols-3">
          <Card>
            <CardContent className="p-4">
              <p className="text-xs text-muted-text">Reports available</p>
              <p className="mt-1 text-3xl font-semibold text-primary">
                {summary ? summary.totalJobs : "—"}
              </p>
              <p className="mt-1 text-xs text-faint">Persisted migration runs</p>
            </CardContent>
          </Card>
          <Card>
            <CardContent className="p-4">
              <p className="text-xs text-muted-text">Records processed</p>
              <p className="mt-1 text-3xl font-semibold text-emerald-500">
                {summary ? summary.totalProcessedRecords.toLocaleString() : "—"}
              </p>
              <p className="mt-1 text-xs text-faint">Row counts &amp; validation metrics</p>
            </CardContent>
          </Card>
          <Card>
            <CardContent className="p-4">
              <p className="text-xs text-muted-text">Failed records</p>
              <p className="mt-1 text-3xl font-semibold text-red-500">
                {summary ? summary.totalFailedRecords.toLocaleString() : "—"}
              </p>
              <p className="mt-1 text-xs text-faint">Isolated across failed runs</p>
            </CardContent>
          </Card>
        </section>

        <Card>
          <CardHeader>
            <CardTitle>Validation reports</CardTitle>
            <CardDescription>
              No passwords, URIs, or customer record payloads are included in exported reports.
            </CardDescription>
          </CardHeader>
          <CardContent className="overflow-x-auto">
            {jobs.length === 0 ? (
              <p className="text-sm text-muted-text">
                Load reports using your API credentials to inspect and export results.
              </p>
            ) : (
              <table className="w-full border-collapse text-left text-xs">
                <thead>
                  <tr className="border-b border-subtle text-[11px] uppercase tracking-wider text-faint">
                    <th className="py-2 pr-3 font-medium">Job</th>
                    <th className="py-2 pr-3 font-medium">Result</th>
                    <th className="py-2 pr-3 font-medium">Processed</th>
                    <th className="py-2 pr-3 font-medium">Skipped</th>
                    <th className="py-2 pr-3 font-medium">Failed</th>
                    <th className="py-2 pr-3 font-medium">Duration</th>
                    <th className="py-2 font-medium">Export</th>
                  </tr>
                </thead>
                <tbody>
                  {jobs.map((job) => {
                    const badge = resultBadge(job);
                    return (
                      <tr key={job.id} className="border-b border-subtle/60 last:border-0">
                        <td className="py-2.5 pr-3">
                          <div className="font-mono text-primary">{job.id}</div>
                          <div className="text-[11px] text-faint">{job.createdAt}</div>
                        </td>
                        <td className="py-2.5 pr-3">
                          <Badge variant={badge.variant}>{badge.label}</Badge>
                        </td>
                        <td className="py-2.5 pr-3 font-mono text-secondary">
                          {job.processedRecords.toLocaleString()}
                        </td>
                        <td className="py-2.5 pr-3 font-mono text-amber-500">
                          {job.skippedRecords.toLocaleString()}
                        </td>
                        <td className="py-2.5 pr-3 font-mono text-red-500">
                          {job.failedRecords.toLocaleString()}
                        </td>
                        <td className="py-2.5 pr-3 font-mono text-secondary">
                          {formatDuration(job.durationMillis)}
                        </td>
                        <td className="py-2.5">
                          <div className="flex gap-1.5">
                            <Button size="sm" variant="outline" onClick={() => exportReport(job.id, "json")}>
                              <Download className="h-3.5 w-3.5" /> JSON
                            </Button>
                            <Button size="sm" variant="outline" onClick={() => exportReport(job.id, "csv")}>
                              <Download className="h-3.5 w-3.5" /> CSV
                            </Button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            )}
          </CardContent>
        </Card>
      </div>
    </AppShell>
  );
}
