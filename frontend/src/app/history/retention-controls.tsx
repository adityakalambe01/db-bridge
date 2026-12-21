"use client";

import { useState } from "react";
import { ShieldAlert, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Select } from "@/components/ui/input";
import { deleteMigrationJob, type MigrationJob } from "../migrations/migration-client";

const TERMINAL = new Set(["COMPLETED", "COMPLETED_WITH_WARNINGS", "FAILED", "CANCELLED"]);
const RETENTION_OPTIONS = [7, 30, 90, 180, 365];

type AuditEntry = {
  timestamp: string;
  olderThanDays: number;
  deletedCount: number;
};

type Props = {
  username: string;
  password: string;
  jobs: MigrationJob[];
  onPurged: (deletedIds: string[]) => void;
  onError: (message: string) => void;
};

export function RetentionControls({ username, password, jobs, onPurged, onError }: Props) {
  const [days, setDays] = useState(90);
  const [nowMs, setNowMs] = useState(() => Date.now());
  const [confirmed, setConfirmed] = useState(false);
  const [running, setRunning] = useState(false);
  const [audit, setAudit] = useState<AuditEntry[]>([]);

  const cutoffMs = nowMs - days * 86_400_000;
  const eligible = jobs.filter(
    (job) => TERMINAL.has(job.status) && Date.parse(job.createdAt) < cutoffMs
  );

  async function purge() {
    if (!confirmed || eligible.length === 0) return;
    setRunning(true);
    onError("");
    const deleted: string[] = [];
    try {
      for (const job of eligible) {
        await deleteMigrationJob(username, password, job.id);
        deleted.push(job.id);
      }
      setConfirmed(false);
      setAudit((prev) => [
        { timestamp: new Date().toISOString(), olderThanDays: days, deletedCount: deleted.length },
        ...prev,
      ]);
      onPurged(deleted);
    } catch (err) {
      if (deleted.length > 0) onPurged(deleted);
      onError(err instanceof Error ? err.message : "Retention deletion failed.");
    } finally {
      setRunning(false);
    }
  }

  return (
    <Card>
      <CardHeader className="pb-2">
        <CardTitle className="flex items-center gap-2 text-sm">
          <ShieldAlert className="h-4 w-4 text-amber-500" />
          Retention &amp; deletion controls
        </CardTitle>
        <CardDescription className="text-xs">
          History is never silently purged. Only terminal jobs older than the selected cutoff can be deleted.
        </CardDescription>
      </CardHeader>
      <CardContent className="space-y-3 text-xs text-secondary">
        <div className="flex flex-wrap items-center gap-3">
          <label className="flex items-center gap-2">
            <span>Older than</span>
            <Select
              className="w-[120px]"
              aria-label="Retention cutoff in days"
              value={String(days)}
              onChange={(e) => {
                setDays(Number(e.target.value));
                setNowMs(Date.now());
                setConfirmed(false);
              }}
            >
              {RETENTION_OPTIONS.map((option) => (
                <option key={option} value={option}>{option} days</option>
              ))}
            </Select>
          </label>
          <span className="text-faint">Eligible terminal jobs: <strong className="text-primary">{eligible.length}</strong></span>
          <label className="flex items-center gap-2">
            <input type="checkbox" checked={confirmed} onChange={(e) => setConfirmed(e.target.checked)} />
            Confirm permanent deletion
          </label>
          <Button
            size="sm"
            variant="destructive"
            disabled={running || !confirmed || eligible.length === 0 || !username || !password}
            onClick={purge}
          >
            <Trash2 className="h-3.5 w-3.5" />
            {running ? "Deleting..." : "Purge eligible"}
          </Button>
        </div>
        {audit.length > 0 && (
          <ul className="space-y-1 border-t border-subtle pt-2 font-mono text-[11px] text-faint">
            {audit.map((entry, idx) => (
              <li key={idx}>
                {entry.timestamp} — deleted {entry.deletedCount} job(s) older than {entry.olderThanDays} days
              </li>
            ))}
          </ul>
        )}
      </CardContent>
    </Card>
  );
}
