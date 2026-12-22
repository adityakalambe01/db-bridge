"use client";

import Link from "next/link";
import { useState } from "react";
import { Info } from "lucide-react";
import { AppShell } from "@/components/app-shell";
import { AuthBar } from "@/components/auth-bar";
import { useCredentials } from "@/components/credentials-context";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { apiRequest } from "@/lib/api-client";

type CatalogEntry = {
  id: string;
  displayName: string;
  family: string;
  track: string;
  phase: string;
  status: string;
  driverOrProtocol: string;
  licenseNote: string;
  rationale: string;
};

const FAMILIES = [
  "",
  "SQL",
  "DOCUMENT",
  "KEY_VALUE",
  "WIDE_COLUMN",
  "GRAPH",
  "SEARCH",
  "TIME_SERIES",
  "VECTOR",
];

function statusVariant(status: string) {
  const s = status.toUpperCase();
  if (s.includes("VERIFIED") || s.includes("SUPPORTED")) return "success" as const;
  if (s.includes("PARTIAL") || s.includes("PLANNED")) return "default" as const;
  return "outline" as const;
}

export default function CatalogPage() {
  const { username, password } = useCredentials();
  const [entries, setEntries] = useState<CatalogEntry[]>([]);
  const [family, setFamily] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [loaded, setLoaded] = useState(false);

  async function loadCatalog(nextFamily = family) {
    setError("");
    setLoading(true);
    try {
      const query = nextFamily ? `?family=${encodeURIComponent(nextFamily)}` : "";
      const data = await apiRequest<CatalogEntry[]>(`/api/v1/catalog${query}`, {
        username,
        password,
      });
      setEntries(data);
      setLoaded(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load connector catalog.");
    } finally {
      setLoading(false);
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <header className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h1 className="text-2xl font-semibold tracking-tight">Connectors</h1>
            <p className="mt-1 text-sm text-muted-text">
              Extensible SQL &amp; NoSQL coverage catalog with honest capability status
            </p>
            <div className="mt-2 flex flex-wrap gap-3 text-xs text-accent-text">
              <Link className="underline underline-offset-2" href="/catalog/sql-coverage">
                SQL dialect profiles
              </Link>
              <Link className="underline underline-offset-2" href="/catalog/nosql-coverage">
                NoSQL model profiles
              </Link>
            </div>
          </div>

          <div className="inline-flex flex-wrap gap-1 rounded-lg border border-subtle bg-input p-1">
            {FAMILIES.slice(0, 5).map((item) => (
              <button
                key={item || "all"}
                type="button"
                onClick={() => {
                  setFamily(item);
                  if (password) void loadCatalog(item);
                }}
                className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${family === item ? "bg-muted text-primary" : "text-muted-text hover:text-primary"}`}
              >
                {item || "All"}
              </button>
            ))}
          </div>
        </header>

        <AuthBar actionLabel="Load catalog" loading={loading} onLoad={() => void loadCatalog()} error={error} />

        <div className="flex items-start gap-2 rounded-lg border border-blue-500/30 bg-accent-soft px-4 py-3 text-xs text-secondary">
          <Info className="mt-0.5 h-4 w-4 shrink-0 text-accent-text" />
          <span>
            <strong className="text-primary">Pair coverage policy:</strong> Generic JDBC connectivity never
            implies full migration support. Source-to-target pairs are enabled only after pair-specific contract and integration tests pass.
          </span>
        </div>

        {!loaded ? (
          <p className="text-sm text-muted-text">Enter API credentials and click &quot;Load catalog&quot; to fetch live connector entries.</p>
        ) : (
          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
            {entries.map((entry) => (
              <Card key={entry.id} className="bg-card-elevated">
                <CardHeader className="pb-2">
                  <div className="flex items-center justify-between gap-2">
                    <CardTitle className="text-sm">{entry.displayName}</CardTitle>
                    <Badge variant={entry.track === "SQL" ? "default" : "secondary"}>{entry.family}</Badge>
                  </div>
                </CardHeader>
                <CardContent className="space-y-2 text-xs text-muted-text">
                  <p>{entry.rationale}</p>
                  <p className="text-[11px] text-faint">Driver: {entry.driverOrProtocol} · License: {entry.licenseNote}</p>
                  <div className="flex items-center justify-between pt-1">
                    <span className="text-[11px] text-faint">{entry.phase}</span>
                    <Badge variant={statusVariant(entry.status)}>{entry.status}</Badge>
                  </div>
                </CardContent>
              </Card>
            ))}
          </div>
        )}
      </div>
    </AppShell>
  );
}
