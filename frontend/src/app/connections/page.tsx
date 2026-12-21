"use client";

import { FormEvent, useState } from "react";
import { CheckCircle2, Pencil, Plus, RefreshCw, SearchCode, Trash2 } from "lucide-react";
import { AppShell } from "@/components/app-shell";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input, Select } from "@/components/ui/input";
import {
  ConnectionProfile, createConnection, deleteConnection, discoverSchema,
  listConnections, testConnection, testSourceTarget, updateConnection
} from "./connection-client";

const PROVIDERS = [
  ["postgresql", "PostgreSQL"], ["mysql", "MySQL"], ["mariadb", "MariaDB"],
  ["sqlserver", "Microsoft SQL Server"], ["mongodb", "MongoDB"], ["redis", "Redis"],
  ["cassandra", "Apache Cassandra"], ["couchdb", "Apache CouchDB"],
  ["dynamodb", "Amazon DynamoDB"], ["couchbase", "Couchbase"], ["sqlite", "SQLite"],
] as const;

export default function ConnectionsPage() {
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");
  const [name, setName] = useState("");
  const [connectorId, setConnectorId] = useState("postgresql");
  const [uri, setUri] = useState("");
  const [secretReference, setSecretReference] = useState("");
  const [profiles, setProfiles] = useState<ConnectionProfile[]>([]);
  const [message, setMessage] = useState("");
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingOptions, setEditingOptions] = useState<Record<string, string>>({});
  const [discovered, setDiscovered] = useState<unknown>(null);
  const [sourceId, setSourceId] = useState("");
  const [targetId, setTargetId] = useState("");

  async function load() {
    if (!password) return;
    try {
      setProfiles(await listConnections(username, password));
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Could not load connections.");
    }
  }

  async function create(event: FormEvent) {
    event.preventDefault();
    try {
      const payload = {
        name,
        connectorId,
        uri: uri || undefined,
        options: editingId ? editingOptions : undefined,
        secretReference: secretReference || undefined,
        timeoutSeconds: 10
      };
      const profile = editingId
        ? await updateConnection(username, password, editingId, payload)
        : await createConnection(username, password, payload);
      setProfiles((current) => editingId
        ? current.map((item) => item.id === editingId ? profile : item)
        : [...current, profile]);
      setName("");
      setUri("");
      setSecretReference("");
      setEditingId(null);
      setMessage(editingId ? "Connection profile updated." : "Connection profile created.");
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Could not create profile.");
    }
  }

  async function test(profile: ConnectionProfile) {
    try {
      await testConnection(username, password, profile.id);
      setMessage(`Connection test succeeded: ${profile.name}`);
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Connection test failed.");
    }
  }

  async function inspect(profile: ConnectionProfile) {
    try {
      const result = await discoverSchema(username, password, profile.id);
      setDiscovered(result.discovery);
      setMessage(`Schema discovered into snapshot ${result.snapshotId}`);
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Schema discovery failed.");
    }
  }

  function edit(profile: ConnectionProfile) {
    setEditingId(profile.id);
    setName(profile.name);
    setConnectorId(profile.connectorId);
    setSecretReference(profile.secretReference ?? "");
    setEditingOptions(profile.options);
    setUri("");
  }

  async function remove(profile: ConnectionProfile) {
    try {
      await deleteConnection(username, password, profile.id);
      setProfiles((current) => current.filter((item) => item.id !== profile.id));
      setMessage(`Connection profile deleted: ${profile.name}`);
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Could not delete profile.");
    }
  }

  async function testSelection() {
    if (!sourceId || !targetId) {
      setMessage("Select both a source and a target profile.");
      return;
    }
    try {
      const result = await testSourceTarget(username, password, sourceId, targetId);
      const failed = [
        result.source.reachable ? null : `Source: ${result.source.error || "failed"}`,
        result.target.reachable ? null : `Target: ${result.target.error || "failed"}`
      ].filter(Boolean);
      setMessage(failed.length ? failed.join("; ") : "Source and target connection tests succeeded.");
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Selection test failed.");
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <header>
          <h1 className="text-2xl font-semibold tracking-tight">Connection profiles</h1>
          <p className="mt-1 text-sm text-muted-text">
            Create, test, edit, and discover schemas for SQL and NoSQL database profiles.
          </p>
        </header>

        <Card>
          <CardHeader>
            <CardTitle>{editingId ? "Edit profile" : "Create profile"}</CardTitle>
            <CardDescription>Enter API credentials and database connection details.</CardDescription>
          </CardHeader>
          <CardContent>
            <form className="space-y-4" onSubmit={create}>
              <div className="grid gap-3 md:grid-cols-2">
                <label className="block space-y-1 text-sm text-secondary">
                  <span>Username</span>
                  <Input aria-label="Username" value={username} onChange={e => setUsername(e.target.value)} />
                </label>
                <label className="block space-y-1 text-sm text-secondary">
                  <span>Password</span>
                  <Input aria-label="Password" type="password" value={password} onChange={e => setPassword(e.target.value)} />
                </label>
                <label className="block space-y-1 text-sm text-secondary">
                  <span>Profile name</span>
                  <Input aria-label="Profile name" placeholder="e.g. Primary Postgres" value={name} onChange={e => setName(e.target.value)} required />
                </label>
                <label className="block space-y-1 text-sm text-secondary">
                  <span>Provider</span>
                  <Select aria-label="Provider" value={connectorId} onChange={e => setConnectorId(e.target.value)}>
                    {PROVIDERS.map(([id, label]) => <option key={id} value={id}>{label}</option>)}
                  </Select>
                </label>
                <label className="block space-y-1 text-sm text-secondary">
                  <span>Connection URI</span>
                  <Input aria-label="Connection URI" type="password" placeholder="jdbc:postgresql://..." value={uri} onChange={e => setUri(e.target.value)} />
                </label>
                <label className="block space-y-1 text-sm text-secondary">
                  <span>Secret reference</span>
                  <Input aria-label="Secret reference" placeholder="Optional secret ref" value={secretReference} onChange={e => setSecretReference(e.target.value)} />
                </label>
              </div>
              <div className="flex flex-wrap gap-2">
                <Button type="submit">
                  <Plus className="h-4 w-4" />
                  {editingId ? "Update profile" : "Create profile"}
                </Button>
                <Button type="button" variant="secondary" onClick={load} disabled={!password}>
                  <RefreshCw className="h-4 w-4" /> Load profiles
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

        <Card>
          <CardHeader><CardTitle>Migration endpoints</CardTitle></CardHeader>
          <CardContent className="grid gap-3 md:grid-cols-3">
            <Select aria-label="Source profile" value={sourceId} onChange={e => setSourceId(e.target.value)}>
              <option value="">Select source</option>
              {profiles.map(p => <option key={p.id} value={p.id}>{p.name}</option>)}
            </Select>
            <Select aria-label="Target profile" value={targetId} onChange={e => setTargetId(e.target.value)}>
              <option value="">Select target</option>
              {profiles.map(p => <option key={p.id} value={p.id}>{p.name}</option>)}
            </Select>
            <Button type="button" variant="outline" onClick={testSelection}>
              <CheckCircle2 className="h-4 w-4" /> Test source and target
            </Button>
          </CardContent>
        </Card>

        <Card>
          <CardHeader><CardTitle>Saved profiles ({profiles.length})</CardTitle></CardHeader>
          <CardContent>
            {profiles.length === 0 ? (
              <p className="text-sm text-muted-text">No profiles loaded yet.</p>
            ) : (
              <ul className="space-y-2">
                {profiles.map(profile => (
                  <li key={profile.id} className="flex flex-wrap items-center justify-between gap-3 rounded-md border border-subtle bg-input px-4 py-3 text-sm">
                    <span className="flex items-center gap-2">
                      <strong className="text-primary">{profile.name}</strong>
                      <Badge variant="secondary">{profile.connectorId}</Badge>
                    </span>
                    <div className="flex flex-wrap gap-2">
                      <Button size="sm" variant="outline" onClick={() => test(profile)}><CheckCircle2 className="h-3.5 w-3.5" /> Test</Button>
                      <Button size="sm" variant="outline" onClick={() => inspect(profile)}><SearchCode className="h-3.5 w-3.5" /> Browse schema</Button>
                      <Button size="sm" variant="outline" onClick={() => edit(profile)}><Pencil className="h-3.5 w-3.5" /> Edit</Button>
                      <Button size="sm" variant="destructive" onClick={() => remove(profile)}><Trash2 className="h-3.5 w-3.5" /> Delete</Button>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </CardContent>
        </Card>

        {discovered !== null && (
          <Card><CardContent className="p-4"><pre className="overflow-auto text-xs text-secondary">{JSON.stringify(discovered, null, 2)}</pre></CardContent></Card>
        )}
        {message && (
          <p role="status" className="rounded-md border border-strong bg-card px-4 py-2 text-sm text-secondary">{message}</p>
        )}
      </div>
    </AppShell>
  );
}
