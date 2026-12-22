"use client";

import { Activity, ChevronLeft, ChevronRight, Trash2 } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import type { MigrationJob, MigrationJobStatus } from "../migrations/migration-client";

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

type Props = {
  totalCount: number;
  items: MigrationJob[];
  page: number;
  totalPages: number;
  onPageChange: (page: number) => void;
  onInspect: (jobId: string) => void;
  onDelete: (jobId: string) => void;
};

export function HistoryJobsTable({
  totalCount,
  items,
  page,
  totalPages,
  onPageChange,
  onInspect,
  onDelete,
}: Props) {
  return (
    <Card>
      <CardHeader>
        <CardTitle>Run timeline ({totalCount})</CardTitle>
      </CardHeader>
      <CardContent className="space-y-3 overflow-x-auto">
        {items.length === 0 ? (
          <p className="text-sm text-muted-text">No matching migration jobs.</p>
        ) : (
          <table className="w-full border-collapse text-left text-xs">
            <thead>
              <tr className="border-b border-subtle text-[11px] uppercase tracking-wider text-faint">
                <th className="py-2 pr-3 font-medium">ID</th>
                <th className="py-2 pr-3 font-medium">Status</th>
                <th className="py-2 pr-3 font-medium">Processed</th>
                <th className="py-2 pr-3 font-medium">Elapsed</th>
                <th className="py-2 pr-3 font-medium">Started</th>
                <th className="py-2 font-medium">Actions</th>
              </tr>
            </thead>
            <tbody>
              {items.map((job) => (
                <tr key={job.id} className="border-b border-subtle/60 last:border-0">
                  <td className="py-2.5 pr-3 font-mono text-primary">{job.id}</td>
                  <td className="py-2.5 pr-3">
                    <Badge variant={statusVariant(job.status)}>{job.status.replaceAll("_", " ")}</Badge>
                    {job.dryRun && <Badge variant="outline" className="ml-1 text-[10px]">dry-run</Badge>}
                  </td>
                  <td className="py-2.5 pr-3 font-mono text-secondary">
                    {job.processedRecords} / {job.totalRecords ?? "Unknown"}
                  </td>
                  <td className="py-2.5 pr-3 font-mono text-secondary">{formatDuration(job.durationMillis)}</td>
                  <td className="py-2.5 pr-3 font-mono text-faint">{job.createdAt}</td>
                  <td className="py-2.5">
                    <div className="flex gap-1.5">
                      <Button size="sm" variant="outline" onClick={() => onInspect(job.id)}>
                        <Activity className="h-3.5 w-3.5" /> Details
                      </Button>
                      <Button size="sm" variant="destructive" onClick={() => onDelete(job.id)}>
                        <Trash2 className="h-3.5 w-3.5" /> Delete
                      </Button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
        {totalPages > 1 && (
          <div className="flex items-center justify-between border-t border-subtle pt-3 text-xs text-faint">
            <Button size="sm" variant="outline" disabled={page <= 1} onClick={() => onPageChange(Math.max(1, page - 1))}>
              <ChevronLeft className="h-3.5 w-3.5" /> Previous
            </Button>
            <span>Page {page} of {totalPages}</span>
            <Button size="sm" variant="outline" disabled={page >= totalPages} onClick={() => onPageChange(Math.min(totalPages, page + 1))}>
              Next <ChevronRight className="h-3.5 w-3.5" />
            </Button>
          </div>
        )}
      </CardContent>
    </Card>
  );
}
