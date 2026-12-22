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
import { getAuthStatus, loginWithCredentials } from "@/lib/auth-client";

export default function LoginPage() {
  const router = useRouter();
  const { setUsername: setSessionUser, setPassword: setSessionPass } = useCredentials();
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");
  const [hasUsers, setHasUsers] = useState<boolean | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    getAuthStatus()
      .then((res) => {
        if (cancelled) return;
        setHasUsers(res.hasUsers);
        if (!res.hasUsers) {
          router.replace("/signup");
        }
      })
      .catch(() => {
        if (!cancelled) setHasUsers(true);
      });
    return () => {
      cancelled = true;
    };
  }, [router]);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError("");
    setLoading(true);
    try {
      const result = await loginWithCredentials(username.trim(), password);
      setSessionUser(result.username);
      setSessionPass(password);
      if (result.passwordChangeRequired) {
        toast.warning("Please rotate your bootstrap password to continue.");
        router.replace("/settings");
      } else {
        toast.success(`Welcome back, ${result.username}`);
        router.replace("/");
      }
    } catch (err) {
      const msg = err instanceof Error ? err.message : "Invalid username or password.";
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
          <p className="text-sm text-muted-text">Sign in to access your migration workspace</p>
        </div>

        <Card>
          <CardHeader>
            <CardTitle>Sign in</CardTitle>
            <CardDescription>
              Enter your administrator or team account credentials.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit} className="space-y-4">
              <label className="block space-y-1.5 text-sm text-secondary">
                <span>Username</span>
                <Input
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  autoComplete="username"
                  placeholder="admin"
                  required
                />
              </label>
              <label className="block space-y-1.5 text-sm text-secondary">
                <span>Password</span>
                <Input
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  autoComplete="current-password"
                  placeholder="Enter your password"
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

              <Button type="submit" className="w-full" disabled={loading || !username || !password}>
                {loading ? <Loader2 className="h-4 w-4 animate-spin" /> : <LogIn className="h-4 w-4" />}
                {loading ? "Signing in..." : "Sign in"}
              </Button>
            </form>

            <div className="mt-5 flex items-center justify-between border-t border-subtle pt-4 text-xs text-muted-text">
              <span>{hasUsers === false ? "No account exists yet." : "First-time setup?"}</span>
              <Link
                href="/signup"
                className="inline-flex items-center gap-1 font-medium text-accent-text hover:underline"
              >
                <UserPlus className="h-3.5 w-3.5" /> Create account
              </Link>
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
