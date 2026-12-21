"use client";

import { useEffect, useState } from "react";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";

type SqlDialectProfile = {
  id: string;
  displayName: string;
  phase: string;
  testAccess: string;
  supportsDdl: boolean;
  supportsTransactions: boolean;
  requiresStaging: boolean;
  serializationRetryRequired: boolean;
  wireCompatibilityCaveat: string;
  licenseNote: string;
  limitations: string[];
};

const PHASES = ["", "SQL-P2", "SQL-P3", "SQL-P4", "SQL-P5"];

export default function SqlCoveragePage() {
  const [profiles, setProfiles] = useState<SqlDialectProfile[]>([]);
  const [phase, setPhase] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const query = phase ? `?phase=${encodeURIComponent(phase)}` : "";
    let cancelled = false;
    fetch(`/api/v1/sql/profiles${query}`)
      .then(async (res) => {
        if (!res.ok) throw new Error(`SQL profiles request failed (${res.status})`);
        return (await res.json()) as SqlDialectProfile[];
      })
      .then((data) => {
        if (!cancelled) {
          setProfiles(data);
          setError(null);
        }
      })
      .catch((err: Error) => {
        if (!cancelled) setError(err.message);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [phase]);

  return (
    <main className="mx-auto max-w-6xl space-y-6 p-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">SQL Dialect Profiles (Phase 07)</h1>
          <p className="text-sm text-muted-foreground">
            Wire compatibility or JDBC connectivity never grants DDL or migration-pair support.
          </p>
        </div>
        <select
          className="rounded border px-3 py-1.5 text-sm"
          value={phase}
          onChange={(e) => setPhase(e.target.value)}
          aria-label="Filter SQL phase"
        >
          {PHASES.map((p) => (
            <option key={p || "ALL"} value={p}>
              {p || "All SQL Phases (2–5)"}
            </option>
          ))}
        </select>
      </div>
      {error && <p className="text-sm text-destructive">{error}</p>}
      {loading && <p className="text-sm text-muted-foreground">Loading SQL dialect profiles…</p>}
      <div className="grid gap-4 md:grid-cols-2">
        {profiles.map((p) => (
          <Card key={p.id}>
            <CardHeader className="pb-2">
              <div className="flex items-center justify-between gap-2">
                <CardTitle className="text-base">{p.displayName}</CardTitle>
                <Badge variant="outline">{p.phase}</Badge>
              </div>
              <div className="flex flex-wrap gap-2 text-xs">
                <Badge variant="secondary">{p.testAccess}</Badge>
                {p.requiresStaging && <Badge variant="outline">Requires staging</Badge>}
                {p.serializationRetryRequired && <Badge variant="outline">40001 retry</Badge>}
              </div>
            </CardHeader>
            <CardContent className="space-y-2 text-sm">
              <p>{p.wireCompatibilityCaveat}</p>
              <p className="text-xs text-muted-foreground">License: {p.licenseNote}</p>
              {p.limitations.length > 0 && (
                <ul className="list-disc pl-4 text-xs text-muted-foreground">
                  {p.limitations.map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                </ul>
              )}
            </CardContent>
          </Card>
        ))}
      </div>
    </main>
  );
}
