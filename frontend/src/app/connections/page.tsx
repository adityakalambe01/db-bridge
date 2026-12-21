"use client";

import { FormEvent, useState } from "react";
import Link from "next/link";
import {
  ConnectionProfile,
  createConnection,
  deleteConnection,
  discoverSchema,
  listConnections,
  testConnection,
  testSourceTarget,
  updateConnection
} from "./connection-client";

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
      const profile = editingId
        ? await updateConnection(username, password, editingId, {
            name,
            connectorId,
            uri: uri || undefined,
            options: editingId ? editingOptions : undefined,
            secretReference: secretReference || undefined,
            timeoutSeconds: 10
          })
        : await createConnection(username, password, {
        name,
        connectorId,
        uri: uri || undefined,
        secretReference: secretReference || undefined,
        timeoutSeconds: 10
      });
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
      setMessage(failed.length
        ? failed.join("; ")
        : "Source and target connection tests succeeded.");
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Selection test failed.");
    }
  }

  return (
    <main className="mx-auto min-h-screen max-w-3xl p-8 text-slate-100">
      <Link className="text-sm text-blue-400" href="/">Back to overview</Link>
      <h1 className="mt-4 text-2xl font-semibold">Connection profiles</h1>
      <form className="mt-6 space-y-3" onSubmit={create}>
        <input aria-label="Username" value={username} onChange={e => setUsername(e.target.value)} />
        <input aria-label="Password" type="password" value={password} onChange={e => setPassword(e.target.value)} />
        <input aria-label="Profile name" value={name} onChange={e => setName(e.target.value)} required />
        <select aria-label="Provider" value={connectorId} onChange={e => setConnectorId(e.target.value)}>
          <option value="postgresql">PostgreSQL</option>
          <option value="mysql">MySQL</option>
          <option value="mariadb">MariaDB</option>
          <option value="sqlserver">Microsoft SQL Server</option>
          <option value="mongodb">MongoDB</option>
          <option value="redis">Redis</option>
          <option value="cassandra">Apache Cassandra</option>
          <option value="couchdb">Apache CouchDB</option>
          <option value="dynamodb">Amazon DynamoDB</option>
          <option value="couchbase">Couchbase</option>
          <option value="sqlite">SQLite</option>
        </select>
        <input aria-label="Connection URI" type="password" value={uri} onChange={e => setUri(e.target.value)} />
        <input aria-label="Secret reference" value={secretReference} onChange={e => setSecretReference(e.target.value)} />
        <button type="submit">{editingId ? "Update profile" : "Create profile"}</button>
      </form>
      <button type="button" onClick={load}>Load profiles</button>
      <section className="mt-4 space-y-2">
        <h2 className="font-semibold">Migration endpoints</h2>
        <select aria-label="Source profile" value={sourceId}
          onChange={event => setSourceId(event.target.value)}>
          <option value="">Select source</option>
          {profiles.map(profile =>
            <option key={profile.id} value={profile.id}>{profile.name}</option>)}
        </select>
        <select aria-label="Target profile" value={targetId}
          onChange={event => setTargetId(event.target.value)}>
          <option value="">Select target</option>
          {profiles.map(profile =>
            <option key={profile.id} value={profile.id}>{profile.name}</option>)}
        </select>
        <button type="button" onClick={testSelection}>Test source and target</button>
      </section>
      <ul>{profiles.map(profile => (
        <li key={profile.id}>
          {profile.name} ({profile.connectorId})
          <button type="button" onClick={() => test(profile)}>Test</button>
          <button type="button" onClick={() => inspect(profile)}>Browse schema</button>
          <button type="button" onClick={() => edit(profile)}>Edit</button>
          <button type="button" onClick={() => remove(profile)}>Delete</button>
        </li>
      ))}</ul>
      {discovered !== null && (
        <pre className="mt-4 overflow-auto rounded bg-slate-950 p-3 text-xs">
          {JSON.stringify(discovered, null, 2)}
        </pre>
      )}
      {message && <p role="status">{message}</p>}
    </main>
  );
}
