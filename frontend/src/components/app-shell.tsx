"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { type ReactNode, useEffect, useState, useSyncExternalStore } from "react";
import {
  ArrowLeftRight, BarChart3, ChevronRight, Database, History, Layers,
  LayoutDashboard, LogOut, Menu, Moon, Plug, Plus, SearchCode, Settings,
  Sun, UserCircle2, X,
} from "lucide-react";
import { toast } from "sonner";
import { useCredentials } from "@/components/credentials-context";
import { Badge } from "@/components/ui/badge";
import { buttonVariants } from "@/components/ui/button";
import { cn } from "@/lib/utils";

type Theme = "dark" | "light";
const STORAGE_KEY = "dbbridge-theme";
const listeners = new Set<() => void>();

function readTheme(): Theme {
  if (typeof window === "undefined") return "dark";
  const saved = window.localStorage.getItem(STORAGE_KEY);
  if (saved === "light" || saved === "dark") return saved;
  return window.matchMedia("(prefers-color-scheme: light)").matches ? "light" : "dark";
}

function subscribeTheme(listener: () => void) {
  listeners.add(listener);
  window.addEventListener("storage", listener);
  return () => {
    listeners.delete(listener);
    window.removeEventListener("storage", listener);
  };
}

const primaryNav = [
  { href: "/", label: "Overview", icon: LayoutDashboard },
  { href: "/connections", label: "Connections", icon: Database },
  { href: "/migrations", label: "Migrations", icon: ArrowLeftRight },
  { href: "/settings", label: "Settings", icon: Settings },
];

const workspaceNav = [
  { href: "/schema", label: "Schema Explorer", icon: SearchCode },
  { href: "/history", label: "Migration History", icon: History },
  { href: "/reports", label: "Reports", icon: BarChart3 },
  { href: "/catalog", label: "Connectors", icon: Plug },
];

const allNav = [...primaryNav, ...workspaceNav];

