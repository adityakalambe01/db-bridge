"use client";

import { Activity, Play, Square, XCircle } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import type { MigrationDefinition, MigrationJob, MigrationJobStatus } from "./migration-client";

const terminalStatuses = ["COMPLETED", "COMPLETED_WITH_WARNINGS", "FAILED", "CANCELLED"];

function statusMeta(status: MigrationJobStatus) {
  if (status === "COMPLETED") return { label: "Completed", variant: "success" as const, dot: "bg-emerald-400" };
  if (status === "COMPLETED_WITH_WARNINGS") return { label: "Warnings", variant: "warning" as const, dot: "bg-amber-400" };
  if (status === "FAILED") return { label: "Failed", variant: "destructive" as const, dot: "bg-red-400" };
  if (status === "CANCELLED") return { label: "Cancelled", variant: "outline" as const, dot: "bg-zinc-500" };
  if (status === "RUNNING") return { label: "Running", variant: "default" as const, dot: "bg-blue-400 animate-pulse" };
  return { label: status.replaceAll("_", " "), variant: "default" as const, dot: "bg-blue-400" };
}

function progressPercent(job: MigrationJob): number {
  if (job.totalRecords && job.totalRecords > 0) {
    return Math.min(100, Math.round((job.processedRecords / job.totalRecords) * 100));
  }
  return job.status === "COMPLETED" || job.status === "COMPLETED_WITH_WARNINGS" ? 100 : 0;
}

function formatDuration(ms: number | null): string {
  if (ms === null || !Number.isFinite(ms)) return "—";
  if (ms < 1000) return `${ms}ms`;
  const secs = ms / 1000;
  if (secs < 60) return `${secs.toFixed(1)}s`;
  const mins = Math.floor(secs / 60);
  return `${mins}m ${Math.round(secs % 60)}s`;
}

type Props = {
  jobs: MigrationJob[];
  definitions: MigrationDefinition[];
  onInspect: (jobId: string) => void;
  onStart: (jobId: string) => void;
  onCancel: (jobId: string) => void;
};

export function JobsTableCard({ jobs, definitions, onInspect, onStart, onCancel }: Props) {
  const defNames = new Map(definitions.map((d) => [d.id, d.displayName]));

  return (
    <Card>
      <CardHeader className="flex flex-row items-center justify-between gap-2 pb-3">
        <div>
          <CardTitle>Active &amp; recent jobs ({jobs.length})</CardTitle>
          <CardDescription>Real-time execution status, records moved, and safe controls.</CardDescription>
        </div>
      </CardHeader>
      <CardContent className="p-0">
        {jobs.length === 0 ? (
          <div className="px-5 py-10 text-center text-sm text-muted-text">
            No migration jobs loaded yet. Load your connections &amp; jobs above to begin.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full border-collapse text-left text-xs">
              <thead>
                <tr className="border-y border-subtle bg-input/50 text-[11px] font-medium uppercase tracking-wider text-faint">
                  <th className="py-2.5 pl-5 pr-3">Migration</th>
                  <th className="py-2.5 px-3">Status</th>
                  <th className="py-2.5 px-3 text-right">Records</th>
                  <th className="py-2.5 px-3">Progress</th>
                  <th className="py-2.5 px-3 text-right">Duration</th>
                  <th className="py-2.5 pl-3 pr-5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-subtle/70">
                {jobs.map((job) => {
                  const meta = statusMeta(job.status);
                  const pct = progressPercent(job);
                  const name = defNames.get(job.definitionId) ?? "Migration job";
                  const shortId = job.id.slice(0, 8);
                  const barColor =
                    job.status === "COMPLETED" ? "bg-emerald-500" :
                    job.status === "COMPLETED_WITH_WARNINGS" ? "bg-amber-500" :
                    job.status === "FAILED" ? "bg-red-500" :
                    job.status === "CANCELLED" ? "bg-zinc-600" : "bg-blue-500";

                  return (
                    <tr key={job.id} className="transition-colors hover:bg-muted/35">
                      <td className="py-3 pl-5 pr-3">
                        <div className="flex items-center gap-2">
                          <span className="font-medium text-primary">{name}</span>
                          {job.dryRun && (
                            <Badge variant="outline" className="px-1.5 py-0 text-[10px]">
                              dry-run
                            </Badge>
                          )}
                        </div>
                        <div className="mt-0.5 font-mono text-[11px] text-faint" title={job.id}>
                          #{shortId} · {job.createdAt.replace("T", " ").slice(0, 19)}
                        </div>
                      </td>

                      <td className="py-3 px-3 whitespace-nowrap">
                        <Badge variant={meta.variant}>
                          <span className={`h-1.5 w-1.5 rounded-full ${meta.dot}`} />
                          {meta.label}
                        </Badge>
                      </td>

                      <td className="py-3 px-3 text-right font-mono tabular-nums whitespace-nowrap">
                        <div className="text-primary">{job.processedRecords.toLocaleString()}</div>
                        <div className={`text-[10px] ${job.failedRecords > 0 ? "text-red-400" : "text-faint"}`}>
                          {job.failedRecords > 0 ? `${job.failedRecords} failed` : "0 failed"}
                        </div>
                      </td>

                      <td className="py-3 px-3 min-w-[140px]">
                        <div className="flex items-center gap-2">
                          <div className="h-1.5 flex-1 overflow-hidden rounded-full bg-muted">
                            <div
                              className={`h-full rounded-full transition-all ${barColor}`}
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                          <span className="w-9 text-right font-mono text-[11px] tabular-nums text-muted-text">
                            {pct}%
                          </span>
                        </div>
                      </td>

                      <td className="py-3 px-3 text-right font-mono tabular-nums whitespace-nowrap text-secondary">
                        {formatDuration(job.durationMillis)}
                      </td>

                      <td className="py-3 pl-3 pr-5 text-right whitespace-nowrap">
                        <div className="inline-flex items-center gap-1.5">
                          <Button size="sm" variant="outline" onClick={() => onInspect(job.id)}>
                            <Activity className="h-3.5 w-3.5" /> Inspect
                          </Button>
                          {job.status === "CREATED" && (
                            <Button size="sm" onClick={() => onStart(job.id)}>
                              <Play className="h-3.5 w-3.5" /> Start
                            </Button>
                          )}
                          {!terminalStatuses.includes(job.status) && (
                            <Button size="sm" variant="destructive" onClick={() => onCancel(job.id)}>
                              {job.status === "RUNNING" ? <Square className="h-3.5 w-3.5" /> : <XCircle className="h-3.5 w-3.5" />}
                              Cancel
                            </Button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </CardContent>
    </Card>
  );
}
