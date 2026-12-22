"use client";

import { FormEvent, useState } from "react";
import { Plus, RefreshCw } from "lucide-react";
import { AppShell } from "@/components/app-shell";
import { AuthBar } from "@/components/auth-bar";
import { useCredentials } from "@/components/credentials-context";
import { SchemaViewer } from "@/components/schema-viewer";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input, Select } from "@/components/ui/input";
import {
  ConnectionProfile, DiscoveryResult, createConnection, deleteConnection, discoverSchema,
  listConnections, testConnection, testSourceTarget, updateConnection
} from "./connection-client";
import {
  ConnectionFormFields, EMPTY_STRUCTURED, fromOptionsRecord, toOptionsRecord, type StructuredOptions
} from "./connection-form-fields";
import { EndpointTestCard } from "./endpoint-test-card";
import { SavedProfilesCard } from "./saved-profiles-card";

const PROVIDERS = [
  ["postgresql", "PostgreSQL"], ["mysql", "MySQL"], ["mariadb", "MariaDB"],
  ["sqlserver", "Microsoft SQL Server"], ["mongodb", "MongoDB"], ["redis", "Redis"],
  ["cassandra", "Apache Cassandra"], ["couchdb", "Apache CouchDB"],
  ["dynamodb", "Amazon DynamoDB"], ["couchbase", "Couchbase"], ["sqlite", "SQLite"],
] as const;