export function AppShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { username, password, clear } = useCredentials();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const theme = useSyncExternalStore(subscribeTheme, readTheme, () => "dark" as Theme);

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
  }, [theme]);

  useEffect(() => {
    if (!password) router.replace("/login");
  }, [password, router]);

  function handleSignOut() {
    clear();
    toast.success("Signed out");
    router.replace("/login");
  }

  function toggleTheme() {
    const next: Theme = theme === "dark" ? "light" : "dark";
    window.localStorage.setItem(STORAGE_KEY, next);
    document.documentElement.dataset.theme = next;
    listeners.forEach((listener) => listener());
  }

  const currentLabel =
    allNav.find((n) => (n.href === "/" ? pathname === "/" : pathname.startsWith(n.href)))?.label ?? "Workspace";

  function renderLink(href: string, label: string, Icon: typeof LayoutDashboard) {
    const isActive = href === "/" ? pathname === "/" : pathname.startsWith(href);
    return (
      <Link
        key={href}
        href={href}
        onClick={() => setSidebarOpen(false)}
        className={cn(
          "group flex items-center gap-2.5 rounded-lg px-3 py-2 text-[13px] transition-all",
          isActive
            ? "bg-muted font-medium text-primary shadow-[inset_0_0_0_1px_var(--border-subtle)]"
            : "text-muted-text hover:bg-muted/60 hover:text-primary"
        )}
      >
        <Icon className={cn("h-4 w-4 shrink-0", isActive ? "text-accent-text" : "text-faint group-hover:text-secondary")} />
        <span>{label}</span>
      </Link>
    );
  }

  return (
    <div className="min-h-screen bg-app text-primary">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded-md focus:bg-accent focus:px-3 focus:py-2 focus:text-sm focus:font-medium focus:text-white"
      >
        Skip to main content
      </a>

      {sidebarOpen && (
        <div
          className="fixed inset-0 z-20 bg-black/60 backdrop-blur-xs md:hidden"
          aria-hidden="true"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside
        className={cn(
          "fixed inset-y-0 left-0 z-30 flex w-64 flex-col justify-between overflow-y-auto border-r border-subtle bg-card px-4 py-5 transition-transform duration-200 md:translate-x-0",
          sidebarOpen ? "translate-x-0" : "-translate-x-full"
        )}
        aria-label="Sidebar navigation"
      >
        <div>
          <div className="mb-6 flex items-center justify-between gap-2 px-1">
            <Link href="/" className="flex items-center gap-2.5">
              <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-accent text-white shadow-sm">
                <Layers className="h-4 w-4" />
              </div>
              <div>
                <p className="text-sm font-semibold leading-tight tracking-tight">DB Bridge</p>
                <p className="text-[10px] uppercase tracking-[0.14em] text-faint">Migration Platform</p>
              </div>
            </Link>
            <button
              type="button"
              onClick={() => setSidebarOpen(false)}
              aria-label="Close navigation"
              className="rounded-md p-1 text-muted-text hover:bg-muted md:hidden"
            >
              <X className="h-4 w-4" />
            </button>
          </div>

          {process.env.NEXT_PUBLIC_TEST_MODE === "true" && (
            <div className="mb-4 px-1">
              <Badge variant="warning" className="w-full justify-center text-[10px] uppercase tracking-wider">
                Test Mode (Docker DBs)
              </Badge>
            </div>
          )}

          <nav aria-label="Primary" className="space-y-5">
            <div className="space-y-1">
              <div className="px-3 pb-1 text-[10px] font-semibold uppercase tracking-wider text-faint">Platform</div>
              {primaryNav.map(({ href, label, icon }) => renderLink(href, label, icon))}
            </div>
            <div className="space-y-1">
              <div className="px-3 pb-1 text-[10px] font-semibold uppercase tracking-wider text-faint">Discovery &amp; Observability</div>
              {workspaceNav.map(({ href, label, icon }) => renderLink(href, label, icon))}
            </div>
          </nav>
        </div>

        <div className="mt-6 space-y-2 border-t border-subtle pt-4">
          <div className="flex items-center gap-1.5">
            <Link
              href="/settings"
              onClick={() => setSidebarOpen(false)}
              className="flex min-w-0 flex-1 items-center justify-between gap-2 rounded-lg border border-subtle bg-input px-2.5 py-2 text-xs transition-colors hover:border-strong"
            >
              <span className="flex min-w-0 items-center gap-2 text-secondary">
                <UserCircle2 className="h-4 w-4 shrink-0 text-accent-text" />
                <span className="truncate font-medium text-primary">{password ? username : "Account"}</span>
              </span>
              <Badge variant={password ? "success" : "outline"} className="px-1.5 py-0 text-[10px]">
                {password ? "Active" : "Sign in"}
              </Badge>
            </Link>
            {password && (
              <button
                type="button"
                onClick={handleSignOut}
                title="Sign out"
                aria-label="Sign out"
                className="inline-flex h-[34px] w-[34px] shrink-0 cursor-pointer items-center justify-center rounded-lg border border-subtle bg-input text-muted-text transition-colors hover:border-strong hover:bg-muted/60 hover:text-primary"
              >
                <LogOut className="h-3.5 w-3.5" />
              </button>
            )}
          </div>

          <button
            type="button"
            onClick={toggleTheme}
            aria-label={`Switch to ${theme === "dark" ? "light" : "dark"} theme`}
            className="flex w-full cursor-pointer items-center justify-between rounded-lg border border-subtle bg-input px-2.5 py-2 text-xs text-secondary transition-colors hover:border-strong hover:bg-muted/60"
          >
            <span className="flex items-center gap-2">
              {theme === "dark" ? <Moon className="h-3.5 w-3.5 text-accent-text" /> : <Sun className="h-3.5 w-3.5 text-amber-500" />}
              <span>Theme</span>
            </span>
            <span className="font-medium text-primary">{theme === "dark" ? "Dark" : "Light"}</span>
          </button>
        </div>
      </aside>

      <div className="flex min-h-screen flex-col md:ml-64">
        <header className="sticky top-0 z-10 flex h-14 items-center justify-between gap-3 border-b border-subtle bg-app/80 px-4 backdrop-blur-md md:px-8">
          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              aria-label="Open navigation"
              className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-subtle bg-card text-secondary md:hidden"
            >
              <Menu className="h-4 w-4" />
            </button>
            <div className="flex items-center gap-1.5 text-xs text-faint">
              <span className="hidden sm:inline">DB Bridge</span>
              <ChevronRight className="hidden h-3.5 w-3.5 sm:inline" />
              <span className="text-sm font-medium text-primary">{currentLabel}</span>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <Link href="/migrations" className={buttonVariants({ size: "sm" })}>
              <Plus className="h-3.5 w-3.5" />
              <span className="hidden sm:inline">New migration</span>
            </Link>
          </div>
        </header>

        <main
          id="main-content"
          tabIndex={-1}
          className="mx-auto w-full max-w-[1440px] flex-1 px-4 py-6 focus:outline-none md:px-8 md:pb-12"
        >
          {children}
        </main>
      </div>
    </div>
  );
}
