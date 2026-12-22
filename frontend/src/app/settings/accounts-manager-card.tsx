"use client";

import { FormEvent, useState } from "react";
import { RefreshCw, Trash2, UserPlus, Users, X } from "lucide-react";
import { toast } from "sonner";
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
  createAccount,
  deleteAccount,
  listAccounts,
  passwordValidationError,
  type AccountSummary,
} from "./account-client";

type Props = {
  actorUsername: string;
  actorPassword: string;
};

export function AccountsManagerCard({ actorUsername, actorPassword }: Props) {
  const [accounts, setAccounts] = useState<AccountSummary[]>([]);
  const [loaded, setLoaded] = useState(false);
  const [loading, setLoading] = useState(false);
  const [showCreate, setShowCreate] = useState(false);
  const [newUsername, setNewUsername] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [role, setRole] = useState("ADMIN");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  async function refresh() {
    setError(""); setMessage("");
    if (!actorUsername || !actorPassword) { setError("Enter your current username and password above first."); return; }
    setLoading(true);
    try {
      setAccounts(await listAccounts(actorUsername, actorPassword));
      setLoaded(true);
    } catch (err) { setError(err instanceof Error ? err.message : "Could not load accounts."); } finally { setLoading(false); }
  }

  async function handleCreate(event: FormEvent) {
    event.preventDefault();
    setError("");
    setMessage("");
    if (!actorUsername || !actorPassword) {
      setError("Enter your current username and password above first.");
      return;
    }
    const validation = passwordValidationError(newPassword, confirmation);
    if (validation) {
      setError(validation);
      return;
    }
    setLoading(true);
    try {
      const created = await createAccount(actorUsername, actorPassword, {
        username: newUsername.trim(),
        password: newPassword,
        confirmation,
        role,
      });
      setAccounts((curr) => [...curr, created]);
      setLoaded(true);
      setNewUsername("");
      setNewPassword("");
      setConfirmation("");
      setShowCreate(false);
      const msg = `Account "${created.username}" created (${created.role}).`;
      setMessage(msg); toast.success(msg);
    } catch (err) {
      const msg = err instanceof Error ? err.message : "Could not create account.";
      setError(msg); toast.error(msg);
    } finally {
      setLoading(false);
    }
  }

  async function handleDelete(target: string) {
    if (!window.confirm(`Delete account "${target}"?`)) return;
    setError(""); setMessage("");
    try {
      await deleteAccount(actorUsername, actorPassword, target);
      setAccounts((curr) => curr.filter((a) => a.username !== target));
      setMessage(`Account "${target}" deleted.`); toast.success(`Account "${target}" deleted.`);
    } catch (err) { const msg = err instanceof Error ? err.message : "Could not delete account."; setError(msg); toast.error(msg); }
  }

  return (
    <Card>
      <CardHeader className="flex flex-row flex-wrap items-start justify-between gap-3">
        <div>
          <CardTitle className="flex items-center gap-2">
            <Users className="h-4 w-4 text-accent-text" /> Accounts &amp; access
          </CardTitle>
          <CardDescription>
            View application users, create new accounts, or remove unused ones.
          </CardDescription>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button type="button" size="sm" variant="outline" onClick={refresh} disabled={loading}>
            <RefreshCw className="h-3.5 w-3.5" /> Load accounts
          </Button>
          <Button type="button" size="sm" onClick={() => setShowCreate((v) => !v)}>
            {showCreate ? <X className="h-3.5 w-3.5" /> : <UserPlus className="h-3.5 w-3.5" />}
            {showCreate ? "Close" : "Create account"}
          </Button>
        </div>
      </CardHeader>

      <CardContent className="space-y-4">
        {showCreate && (
          <form
            onSubmit={handleCreate}
            className="space-y-3 rounded-lg border border-strong bg-card-elevated p-4"
          >
            <p className="text-sm font-medium text-primary">Create a new account</p>
            <div className="grid gap-3 md:grid-cols-2">
              <label className="block space-y-1 text-xs text-secondary">
                <span>Username (3–128 chars)</span>
                <Input
                  value={newUsername}
                  onChange={(e) => setNewUsername(e.target.value)}
                  placeholder="e.g. operator1"
                  required
                />
              </label>
              <label className="block space-y-1 text-xs text-secondary">
                <span>Role</span>
                <Select value={role} onChange={(e) => setRole(e.target.value)}>
                  <option value="ADMIN">ADMIN</option>
                  <option value="USER">USER</option>
                </Select>
              </label>
              <label className="block space-y-1 text-xs text-secondary">
                <span>Password (min 12 chars, 3+ types)</span>
                <Input
                  type="password"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  autoComplete="new-password"
                  required
                />
              </label>
              <label className="block space-y-1 text-xs text-secondary">
                <span>Confirm password</span>
                <Input
                  type="password"
                  value={confirmation}
                  onChange={(e) => setConfirmation(e.target.value)}
                  autoComplete="new-password"
                  required
                />
              </label>
            </div>
            <div className="flex flex-wrap gap-2 pt-1">
              <Button type="submit" size="sm" disabled={loading}>
                <UserPlus className="h-3.5 w-3.5" /> Save account
              </Button>
              <Button type="button" size="sm" variant="outline" onClick={() => setShowCreate(false)}>
                Cancel
              </Button>
            </div>
          </form>
        )}

        {error && (
          <p role="alert" className="rounded-md border border-red-500/40 bg-red-500/10 px-3 py-2 text-xs text-red-400">
            {error}
          </p>
        )}
        {message && (
          <p role="status" className="rounded-md border border-emerald-500/40 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-400">
            {message}
          </p>
        )}

        {!loaded ? (
          <p className="text-sm text-muted-text">
            Enter your current password in the form above, then click <strong>Load accounts</strong> to view or manage users.
          </p>
        ) : accounts.length === 0 ? (
          <p className="text-sm text-muted-text">No accounts found.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full border-collapse text-left text-xs">
              <thead>
                <tr className="border-b border-subtle text-[11px] uppercase tracking-wider text-faint">
                  <th className="py-2 pr-3 font-medium">Username</th>
                  <th className="py-2 pr-3 font-medium">Role</th>
                  <th className="py-2 pr-3 font-medium">Status</th>
                  <th className="py-2 pr-3 font-medium">Created</th>
                  <th className="py-2 font-medium">Action</th>
                </tr>
              </thead>
              <tbody>
                {accounts.map((acc) => {
                  const isSelf = acc.username === actorUsername;
                  return (
                    <tr key={acc.id} className="border-b border-subtle/60 last:border-0">
                      <td className="py-2.5 pr-3 font-medium text-primary">
                        {acc.username} {isSelf && <span className="text-[10px] text-faint">(you)</span>}
                      </td>
                      <td className="py-2.5 pr-3">
                        <Badge variant={acc.role === "ADMIN" ? "default" : "secondary"}>{acc.role}</Badge>
                      </td>
                      <td className="py-2.5 pr-3">
                        <Badge variant={acc.passwordChangeRequired ? "warning" : "success"}>
                          {acc.passwordChangeRequired ? "Rotate pwd" : "Active"}
                        </Badge>
                      </td>
                      <td className="py-2.5 pr-3 font-mono text-faint">{acc.createdAt}</td>
                      <td className="py-2.5">
                        <Button
                          type="button"
                          size="sm"
                          variant="destructive"
                          disabled={isSelf}
                          onClick={() => void handleDelete(acc.username)}
                        >
                          <Trash2 className="h-3.5 w-3.5" /> Delete
                        </Button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </CardContent>
    </Card>
  );
}