export default function ConnectionsPage() {
  const { username, password } = useCredentials();
  const [name, setName] = useState("");
  const [connectorId, setConnectorId] = useState("postgresql");
  const [uri, setUri] = useState("");
  const [inputMode, setInputMode] = useState<"uri" | "structured">("structured");
  const [structured, setStructured] = useState<StructuredOptions>(EMPTY_STRUCTURED);
  const [secretReference, setSecretReference] = useState("");
  const [profiles, setProfiles] = useState<ConnectionProfile[]>([]);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingOptions, setEditingOptions] = useState<Record<string, string>>({});
  const [discovered, setDiscovered] = useState<DiscoveryResult | null>(null);
  const [snapshotId, setSnapshotId] = useState("");
  const [sourceId, setSourceId] = useState("");
  const [targetId, setTargetId] = useState("");

  async function load() {
    if (!password) return;
    setError(""); setLoading(true);
    try {
      setProfiles(await listConnections(username, password));
      setMessage("Connection profiles loaded.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load connections.");
    } finally { setLoading(false); }
  }

  async function create(event: FormEvent) {
    event.preventDefault();
    setError("");
    try {
      const builtOptions = inputMode === "structured"
        ? toOptionsRecord(connectorId, structured)
        : (editingId ? editingOptions : undefined);
      const payload = {
        name,
        connectorId,
        uri: inputMode === "uri" ? (uri || undefined) : undefined,
        options: builtOptions && Object.keys(builtOptions).length > 0 ? builtOptions : undefined,
        secretReference: secretReference || undefined,
        password: structured.password || undefined,
        timeoutSeconds: 10,
      };
      const profile = editingId
        ? await updateConnection(username, password, editingId, payload)
        : await createConnection(username, password, payload);
      setProfiles((current) => editingId
        ? current.map((item) => item.id === editingId ? profile : item)
        : [...current, profile]);
      setName(""); setUri(""); setSecretReference("");
      setStructured((curr) => ({ ...curr, password: "" }));
      setEditingId(null);
      setMessage(editingId ? "Connection profile updated." : "Connection profile created.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not save profile.");
    }
  }

  async function test(profile: ConnectionProfile) {
    setError("");
    try {
      await testConnection(username, password, profile.id);
      setMessage(`Connection test succeeded: ${profile.name}`);
    } catch (err) { setError(err instanceof Error ? err.message : "Connection test failed."); }
  }

  async function inspect(profile: ConnectionProfile) {
    setError("");
    try {
      const result = await discoverSchema(username, password, profile.id);
      setDiscovered(result.discovery); setSnapshotId(result.snapshotId);
      setMessage(`Schema discovered into snapshot ${result.snapshotId}`);
    } catch (err) { setError(err instanceof Error ? err.message : "Schema discovery failed."); }
  }

  function edit(profile: ConnectionProfile) {
    const opts = profile.options ?? {};
    setEditingId(profile.id); setName(profile.name); setConnectorId(profile.connectorId);
    setSecretReference(profile.secretReference ?? ""); setEditingOptions(opts);
    setUri(""); setInputMode("structured"); setStructured(fromOptionsRecord(opts));
  }

  async function remove(profile: ConnectionProfile) {
    setError("");
    try {
      await deleteConnection(username, password, profile.id);
      setProfiles((current) => current.filter((item) => item.id !== profile.id));
      setMessage(`Connection profile deleted: ${profile.name}`);
    } catch (err) { setError(err instanceof Error ? err.message : "Could not delete profile."); }
  }

  async function testSelection() {
    if (!sourceId || !targetId) {
      setMessage("Select both a source and a target profile.");
      return;
    }
    setError("");
    try {
      const result = await testSourceTarget(username, password, sourceId, targetId);
      const failed = [
        result.source.reachable ? null : `Source: ${result.source.error || "failed"}`,
        result.target.reachable ? null : `Target: ${result.target.error || "failed"}`,
      ].filter(Boolean);
      setMessage(failed.length ? failed.join("; ") : "Source and target connection tests succeeded.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Selection test failed.");
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <header className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h1 className="text-2xl font-semibold tracking-tight">Connections</h1>
            <p className="mt-1 text-sm text-muted-text">
              Manage source &amp; target profiles independently from DB Bridge&apos;s internal metadata PostgreSQL
            </p>
          </div>
          <div className="inline-flex rounded-lg border border-subtle bg-input p-1">
            <button
              type="button"
              onClick={() => setInputMode("structured")}
              className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${inputMode === "structured" ? "bg-muted text-primary" : "text-muted-text hover:text-primary"}`}
            >
              Structured fields
            </button>
            <button
              type="button"
              onClick={() => setInputMode("uri")}
              className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${inputMode === "uri" ? "bg-muted text-primary" : "text-muted-text hover:text-primary"}`}
            >
              Connection URI
            </button>
          </div>
        </header>

        <AuthBar actionLabel="Load profiles" loading={loading} onLoad={load} error={error} />

        <Card>
          <CardHeader>
            <CardTitle>{editingId ? "Edit connection profile" : "Create connection profile"}</CardTitle>
            <CardDescription>Provider-specific validation, SSRF checks, and write-only secret handling.</CardDescription>
          </CardHeader>
          <CardContent>
            <form className="space-y-4" onSubmit={create}>
              <div className="grid gap-3 md:grid-cols-3">
                <label className="block space-y-1 text-xs font-medium text-secondary">
                  <span>Display name</span>
                  <Input aria-label="Profile name" placeholder="e.g. Primary Postgres" value={name} onChange={e => setName(e.target.value)} required />
                </label>
                <label className="block space-y-1 text-xs font-medium text-secondary">
                  <span>Database provider</span>
                  <Select aria-label="Provider" value={connectorId} onChange={e => setConnectorId(e.target.value)}>
                    {PROVIDERS.map(([id, label]) => <option key={id} value={id}>{label}</option>)}
                  </Select>
                </label>
                <label className="block space-y-1 text-xs font-medium text-secondary">
                  <span>Secret reference</span>
                  <Input aria-label="Secret reference" placeholder="Optional secret ref" value={secretReference} onChange={e => setSecretReference(e.target.value)} />
                </label>
              </div>
              <div className="grid gap-3 md:grid-cols-2">
                <ConnectionFormFields
                  connectorId={connectorId}
                  mode={inputMode}
                  uri={uri}
                  structured={structured}
                  onModeChange={setInputMode}
                  onUriChange={setUri}
                  onStructuredChange={setStructured}
                />
              </div>
              <div className="flex flex-wrap gap-2">
                <Button type="submit" disabled={!password}>
                  <Plus className="h-4 w-4" />
                  {editingId ? "Update profile" : "Save profile"}
                </Button>
                <Button type="button" variant="outline" onClick={load} disabled={!password}>
                  <RefreshCw className="h-4 w-4" /> Refresh
                </Button>
                {editingId && (
                  <Button type="button" variant="outline" onClick={() => setEditingId(null)}>
                    Cancel edit
                  </Button>
                )}
              </div>
            </form>
          </CardContent>
        </Card>

        <EndpointTestCard
          profiles={profiles}
          sourceId={sourceId}
          targetId={targetId}
          disabled={!password}
          onSourceChange={setSourceId}
          onTargetChange={setTargetId}
          onTest={testSelection}
        />

        <SavedProfilesCard
          profiles={profiles}
          onTest={test}
          onInspect={inspect}
          onEdit={edit}
          onDelete={remove}
        />

        {discovered !== null && <SchemaViewer discovery={discovered} snapshotId={snapshotId} />}
        {message && (
          <p role="status" className="rounded-md border border-strong bg-card px-4 py-2 text-sm text-secondary">{message}</p>
        )}
      </div>
    </AppShell>
  );
}
