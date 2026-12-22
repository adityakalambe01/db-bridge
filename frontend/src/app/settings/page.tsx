"use client";

import { FormEvent, useState } from "react";
import { LogOut, Moon, Save, ShieldCheck, Sun } from "lucide-react";
import { toast } from "sonner";
import { AppShell } from "@/components/app-shell";
import { useCredentials } from "@/components/credentials-context";
import { Badge } from "@/components/ui/badge";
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
  passwordValidationError,
} from "./account-client";
import { AccountsManagerCard } from "./accounts-manager-card";

const SECURITY_INDICATORS = [
  ["Credential encryption", "AES-256-GCM", "success"],
  ["SSRF destination allowlist", "Enforced", "success"],
  ["Audit logging & redaction", "Active", "success"],
  ["Electron preload isolation", "contextIsolation: true", "success"],
  ["Secret exposure in browser", "Blocked (write-only DTO)", "default"],
] as const;

export default function SettingsPage() {
  const session = useCredentials();
  const [username, setUsername] = useState(session.username || "admin");
  const [password, setPassword] = useState("");
  const [nextUsername, setNextUsername] = useState("");
  const [nextPassword, setNextPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [message, setMessage] = useState("");
  const [status, setStatus] = useState("");

  async function loadStatus() {
    try {
      const value = await getAccountStatus(username, password);
      session.setUsername(value.username);
      session.setPassword(password);
      const msg = value.passwordChangeRequired
        ? `Signed in as ${value.username} — please rotate your bootstrap password below.`
        : `Signed in as ${value.username} — account is active and ready.`;
      setStatus(msg);
      if (value.passwordChangeRequired) toast.warning(msg);
      else toast.success(msg);
    } catch (error) {
      const msg = errorMessage(error);
      setStatus(msg);
      toast.error(msg);
    }
  }

  async function endSessions() {
    try {
      await clearLocalCredentials(username, password);
      session.clear();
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
        confirmation: confirmation || undefined,
      });
      setUsername(result.username);
      session.setUsername(result.username);
      if (nextPassword) {
        session.setPassword(nextPassword);
      }
      setPassword("");
      setNextPassword("");
      setConfirmation("");
      const msg = "Account settings updated. Your session is now ready to use across all pages.";
      setMessage(msg);
      toast.success(msg);
    } catch (error) {
      const msg = errorMessage(error);
      setMessage(msg);
      toast.error(msg);
    }
  }

  function toggleTheme() {
    const current = document.documentElement.dataset.theme === "light" ? "light" : "dark";
    const next = current === "dark" ? "light" : "dark";
    window.localStorage.setItem("dbbridge-theme", next);
    document.documentElement.dataset.theme = next;
    window.dispatchEvent(new Event("storage"));
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <header>
          <h1 className="text-2xl font-semibold tracking-tight">Settings &amp; Accounts</h1>
          <p className="mt-1 text-sm text-muted-text">
            Manage your login, rotate bootstrap credentials, create accounts, and check security status.
          </p>
        </header>

        <div className="grid gap-6 lg:grid-cols-2">
          <Card>
            <CardHeader>
              <CardTitle>Your account credentials</CardTitle>
              <CardDescription>
                First login? Enter your bootstrap password, set a new password (12+ chars, 3+ types), and save.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <form className="space-y-4" onSubmit={submit}>
                <MaskedField label="Current username" value={username} onChange={setUsername} type="text" />
                <MaskedField label="Current password" value={password} onChange={setPassword} type="password" />
                <MaskedField label="New username (optional)" value={nextUsername} onChange={setNextUsername} type="text" />
                <MaskedField label="New password" value={nextPassword} onChange={setNextPassword} type="password" />
                <MaskedField label="Confirm new password" value={confirmation} onChange={setConfirmation} type="password" />
                <div className="flex flex-wrap gap-2 pt-1">
                  <Button type="submit">
                    <Save className="h-4 w-4" /> Save account changes
                  </Button>
                  <Button variant="outline" type="button" onClick={endSessions}>
                    <LogOut className="h-4 w-4" /> Clear local credentials
                  </Button>
                </div>
              </form>
            </CardContent>
          </Card>

          <div className="space-y-6">
            <Card>
              <CardHeader>
                <CardTitle>Security status</CardTitle>
                <CardDescription>Platform hardening indicators and live account check.</CardDescription>
              </CardHeader>
              <CardContent className="space-y-3 text-sm">
                {SECURITY_INDICATORS.map(([label, value, variant]) => (
                  <div key={label} className="flex items-center justify-between gap-2">
                    <span className="text-secondary">{label}</span>
                    <Badge variant={variant}>{value}</Badge>
                  </div>
                ))}
                <div className="pt-2">
                  <Button variant="outline" size="sm" type="button" onClick={loadStatus}>
                    <ShieldCheck className="h-4 w-4" /> Verify &amp; sign in
                  </Button>
                </div>
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle>Appearance</CardTitle>
                <CardDescription>Synced with your local browser preference.</CardDescription>
              </CardHeader>
              <CardContent className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <strong className="text-sm text-primary">Color theme</strong>
                  <p className="text-xs text-muted-text">Toggle between dark and light interface themes.</p>
                </div>
                <Button variant="secondary" type="button" onClick={toggleTheme}>
                  <Moon className="h-4 w-4" /> / <Sun className="h-4 w-4" /> Switch theme
                </Button>
              </CardContent>
            </Card>
          </div>
        </div>

        {status && <p className="rounded-md border border-strong bg-card px-4 py-2 text-sm text-secondary" role="status">{status}</p>}
        {message && <p className="rounded-md border border-strong bg-card px-4 py-2 text-sm text-secondary" role="status">{message}</p>}

        <AccountsManagerCard actorUsername={username} actorPassword={password} />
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
