"use client";

import { type FormEvent, useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Layers, Loader2, LogIn, UserPlus } from "lucide-react";
import { toast } from "sonner";
import { useCredentials } from "@/components/credentials-context";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { getAuthStatus, signupFirstAdmin } from "@/lib/auth-client";
import { passwordValidationError } from "@/app/settings/account-client";

export default function SignupPage() {
  const router = useRouter();
  const { setUsername: setSessionUser, setPassword: setSessionPass } = useCredentials();
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [alreadyInitialized, setAlreadyInitialized] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    getAuthStatus()
      .then((res) => {
        if (!cancelled) setAlreadyInitialized(res.hasUsers);
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, []);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError("");
    const validation = passwordValidationError(password, confirmation);
    if (validation) {
      setError(validation);
      toast.error(validation);
      return;
    }
    setLoading(true);
    try {
      const result = await signupFirstAdmin(username.trim(), password, confirmation);
      setSessionUser(result.username);
      setSessionPass(password);
      toast.success(`Account created! Welcome, ${result.username}`);
      router.replace("/");
    } catch (err) {
      const msg = err instanceof Error ? err.message : "Could not create account.";
      setError(msg);
      toast.error(msg);
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-app px-4 py-12 text-primary">
      <div className="w-full max-w-md space-y-6">
        <div className="flex flex-col items-center gap-2 text-center">
          <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-accent text-white shadow-sm">
            <Layers className="h-6 w-6" />
          </div>
          <h1 className="text-2xl font-semibold tracking-tight">DB Bridge</h1>
          <p className="text-sm text-muted-text">Create your initial administrator account</p>
        </div>

        <Card>
          <CardHeader>
            <CardTitle>Create account</CardTitle>
            <CardDescription>
              {alreadyInitialized
                ? "An account already exists. Sign in to add more users from Settings."
                : "Set up your first account to unlock the migration platform."}
            </CardDescription>
          </CardHeader>
          <CardContent>
            {alreadyInitialized ? (
              <div className="space-y-4">
                <p className="rounded-md border border-amber-500/40 bg-amber-500/10 px-3 py-2 text-xs text-secondary">
                  For security, public signup is disabled once an administrator account exists.
                  Sign in and create additional accounts under <strong>Settings → Accounts &amp; access</strong>.
                </p>
                <Link
                  href="/login"
                  className="inline-flex h-9 w-full items-center justify-center gap-2 rounded-md bg-accent px-4 text-sm font-medium text-white hover:bg-accent-hover"
                >
                  <LogIn className="h-4 w-4" /> Go to Sign in
                </Link>
              </div>
            ) : (
              <form onSubmit={handleSubmit} className="space-y-4">
                <label className="block space-y-1.5 text-sm text-secondary">
                  <span>Username (3–128 chars)</span>
                  <Input
                    value={username}
                    onChange={(e) => setUsername(e.target.value)}
                    autoComplete="username"
                    placeholder="e.g. admin"
                    required
                  />
                </label>
                <label className="block space-y-1.5 text-sm text-secondary">
                  <span>Password (12+ chars, 3+ types)</span>
                  <Input
                    type="password"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    autoComplete="new-password"
                    placeholder="Create a strong password"
                    required
                  />
                </label>
                <label className="block space-y-1.5 text-sm text-secondary">
                  <span>Confirm password</span>
                  <Input
                    type="password"
                    value={confirmation}
                    onChange={(e) => setConfirmation(e.target.value)}
                    autoComplete="new-password"
                    placeholder="Re-enter your password"
                    required
                  />
                </label>

                {error && (
                  <p
                    role="alert"
                    className="rounded-md border border-red-500/40 bg-red-500/10 px-3 py-2 text-xs text-red-400"
                  >
                    {error}
                  </p>
                )}

                <Button type="submit" className="w-full" disabled={loading || !username || !password || !confirmation}>
                  {loading ? <Loader2 className="h-4 w-4 animate-spin" /> : <UserPlus className="h-4 w-4" />}
                  {loading ? "Creating account..." : "Create account"}
                </Button>
              </form>
            )}

            <div className="mt-5 flex items-center justify-between border-t border-subtle pt-4 text-xs text-muted-text">
              <span>Already have an account?</span>
              <Link
                href="/login"
                className="inline-flex items-center gap-1 font-medium text-accent-text hover:underline"
              >
                <LogIn className="h-3.5 w-3.5" /> Sign in
              </Link>
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
