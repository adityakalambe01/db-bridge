"use client";

import { useState } from "react";
import { RefreshCw, ShieldCheck } from "lucide-react";
import { AppShell } from "@/components/app-shell";
import { AuthBar } from "@/components/auth-bar";
import { useCredentials } from "@/components/credentials-context";
import { SchemaViewer } from "@/components/schema-viewer";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Input, Select } from "@/components/ui/input";
import {
  discoverSchema,
  listConnections,
  listSnapshots,
  type ConnectionProfile,
  type DiscoveryResult,
  type DiscoverySnapshot,
} from "../connections/connection-client";

export default function SchemaExplorerPage() {
  const { username, password } = useCredentials();
  const [profiles, setProfiles] = useState<ConnectionProfile[]>([]);
  const [selectedProfileId, setSelectedProfileId] = useState("");
  const [limit, setLimit] = useState("100");
  const [snapshots, setSnapshots] = useState<DiscoverySnapshot[]>([]);
  const [discovery, setDiscovery] = useState<DiscoveryResult | null>(null);
  const [snapshotId, setSnapshotId] = useState("");
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  async function loadProfiles() {
    setError("");
    setMessage("");
    setLoading(true);
    try {
      const list = await listConnections(username, password);
      setProfiles(list);
      if (list.length > 0 && !selectedProfileId) {
        setSelectedProfileId(list[0].id);
      }
      setMessage(`Loaded ${list.length} connection profiles.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load profiles.");
    } finally {
      setLoading(false);
    }
  }

  async function runDiscovery() {
    if (!selectedProfileId) return;
    setError("");
    setMessage("");
    setLoading(true);
    try {
      const parsedLimit = Math.max(1, Math.min(1000, Number.parseInt(limit, 10) || 100));
      const [result, history] = await Promise.all([
        discoverSchema(username, password, selectedProfileId, parsedLimit),
        listSnapshots(username, password, selectedProfileId),
      ]);
      setDiscovery(result.discovery);
      setSnapshotId(result.snapshotId);
      setSnapshots(history);
      setMessage(`Schema discovered into snapshot ${result.snapshotId}.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Schema discovery failed.");
    } finally {
      setLoading(false);
    }
  }

  async function refreshSnapshots() {
    if (!selectedProfileId) return;
    setError("");
    try {
      const history = await listSnapshots(username, password, selectedProfileId);
      setSnapshots(history);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load snapshots.");
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <header className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h1 className="text-2xl font-semibold tracking-tight">Schema Explorer</h1>
            <p className="mt-1 text-sm text-muted-text">
              Browse versioned discovery snapshots, constraints, indexes, and NoSQL profiling confidence
            </p>
          </div>
          {profiles.length > 0 && (
            <div className="flex flex-wrap items-center gap-2">
              <Select
                className="w-[220px]"
                aria-label="Connection profile"
                value={selectedProfileId}
                onChange={(e) => setSelectedProfileId(e.target.value)}
              >
                {profiles.map((profile) => (
                  <option key={profile.id} value={profile.id}>
                    {profile.name} ({profile.connectorId})
                  </option>
                ))}
              </Select>
              <Input
                className="w-[90px]"
                type="number"
                min={1}
                max={1000}
                aria-label="Entity limit"
                value={limit}
                onChange={(e) => setLimit(e.target.value)}
              />
              <Button onClick={runDiscovery} disabled={loading || !selectedProfileId}>
                <RefreshCw className="h-4 w-4" />
                Re-discover
              </Button>
            </div>
          )}
        </header>

        <AuthBar actionLabel="Load profiles" loading={loading} onLoad={loadProfiles} error={error} />

        <div className="flex items-start gap-2 rounded-lg border border-blue-500/30 bg-accent-soft px-4 py-3 text-xs text-secondary">
          <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-accent-text" />
          <span>
            <strong className="text-primary">Metadata only:</strong> Only structural schema snapshots and
            sampling statistics are persisted in internal PostgreSQL. Customer table/document rows are never stored here.
          </span>
        </div>

        {message && (
          <p role="status" className="rounded-md border border-strong bg-card px-4 py-2 text-sm text-secondary">
            {message}
          </p>
        )}

        {discovery && <SchemaViewer discovery={discovery} snapshotId={snapshotId} />}

        {snapshots.length > 0 && (
          <Card>
            <CardHeader className="flex flex-row items-center justify-between">
              <div>
                <CardTitle className="text-sm">Recorded snapshots ({snapshots.length})</CardTitle>
                <CardDescription>Versioned metadata snapshots for the selected profile.</CardDescription>
              </div>
              <Button size="sm" variant="outline" onClick={refreshSnapshots} disabled={!selectedProfileId}>
                Refresh snapshots
              </Button>
            </CardHeader>
            <CardContent className="space-y-2 text-xs text-secondary">
              {snapshots.map((snap) => (
                <div
                  key={snap.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-subtle bg-input px-3 py-2"
                >
                  <code className="text-primary">{snap.id}</code>
                  <div className="flex items-center gap-2">
                    <span className="font-mono text-faint">{snap.discoveredAt}</span>
                    {snap.id === snapshotId && <Badge variant="success">Active</Badge>}
                  </div>
                </div>
              ))}
            </CardContent>
          </Card>
        )}
      </div>
    </AppShell>
  );
}
