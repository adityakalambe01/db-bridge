"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";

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

export default function CatalogPage() {
  const [entries, setEntries] = useState<CatalogEntry[]>([]);
  const [family, setFamily] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const query = family ? `?family=${encodeURIComponent(family)}` : "";
    let cancelled = false;
    fetch(`/api/v1/catalog${query}`)
      .then(async (res) => {
        if (!res.ok) {
          throw new Error(`Catalog request failed (${res.status})`);
        }
        return (await res.json()) as CatalogEntry[];
      })
      .then((data) => {
        if (!cancelled) {
          setEntries(data);
          setError(null);
        }
      })
      .catch((err: Error) => {
        if (!cancelled) {
          setError(err.message);
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [family]);

  return (
    <div className="space-y-6 p-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Connector Coverage Catalog</h1>
          <p className="text-sm text-muted-foreground">
            Live status directly from the engine registry. Generic JDBC connectivity never implies full migration support.
          </p>
          <div className="mt-2 flex flex-wrap gap-3 text-xs">
            <Link className="underline underline-offset-2" href="/catalog/sql-coverage">
              SQL dialect profiles (Phase 07)
            </Link>
            <Link className="underline underline-offset-2" href="/catalog/nosql-coverage">
              NoSQL model profiles (Phase 08)
            </Link>
          </div>
        </div>
        <select
          aria-label="Filter by family"
          className="rounded-md border px-3 py-2 text-sm"
          value={family}
          onChange={(e) => {
            setLoading(true);
            setError(null);
            setFamily(e.target.value);
          }}
        >
          {FAMILIES.map((item) => (
            <option key={item || "all"} value={item}>
              {item || "All families"}
            </option>
          ))}
        </select>
      </div>

      {error && (
        <Card>
          <CardContent className="p-4 text-sm text-red-600">{error}</CardContent>
        </Card>
      )}

      {loading ? (
        <p className="text-sm text-muted-foreground">Loading catalog...</p>
      ) : (
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          {entries.map((entry) => (
            <Card key={entry.id}>
              <CardHeader className="pb-2">
                <div className="flex items-center justify-between gap-2">
                  <CardTitle className="text-base">{entry.displayName}</CardTitle>
                  <Badge variant="outline">{entry.status}</Badge>
                </div>
              </CardHeader>
              <CardContent className="space-y-1 text-xs text-muted-foreground">
                <p>{entry.family} · {entry.phase} · {entry.driverOrProtocol}</p>
                <p>License: {entry.licenseNote}</p>
                <p className="pt-1 text-foreground">{entry.rationale}</p>
              </CardContent>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}
