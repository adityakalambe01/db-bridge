"use client";

import { useState } from "react";
import Link from "next/link";
import {
  Activity,
  AlertTriangle,
  ArrowRight,
  CheckCircle2,
  Database,
  Loader2,
  Plus,
  RefreshCw,
} from "lucide-react";
import { Button, buttonVariants } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { CountUp } from "@/components/ui/count-up";
import { Input } from "@/components/ui/input";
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

const quickLinks = [
  {
    href: "/connections",
    title: "Connections",
    description: "Create, test, edit, and discover schemas for SQL and NoSQL profiles.",
    action: "Manage connections",
  },
  {
    href: "/migrations",
    title: "Migrations",
    description: "Create definitions, run dry-run previews, inspect events, and cancel jobs.",
    action: "Open migrations",
  },
  {
    href: "/settings",
    title: "Settings",
    description: "Inspect account security status, rotate credentials, and clear local state.",
    action: "Open settings",
  },
];

export function OverviewDashboard() {
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");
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
    { label: "Cancelled", count: cancelledCount, color: "#94a3b8" },
  ];

  const recordData: ChartDatum[] = [
    { label: "Succeeded", count: succeededRecords, color: "#10b981" },
    { label: "Skipped", count: skippedRecords, color: "#f59e0b" },
    { label: "Failed", count: failedRecords, color: "#ef4444" },
  ];

  const kpis = [
    { label: "Connections", value: connectionCount, icon: Database, tone: "text-accent-text" },
    { label: "Active migrations", value: activeCount, icon: Activity, tone: "text-blue-500" },
    { label: "Completed", value: completedCount, icon: CheckCircle2, tone: "text-emerald-500" },
    { label: "Failed", value: failedCount, icon: AlertTriangle, tone: "text-red-500" },
  ];

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">Overview</h1>
          <p className="mt-1 text-sm text-muted-text">
            Database migration control center
          </p>
        </div>
        <Link href="/migrations" className={buttonVariants()}>
          <Plus className="h-4 w-4" />
          New migration
        </Link>
      </header>

      <Card>
        <CardContent className="flex flex-wrap items-center gap-3 p-4">
          <Input
            className="max-w-[180px]"
            placeholder="Username"
            aria-label="Username"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
          />
          <Input
            className="max-w-[220px]"
            type="password"
            placeholder="Password"
            aria-label="Password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
          <Button
            variant="secondary"
            onClick={loadStats}
            disabled={loading || !username || !password}
          >
            {loading ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <RefreshCw className="h-4 w-4" />
            )}
            {loading ? "Loading..." : "Load live metrics"}
          </Button>
          {error && (
            <span role="alert" className="text-sm text-red-500">
              {error}
            </span>
          )}
        </CardContent>
      </Card>

      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {kpis.map(({ label, value, icon: Icon, tone }) => (
          <Card key={label}>
            <CardHeader className="flex flex-row items-center justify-between pb-2">
              <CardDescription>{label}</CardDescription>
              <Icon className={`h-4 w-4 ${tone}`} />
            </CardHeader>
            <CardContent>
              <p className="text-3xl font-semibold tracking-tight text-primary">
                {loaded ? <CountUp value={value} /> : "—"}
              </p>
            </CardContent>
          </Card>
        ))}
      </section>

      <section className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>Jobs by status</CardTitle>
            <CardDescription>Live distribution across loaded migration jobs.</CardDescription>
          </CardHeader>
          <CardContent>
            <StatusBarChart data={statusData} />
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle>Record outcomes</CardTitle>
            <CardDescription>Succeeded, skipped, and failed record totals.</CardDescription>
          </CardHeader>
          <CardContent>
            <RecordsDonutChart data={recordData} />
          </CardContent>
        </Card>
      </section>

      <section className="grid gap-4 md:grid-cols-3">
        {quickLinks.map((card) => (
          <Link key={card.href} href={card.href} className="group block">
            <Card className="flex h-full flex-col justify-between transition-colors group-hover:border-strong">
              <CardHeader>
                <CardTitle>{card.title}</CardTitle>
                <CardDescription>{card.description}</CardDescription>
              </CardHeader>
              <CardContent>
                <span className="inline-flex items-center gap-1.5 text-sm font-medium text-accent-text">
                  {card.action}
                  <ArrowRight className="h-4 w-4 transition-transform group-hover:translate-x-0.5" />
                </span>
              </CardContent>
            </Card>
          </Link>
        ))}
      </section>
    </div>
  );
}
