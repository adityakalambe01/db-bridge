"use client";

import { useState } from "react";
import { Loader2, RefreshCw, SearchCode, ShieldCheck } from "lucide-react";
import { AppShell } from "@/components/app-shell";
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
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");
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
        <header>
          <h1 className="text-2xl font-semibold tracking-tight">Schema Explorer</h1>
          <p className="mt-1 text-sm text-muted-text">
            Run bounded live discovery and browse versioned structural schema snapshots.
          </p>
        </header>

        <div className="flex items-start gap-2 rounded-md border border-subtle bg-card px-4 py-3 text-xs text-muted-text">
          <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-accent-text" />
          <span>
            Only structural metadata and sampling confidence are stored in internal PostgreSQL.
            Customer table rows and document payloads are never copied into metadata storage.
          </span>
        </div>

        <Card>
          <CardHeader>
            <CardTitle>Select connection</CardTitle>
            <CardDescription>Load profiles using API credentials, then discover schema.</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="flex flex-wrap gap-3">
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
                onClick={loadProfiles}
                disabled={loading || !username || !password}
              >
                {loading ? <Loader2 className="h-4 w-4 animate-spin" /> : <RefreshCw className="h-4 w-4" />}
                Load profiles
              </Button>
            </div>

            {profiles.length > 0 && (
              <div className="flex flex-wrap items-center gap-3 pt-2">
                <Select
                  className="max-w-[300px]"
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
                  className="max-w-[120px]"
                  type="number"
                  min={1}
                  max={1000}
                  aria-label="Entity limit"
                  value={limit}
                  onChange={(e) => setLimit(e.target.value)}
                />
                <Button onClick={runDiscovery} disabled={loading || !selectedProfileId}>
                  <SearchCode className="h-4 w-4" />
                  Discover schema
                </Button>
                <Button variant="outline" onClick={refreshSnapshots} disabled={!selectedProfileId}>
                  Load snapshots
                </Button>
              </div>
            )}
          </CardContent>
        </Card>

        {error && (
          <p role="alert" className="rounded-md border border-red-800/50 bg-red-950/20 px-4 py-2 text-sm text-red-500">
            {error}
          </p>
        )}
        {message && (
          <p role="status" className="rounded-md border border-strong bg-card px-4 py-2 text-sm text-secondary">
            {message}
          </p>
        )}

        {discovery && <SchemaViewer discovery={discovery} snapshotId={snapshotId} />}

        {snapshots.length > 0 && (
          <Card>
            <CardHeader>
              <CardTitle className="text-sm">Recorded snapshots ({snapshots.length})</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-xs text-secondary">
              {snapshots.map((snap) => (
                <div
                  key={snap.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-subtle bg-input px-3 py-2"
                >
                  <code className="text-primary">{snap.id}</code>
                  <div className="flex items-center gap-2">
                    <span className="text-faint">{snap.discoveredAt}</span>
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
