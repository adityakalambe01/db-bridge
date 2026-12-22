"use client";

import Link from "next/link";
import { AlertTriangle, ArrowRight, Loader2, Lock, LogOut, RefreshCw, UserCheck } from "lucide-react";
import { useCredentials } from "@/components/credentials-context";
import { Badge } from "@/components/ui/badge";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Input } from "@/components/ui/input";

type Props = {
  actionLabel: string;
  loading?: boolean;
  onLoad: () => void;
  error?: string;
  hint?: string;
};

export function AuthBar({ actionLabel, loading, onLoad, error, hint }: Props) {
  const { username, password, setUsername, setPassword, clear } = useCredentials();
  const needsRotation = Boolean(error && /password rotation/i.test(error));

  function handleKeyDown(event: React.KeyboardEvent<HTMLInputElement>) {
    if (event.key === "Enter" && username && password && !loading) {
      event.preventDefault();
      onLoad();
    }
  }

  return (
    <div className="space-y-3">
      <Card>
        <CardContent className="flex flex-wrap items-center justify-between gap-3 p-4">
          <div className="flex flex-1 flex-wrap items-center gap-2.5">
            <div className="flex items-center gap-1.5 text-xs font-medium text-muted-text">
              <Lock className="h-4 w-4 text-accent-text" aria-hidden="true" />
              <span className="hidden sm:inline">Account</span>
            </div>
            <Input
              className="max-w-[160px]"
              placeholder="Username"
              aria-label="Username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              onKeyDown={handleKeyDown}
            />
            <Input
              className="max-w-[210px]"
              type="password"
              placeholder="Password"
              aria-label="Password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              onKeyDown={handleKeyDown}
            />
            <Button
              type="button"
              variant="secondary"
              onClick={onLoad}
              disabled={loading || !username || !password}
            >
              {loading ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <RefreshCw className="h-4 w-4" />
              )}
              {loading ? "Loading..." : actionLabel}
            </Button>
          </div>

          <div className="flex items-center gap-2">
            {password ? (
              <>
                <Badge variant="success" className="gap-1">
                  <UserCheck className="h-3 w-3" /> {username}
                </Badge>
                <Button type="button" size="sm" variant="outline" onClick={clear} title="Clear password from memory">
                  <LogOut className="h-3.5 w-3.5" /> Clear
                </Button>
              </>
            ) : (
              <Link href="/settings" className="text-xs text-accent-text hover:underline">
                Manage accounts
              </Link>
            )}
          </div>
        </CardContent>
      </Card>

      {hint && !error && (
        <p className="px-1 text-xs text-faint">{hint}</p>
      )}

      {needsRotation ? (
        <div
          role="alert"
          className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-amber-500/40 bg-amber-500/10 px-4 py-3 text-sm text-primary"
        >
          <div className="flex items-start gap-2.5">
            <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-500" />
            <div>
              <p className="font-medium">First-time password rotation required</p>
              <p className="text-xs text-muted-text">
                For security, change your bootstrap password once in Settings before accessing workspace APIs.
              </p>
            </div>
          </div>
          <Link href="/settings" className={buttonVariants({ size: "sm" })}>
            Go to Settings <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        </div>
      ) : error ? (
        <div
          role="alert"
          className="flex items-start gap-2.5 rounded-lg border border-red-500/40 bg-red-500/10 px-4 py-2.5 text-sm text-red-400"
        >
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      ) : null}
    </div>
  );
}
