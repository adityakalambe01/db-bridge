"use client";

import { FormEvent, useState } from "react";
import { LogOut, Save, ShieldCheck } from "lucide-react";
import { AppShell } from "@/components/app-shell";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Input } from "@/components/ui/input";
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
      const result = await changeAccount(username, password, {
        username: nextUsername || undefined,
        newPassword: nextPassword || undefined,
        confirmation: confirmation || undefined
      });
      setUsername(result.username);
      setPassword("");
      setNextPassword("");
      setConfirmation("");
      setMessage("Account settings updated.");
    } catch (error) {
      setMessage(errorMessage(error));
    }
  }

  return (
    <AppShell>
      <div className="max-w-xl space-y-6">
        <header>
          <h1 className="text-2xl font-semibold tracking-tight">Account settings</h1>
          <p className="mt-1 text-sm text-muted-text">
            Inspect security status, rotate credentials, or clear local credentials.
          </p>
        </header>
        <Card>
          <CardHeader>
            <CardTitle>Administrator credentials</CardTitle>
            <CardDescription>Rotate your username or password using the backend API.</CardDescription>
          </CardHeader>
          <CardContent>
            <form className="space-y-4" onSubmit={submit}>
              <MaskedField label="Current username" value={username} onChange={setUsername} type="text" />
              <MaskedField label="Current password" value={password} onChange={setPassword} type="password" />
              <MaskedField label="New username" value={nextUsername} onChange={setNextUsername} type="text" />
              <MaskedField label="New password" value={nextPassword} onChange={setNextPassword} type="password" />
              <MaskedField label="Confirm new password" value={confirmation} onChange={setConfirmation} type="password" />
              <Button type="submit">
                <Save className="h-4 w-4" /> Save account changes
              </Button>
            </form>
          </CardContent>
        </Card>
        <div className="flex flex-wrap gap-3">
          <Button variant="outline" type="button" onClick={loadStatus}>
            <ShieldCheck className="h-4 w-4" /> View security status
          </Button>
          <Button variant="outline" type="button" onClick={endSessions}>
            <LogOut className="h-4 w-4" /> Clear local credentials
          </Button>
        </div>
        {status && <p className="text-sm text-secondary" role="status">{status}</p>}
        {message && <p className="text-sm text-secondary" role="status">{message}</p>}
      </div>
    </AppShell>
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
    <label className="block space-y-1 text-sm text-secondary">
      <span>{props.label}</span>
      <Input
        type={props.type}
        value={props.value}
        onChange={(event) => props.onChange(event.target.value)}
        autoComplete={props.type === "password" ? "new-password" : "username"}
      />
    </label>
  );
}
