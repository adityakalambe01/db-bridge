"use client";

import { FormEvent, useState } from "react";
import Link from "next/link";

const apiBaseUrl =
  process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://127.0.0.1:8080";

export default function SettingsPage() {
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");
  const [nextUsername, setNextUsername] = useState("");
  const [nextPassword, setNextPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [message, setMessage] = useState("");
  const [status, setStatus] = useState("");

  async function loadStatus() {
    const authorization = `Basic ${btoa(`${username}:${password}`)}`;
    const response = await fetch(`${apiBaseUrl}/api/v1/account`, {
      headers: { Authorization: authorization }
    });
    if (!response.ok) {
      setStatus(`Status unavailable (${response.status})`);
      return;
    }
    const value = await response.json();
    setStatus(`Signed in as ${value.username}; forced password rotation: ${value.passwordChangeRequired}`);
  }

  async function endSessions() {
    const authorization = `Basic ${btoa(`${username}:${password}`)}`;
    const response = await fetch(`${apiBaseUrl}/api/v1/account/sessions`, {
      method: "DELETE",
      headers: { Authorization: authorization }
    });
    if (response.ok) {
      setPassword("");
      setNextPassword("");
      setConfirmation("");
      setStatus("");
      setMessage("Local credentials cleared. Basic authentication is stateless; server credentials were not revoked.");
    } else {
      setMessage(`Session end failed (${response.status})`);
    }
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    setMessage("");
    const authorization = `Basic ${btoa(`${username}:${password}`)}`;
    const response = await fetch(`${apiBaseUrl}/api/v1/account`, {
      method: "PUT",
      headers: {
        Authorization: authorization,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        currentPassword: password,
        username: nextUsername || undefined,
        newPassword: nextPassword || undefined,
        confirmation: confirmation || undefined
      })
    });
    if (!response.ok) {
      setMessage(`Change failed (${response.status})`);
      return;
    }
    const status = await response.json();
    setUsername(status.username);
    setPassword("");
    setNextPassword("");
    setConfirmation("");
    setMessage("Account settings updated.");
  }

  return (
    <main className="mx-auto min-h-screen max-w-xl p-8 text-slate-100">
      <Link className="text-sm text-blue-400" href="/">Back to overview</Link>
      <h1 className="mt-4 text-2xl font-semibold">Account settings</h1>
      <form className="mt-6 space-y-4" onSubmit={submit}>
        <MaskedField label="Current username" value={username}
          onChange={setUsername} type="text" />
        <MaskedField label="Current password" value={password}
          onChange={setPassword} type="password" />
        <MaskedField label="New username" value={nextUsername}
          onChange={setNextUsername} type="text" />
        <MaskedField label="New password" value={nextPassword}
          onChange={setNextPassword} type="password" />
        <MaskedField label="Confirm new password" value={confirmation}
          onChange={setConfirmation} type="password" />
        <button className="rounded-md bg-blue-600 px-4 py-2" type="submit">
          Save account changes
        </button>
      </form>
      <div className="mt-6 flex gap-3">
        <button className="rounded border border-slate-700 px-3 py-2" type="button"
          onClick={loadStatus}>
          View security status
        </button>
        <button className="rounded border border-slate-700 px-3 py-2" type="button"
          onClick={endSessions}>
          Clear local credentials
        </button>
      </div>
      {status && <p className="mt-4 text-sm" role="status">{status}</p>}
      {message && <p className="mt-4 text-sm" role="status">{message}</p>}
    </main>
  );
}

function MaskedField(props: {
  label: string;
  value: string;
  onChange: (value: string) => void;
  type: "text" | "password";
}) {
  return (
    <label className="block text-sm">
      {props.label}
      <input
        className="mt-1 w-full rounded border border-slate-700 bg-slate-900 px-3 py-2"
        type={props.type}
        value={props.value}
        onChange={(event) => props.onChange(event.target.value)}
        autoComplete={props.type === "password" ? "new-password" : "username"}
      />
    </label>
  );
}
