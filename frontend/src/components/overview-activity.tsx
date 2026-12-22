"use client";

import Link from "next/link";
import { ArrowRight } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { buttonVariants } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import type { MigrationJob } from "@/app/migrations/migration-client";

const WORKSPACE_MODULES = [
  {
    href: "/connections",
    title: "Connections",
    description: "Structured & URI profiles, secret masking, independent source/target tests.",
  },
  {
    href: "/schema",
    title: "Schema Explorer",
    description: "Browse versioned schema snapshots, indexes, FKs, and sampling confidence.",
  },
  {
    href: "/migrations",
    title: "Migration Wizard",
    description: "Guided flow with capability filtering, dry-run preview, and live progress.",
  },
  {
    href: "/reports",
    title: "Validation Reports",
    description: "Row counts, checksums, warning summaries, and JSON/CSV export.",
  },
];

function toneForStatus(status: MigrationJob["status"]) {
  if (status === "COMPLETED") return { dot: "bg-emerald-500", badge: "success" as const };
  if (status === "COMPLETED_WITH_WARNINGS") return { dot: "bg-amber-500", badge: "warning" as const };
  if (status === "FAILED") return { dot: "bg-red-500", badge: "destructive" as const };
  if (status === "CANCELLED") return { dot: "bg-slate-400", badge: "outline" as const };
  return { dot: "bg-blue-500", badge: "default" as const };
}

export function OverviewActivity({ jobs, loaded }: { jobs: MigrationJob[]; loaded: boolean }) {
  const recentJobs = [...jobs]
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
    .slice(0, 6);

  return (
    <section className="grid gap-4 lg:grid-cols-2">
      <Card>
        <CardHeader className="flex flex-row items-start justify-between gap-2">
          <div>
            <CardTitle>Recent activity timeline</CardTitle>
            <CardDescription>Redacted lifecycle events (no row values)</CardDescription>
          </div>
          <Link href="/history" className={buttonVariants({ variant: "outline", size: "sm" })}>
            View all
          </Link>
        </CardHeader>
        <CardContent>
          {recentJobs.length === 0 ? (
            <p className="text-sm text-muted-text">
              {loaded ? "No migration runs recorded yet." : "Load live metrics to view recent activity."}
            </p>
          ) : (
            <div className="space-y-3">
              {recentJobs.map((job) => {
                const tone = toneForStatus(job.status);
                return (
                  <div
                    key={job.id}
                    className="flex items-start gap-3 border-b border-subtle pb-3 last:border-0 last:pb-0"
                  >
                    <span className={`mt-1.5 h-2.5 w-2.5 shrink-0 rounded-full ${tone.dot}`} />
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="truncate font-mono text-xs text-primary">{job.id}</span>
                        <Badge variant={tone.badge}>{job.status.replaceAll("_", " ")}</Badge>
                      </div>
                      <p className="mt-1 text-xs text-faint">
                        {job.processedRecords.toLocaleString()} processed · {job.createdAt}
                      </p>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Workspace modules</CardTitle>
          <CardDescription>Jump into any workflow area</CardDescription>
        </CardHeader>
        <CardContent className="space-y-2.5">
          {WORKSPACE_MODULES.map((mod) => (
            <Link
              key={mod.href}
              href={mod.href}
              className="group block rounded-lg border border-subtle bg-card-elevated px-3.5 py-3 transition-colors hover:border-strong"
            >
              <div className="flex items-center justify-between gap-2">
                <strong className="text-sm font-semibold text-primary">{mod.title}</strong>
                <ArrowRight className="h-4 w-4 text-accent-text transition-transform group-hover:translate-x-0.5" />
              </div>
              <p className="mt-1 text-xs text-muted-text">{mod.description}</p>
            </Link>
          ))}
        </CardContent>
      </Card>
    </section>
  );
}
