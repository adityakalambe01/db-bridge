"use client";

import { useEffect, useState } from "react";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";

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
  const [profiles, setProfiles] = useState<NoSqlModelProfile[]>([]);
  const [phase, setPhase] = useState("");
  const [family, setFamily] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const params = new URLSearchParams();
    if (phase) params.set("phase", phase);
    if (family) params.set("family", family);
    const query = params.toString() ? `?${params.toString()}` : "";
    let cancelled = false;
    fetch(`/api/v1/nosql/profiles${query}`)
      .then(async (res) => {
        if (!res.ok) throw new Error(`NoSQL profiles request failed (${res.status})`);
        return (await res.json()) as NoSqlModelProfile[];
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
  }, [phase, family]);

  return (
    <main className="mx-auto max-w-6xl space-y-6 p-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">NoSQL Model Profiles (Phase 08)</h1>
          <p className="text-sm text-muted-foreground">
            API compatibility never hides TTL, partition, edge, analyzer, retention, or vector-metric loss.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <select
            className="rounded border px-3 py-1.5 text-sm"
            value={phase}
            onChange={(e) => {
              setLoading(true);
              setError(null);
              setPhase(e.target.value);
            }}
            aria-label="Filter NoSQL phase"
          >
            {PHASES.map((p) => (
              <option key={p || "ALL"} value={p}>
                {p || "All Phases (2–7 & Vector)"}
              </option>
            ))}
          </select>
          <select
            className="rounded border px-3 py-1.5 text-sm"
            value={family}
            onChange={(e) => {
              setLoading(true);
              setError(null);
              setFamily(e.target.value);
            }}
            aria-label="Filter NoSQL family"
          >
            {FAMILIES.map((f) => (
              <option key={f || "ALL"} value={f}>
                {f || "All Families"}
              </option>
            ))}
          </select>
        </div>
      </div>
      {error && <p className="text-sm text-destructive">{error}</p>}
      {loading && <p className="text-sm text-muted-foreground">Loading NoSQL model profiles…</p>}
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
            <CardContent className="space-y-2 text-sm">
              <p>{p.semanticCaveat}</p>
              <p className="text-xs text-muted-foreground">License: {p.licenseNote}</p>
              {p.requiredPolicies.length > 0 && (
                <p className="text-xs text-muted-foreground">
                  Policies: {p.requiredPolicies.join(", ")}
                </p>
              )}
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
