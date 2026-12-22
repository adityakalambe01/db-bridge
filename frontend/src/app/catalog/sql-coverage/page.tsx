"use client";

import { useState } from "react";
import { AppShell } from "@/components/app-shell";
import { AuthBar } from "@/components/auth-bar";
import { useCredentials } from "@/components/credentials-context";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Select } from "@/components/ui/input";
import { apiRequest } from "@/lib/api-client";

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
  const { username, password } = useCredentials();
  const [profiles, setProfiles] = useState<SqlDialectProfile[]>([]);
  const [phase, setPhase] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  async function loadProfiles(nextPhase = phase) {
    setError("");
    setLoading(true);
    try {
      const query = nextPhase ? `?phase=${encodeURIComponent(nextPhase)}` : "";
      const data = await apiRequest<SqlDialectProfile[]>(`/api/v1/sql/profiles${query}`, {
        username,
        password,
      });
      setProfiles(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load SQL dialect profiles.");
    } finally {
      setLoading(false);
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 className="text-2xl font-semibold tracking-tight">SQL Dialect Profiles</h1>
            <p className="mt-1 text-sm text-muted-text">
              Wire compatibility or JDBC connectivity never grants DDL or migration-pair support.
            </p>
          </div>
          <Select
            className="w-[210px]"
            value={phase}
            onChange={(e) => {
              setPhase(e.target.value);
              if (password) void loadProfiles(e.target.value);
            }}
            aria-label="Filter SQL phase"
          >
            {PHASES.map((p) => (
              <option key={p || "ALL"} value={p}>
                {p || "All SQL Phases (2–5)"}
              </option>
            ))}
          </Select>
        </header>

        <AuthBar actionLabel="Load SQL profiles" loading={loading} onLoad={() => void loadProfiles()} error={error} />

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
              <CardContent className="space-y-2 text-sm text-secondary">
                <p>{p.wireCompatibilityCaveat}</p>
                <p className="text-xs text-muted-text">License: {p.licenseNote}</p>
                {p.limitations.length > 0 && (
                  <ul className="list-disc pl-4 text-xs text-muted-text">
                    {p.limitations.map((item) => (
                      <li key={item}>{item}</li>
                    ))}
                  </ul>
                )}
              </CardContent>
            </Card>
          ))}
        </div>
      </div>
    </AppShell>
  );
}
