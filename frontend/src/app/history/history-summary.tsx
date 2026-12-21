"use client";

import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import {
  type ChartDatum,
  RecordsDonutChart,
  StatusBarChart,
} from "@/components/ui/job-charts";
import type { MigrationSummary } from "../migrations/migration-client";

const STATUS_COLORS: Record<string, string> = {
  COMPLETED: "#22c55e",
  COMPLETED_WITH_WARNINGS: "#f59e0b",
  FAILED: "#ef4444",
  CANCELLED: "#94a3b8",
  RUNNING: "#3b82f6",
  QUEUED: "#6366f1",
  VALIDATING: "#0ea5e9",
  CREATED: "#a855f7",
};

function formatDuration(ms: number | null) {
  if (ms === null || !Number.isFinite(ms)) return "—";
  if (ms < 1000) return `${ms} ms`;
  return `${(ms / 1000).toFixed(2)} s`;
}

export function HistorySummary({ summary }: { summary: MigrationSummary | null }) {
  if (!summary) return null;

  const statusData: ChartDatum[] = Object.entries(summary.byStatus)
    .filter(([, count]) => count > 0)
    .map(([label, count]) => ({
      label,
      count,
      color: STATUS_COLORS[label] ?? "#64748b",
    }));

  const recordsData: ChartDatum[] = [
    { label: "Succeeded", count: summary.totalSucceededRecords, color: "#22c55e" },
    { label: "Skipped", count: summary.totalSkippedRecords, color: "#f59e0b" },
    { label: "Failed", count: summary.totalFailedRecords, color: "#ef4444" },
  ];

  return (
    <div className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Metric label="Total Jobs" value={String(summary.totalJobs)} />
        <Metric label="Processed Records" value={summary.totalProcessedRecords.toLocaleString()} />
        <Metric label="Failed Records" value={summary.totalFailedRecords.toLocaleString()} />
        <Metric label="Avg Duration" value={formatDuration(summary.averageDurationMillis)} />
      </div>
      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader><CardTitle className="text-sm">Runs by status</CardTitle></CardHeader>
          <CardContent><StatusBarChart data={statusData} /></CardContent>
        </Card>
        <Card>
          <CardHeader><CardTitle className="text-sm">Records breakdown</CardTitle></CardHeader>
          <CardContent><RecordsDonutChart data={recordsData} /></CardContent>
        </Card>
      </div>
    </div>
  );
}

function Metric({ label, value }: { label: string; value: string }) {
  return (
    <Card>
      <CardContent className="p-4">
        <p className="text-xs uppercase tracking-wider text-faint">{label}</p>
        <p className="mt-1 font-mono text-2xl font-semibold text-primary">{value}</p>
      </CardContent>
    </Card>
  );
}
