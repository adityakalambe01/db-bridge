"use client";

import { useState } from "react";
import Link from "next/link";
import {
  Activity,
  AlertTriangle,
  CheckCircle2,
  Database,
  Plus,
} from "lucide-react";
import { AuthBar } from "@/components/auth-bar";
import { useCredentials } from "@/components/credentials-context";
import { OverviewActivity } from "@/components/overview-activity";
import { buttonVariants } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { CountUp } from "@/components/ui/count-up";
import {
  RecordsDonutChart,
  StatusBarChart,
  type ChartDatum,
} from "@/components/ui/job-charts";
import { listConnections } from "@/app/connections/connection-client";
import {
  listMigrationJobs,
  type MigrationJob,
} from "@/app/migrations/migration-client";

export function OverviewDashboard() {
  const { username, password } = useCredentials();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [loaded, setLoaded] = useState(false);
  const [connectionCount, setConnectionCount] = useState(0);
  const [jobs, setJobs] = useState<MigrationJob[]>([]);

  async function loadStats() {
    setError("");
    setLoading(true);
    try {
      const [profiles, jobList] = await Promise.all([
        listConnections(username, password),
        listMigrationJobs(username, password),
      ]);
      setConnectionCount(profiles.length);
      setJobs(jobList);
      setLoaded(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load dashboard metrics.");
    } finally {
      setLoading(false);
    }
  }

  const activeCount = jobs.filter((j) =>
    ["CREATED", "QUEUED", "RUNNING", "VALIDATING"].includes(j.status)
  ).length;
  const completedCount = jobs.filter((j) =>
    ["COMPLETED", "COMPLETED_WITH_WARNINGS"].includes(j.status)
  ).length;
  const failedCount = jobs.filter((j) => j.status === "FAILED").length;
  const cancelledCount = jobs.filter((j) => j.status === "CANCELLED").length;

  const succeededRecords = jobs.reduce((sum, j) => sum + j.succeededRecords, 0);
  const skippedRecords = jobs.reduce((sum, j) => sum + j.skippedRecords, 0);
  const failedRecords = jobs.reduce((sum, j) => sum + j.failedRecords, 0);

  const statusData: ChartDatum[] = [
    { label: "Active", count: activeCount, color: "#3b82f6" },
    { label: "Completed", count: completedCount, color: "#10b981" },
    { label: "Failed", count: failedCount, color: "#ef4444" },
    { label: "Cancelled", count: cancelledCount, color: "#71717a" },
  ];

  const recordData: ChartDatum[] = [
    { label: "Succeeded", count: succeededRecords, color: "#10b981" },
    { label: "Skipped", count: skippedRecords, color: "#f59e0b" },
    { label: "Failed", count: failedRecords, color: "#ef4444" },
  ];

  const kpis = [
    {
      label: "Connections",
      value: connectionCount,
      icon: Database,
      iconBox: "bg-blue-500/10 text-blue-400 border-blue-500/20",
      note: loaded ? "Saved source & target profiles" : "Load metrics to inspect",
    },
    {
      label: "Active migrations",
      value: activeCount,
      icon: Activity,
      iconBox: "bg-indigo-500/10 text-indigo-400 border-indigo-500/20",
      note: loaded ? "Created, queued, or running" : "Real-time job count",
    },
    {
      label: "Completed",
      value: completedCount,
      icon: CheckCircle2,
      iconBox: "bg-emerald-500/10 text-emerald-400 border-emerald-500/20",
      note: loaded ? "Clean or with warnings" : "Finished migrations",
    },
    {
      label: "Failed",
      value: failedCount,
      icon: AlertTriangle,
      iconBox: "bg-red-500/10 text-red-400 border-red-500/20",
      note: loaded ? "Requires review" : "Error state jobs",
    },
  ];

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">Overview</h1>
          <p className="mt-1 text-sm text-muted-text">
            Database migration control center across SQL &amp; NoSQL workflows
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link href="/connections" className={buttonVariants({ variant: "outline" })}>
            <Database className="h-4 w-4" />
            Add connection
          </Link>
          <Link href="/migrations" className={buttonVariants()}>
            <Plus className="h-4 w-4" />
            New migration
          </Link>
        </div>
      </header>

      <AuthBar
        actionLabel="Load live metrics"
        loading={loading}
        onLoad={loadStats}
        error={error}
        hint="Credentials stay in memory only and unlock all workspace views."
      />

      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {kpis.map(({ label, value, icon: Icon, iconBox, note }) => (
          <Card key={label} className="hover:border-strong">
            <CardContent className="p-5">
              <div className="flex items-center justify-between gap-2">
                <span className="text-xs font-medium text-muted-text">{label}</span>
                <div className={`flex h-8 w-8 items-center justify-center rounded-lg border ${iconBox}`}>
                  <Icon className="h-4 w-4" />
                </div>
              </div>
              <p className="mt-3 text-3xl font-semibold tracking-tight tabular-nums text-primary">
                {loaded ? <CountUp value={value} /> : "—"}
              </p>
              <p className="mt-1 text-xs text-faint">{note}</p>
            </CardContent>
          </Card>
        ))}
      </section>

      <section className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>Jobs by status</CardTitle>
            <CardDescription>Aggregated from internal PostgreSQL metadata</CardDescription>
          </CardHeader>
          <CardContent className="pt-3">
            <StatusBarChart data={statusData} />
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle>Record outcomes</CardTitle>
            <CardDescription>Succeeded, skipped, and failed record counts</CardDescription>
          </CardHeader>
          <CardContent className="pt-3">
            <RecordsDonutChart data={recordData} />
          </CardContent>
        </Card>
      </section>

      <OverviewActivity jobs={jobs} loaded={loaded} />
    </div>
  );
}
