"use client";

import { FormEvent, useState } from "react";
import Link from "next/link";
import {
  changeAccount,
  clearLocalCredentials,
  getAccountStatus,
  passwordValidationError
} from "./account-client";

export default function SettingsPage() {
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");
  const [nextUsername, setNextUsername] = useState("");
  const [nextPassword, setNextPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [message, setMessage] = useState("");
  const [status, setStatus] = useState("");

  async function loadStatus() {
    try {
      const value = await getAccountStatus(username, password);
      setStatus(`Signed in as ${value.username}; forced password rotation: ${value.passwordChangeRequired}`);
    } catch (error) {
      setStatus(errorMessage(error));
    }
  }

  async function endSessions() {
    try {
      await clearLocalCredentials(username, password);
      setPassword("");
      setNextPassword("");
      setConfirmation("");
      setStatus("");
      setMessage("Local credentials cleared. Basic authentication is stateless; server credentials were not revoked.");
    } catch (error) {
      setMessage(errorMessage(error));
    }
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    setMessage("");
    if (nextPassword) {
      const validationError = passwordValidationError(nextPassword, confirmation);
      if (validationError) {
        setMessage(validationError);
        return;
      }
    } else if (confirmation) {
      setMessage("Enter a new password before confirming it.");
      return;
    }
    try {
      const status = await changeAccount(username, password, {
        username: nextUsername || undefined,
        newPassword: nextPassword || undefined,
        confirmation: confirmation || undefined
      });
      setUsername(status.username);
      setPassword("");
      setNextPassword("");
      setConfirmation("");
      setMessage("Account settings updated.");
    } catch (error) {
      setMessage(errorMessage(error));
    }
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

function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : "Account request failed.";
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
