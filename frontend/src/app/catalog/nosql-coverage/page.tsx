"use client";

import { useState } from "react";
import { AppShell } from "@/components/app-shell";
import { AuthBar } from "@/components/auth-bar";
import { useCredentials } from "@/components/credentials-context";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Select } from "@/components/ui/input";
import { apiRequest } from "@/lib/api-client";

type NoSqlModelProfile = {
  id: string;
  displayName: string;
  phase: string;
  family: string;
  testAccess: string;
  apiSurface: string;
  preservesTtl: boolean;
  supportsBoundedCursorScan: boolean;
  supportsWrites: boolean;
  requiresPartitionKey: boolean;
  derivedIndexState: boolean;
  preservesVectors: boolean;
  semanticCaveat: string;
  licenseNote: string;
  limitations: string[];
  requiredPolicies: string[];
};

const PHASES = ["", "NOSQL-P2", "NOSQL-P3", "NOSQL-P4", "NOSQL-P5", "NOSQL-P6", "NOSQL-P7", "VECTOR-BACKLOG"];
const FAMILIES = ["", "DOCUMENT", "KEY_VALUE", "WIDE_COLUMN", "GRAPH", "SEARCH", "TIME_SERIES", "VECTOR"];

export default function NoSqlCoveragePage() {
  const { username, password } = useCredentials();
  const [profiles, setProfiles] = useState<NoSqlModelProfile[]>([]);
  const [phase, setPhase] = useState("");
  const [family, setFamily] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  async function loadProfiles(nextPhase = phase, nextFamily = family) {
    setError("");
    setLoading(true);
    try {
      const params = new URLSearchParams();
      if (nextPhase) params.set("phase", nextPhase);
      if (nextFamily) params.set("family", nextFamily);
      const query = params.toString() ? `?${params.toString()}` : "";
      const data = await apiRequest<NoSqlModelProfile[]>(`/api/v1/nosql/profiles${query}`, {
        username,
        password,
      });
      setProfiles(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load NoSQL model profiles.");
    } finally {
      setLoading(false);
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 className="text-2xl font-semibold tracking-tight">NoSQL Model Profiles</h1>
            <p className="mt-1 text-sm text-muted-text">
              API compatibility never hides TTL, partition, edge, analyzer, retention, or vector-metric loss.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Select
              className="w-[200px]"
              value={phase}
              onChange={(e) => {
                setPhase(e.target.value);
                if (password) void loadProfiles(e.target.value, family);
              }}
              aria-label="Filter NoSQL phase"
            >
              {PHASES.map((p) => (
                <option key={p || "ALL"} value={p}>
                  {p || "All Phases"}
                </option>
              ))}
            </Select>
            <Select
              className="w-[170px]"
              value={family}
              onChange={(e) => {
                setFamily(e.target.value);
                if (password) void loadProfiles(phase, e.target.value);
              }}
              aria-label="Filter NoSQL family"
            >
              {FAMILIES.map((f) => (
                <option key={f || "ALL"} value={f}>
                  {f || "All Families"}
                </option>
              ))}
            </Select>
          </div>
        </header>

        <AuthBar actionLabel="Load NoSQL profiles" loading={loading} onLoad={() => void loadProfiles()} error={error} />

        <div className="grid gap-4 md:grid-cols-2">
          {profiles.map((p) => (
            <Card key={p.id}>
              <CardHeader className="pb-2">
                <div className="flex items-center justify-between gap-2">
                  <CardTitle className="text-base">{p.displayName}</CardTitle>
                  <Badge variant="outline">{p.phase}</Badge>
                </div>
                <div className="flex flex-wrap gap-2 text-xs">
                  <Badge variant="secondary">{p.family}</Badge>
                  <Badge variant="outline">{p.apiSurface}</Badge>
                  <Badge variant="outline">{p.testAccess}</Badge>
                  {p.derivedIndexState && <Badge variant="outline">Derived index</Badge>}
                  {p.preservesVectors && <Badge variant="outline">Vectors</Badge>}
                  {p.requiresPartitionKey && <Badge variant="outline">Partition key</Badge>}
                </div>
              </CardHeader>
              <CardContent className="space-y-2 text-sm text-secondary">
                <p>{p.semanticCaveat}</p>
                <p className="text-xs text-muted-text">License: {p.licenseNote}</p>
                {p.requiredPolicies.length > 0 && (
                  <p className="text-xs text-muted-text">
                    Policies: {p.requiredPolicies.join(", ")}
                  </p>
                )}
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
