"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { type ReactNode, useEffect, useSyncExternalStore } from "react";
import {
  ArrowLeftRight,
  BarChart3,
  Database,
  History,
  Layers,
  LayoutDashboard,
  Moon,
  Plug,
  SearchCode,
  Settings,
  Sun,
} from "lucide-react";
import { Badge } from "@/components/ui/badge";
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

const activeNavItems = [
  { href: "/", label: "Overview", icon: LayoutDashboard },
  { href: "/connections", label: "Connections", icon: Database },
  { href: "/schema", label: "Schema Explorer", icon: SearchCode },
  { href: "/migrations", label: "Migrations", icon: ArrowLeftRight },
  { href: "/history", label: "Migration History", icon: History },
  { href: "/settings", label: "Settings", icon: Settings },
];

const plannedNavItems = [
  { label: "Reports", icon: BarChart3 },
  { label: "Connectors", icon: Plug },
];

export function AppShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const theme = useSyncExternalStore(subscribeTheme, readTheme, () => "dark" as Theme);

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
  }, [theme]);

  function toggleTheme() {
    const next: Theme = theme === "dark" ? "light" : "dark";
    window.localStorage.setItem(STORAGE_KEY, next);
    document.documentElement.dataset.theme = next;
    listeners.forEach((listener) => listener());
  }

  return (
    <div className="min-h-screen bg-app text-primary">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded-md focus:bg-accent focus:px-3 focus:py-2 focus:text-sm focus:font-medium focus:text-white focus:outline-none focus:ring-2 focus:ring-white"
      >
        Skip to main content
      </a>
      <aside className="flex w-full flex-col justify-between border-b border-subtle bg-card p-5 md:fixed md:inset-y-0 md:left-0 md:w-64 md:border-r md:border-b-0">
        <div>
          <div className="mb-8 flex items-center gap-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-accent text-white shadow-sm">
              <Layers className="h-5 w-5" />
            </div>
            <div>
              <p className="text-base font-semibold leading-tight">DB Bridge</p>
              <p className="text-[11px] uppercase tracking-widest text-faint">
                Migration Platform
              </p>
            </div>
          </div>
          {process.env.NEXT_PUBLIC_TEST_MODE === "true" && (
            <div className="mb-4 flex items-center justify-center">
              <Badge variant="warning" className="w-full justify-center text-[10px] tracking-wider uppercase">
                Test Mode (Docker DBs)
              </Badge>
            </div>
          )}
          <nav className="space-y-1 text-sm" aria-label="Primary">
            {activeNavItems.map(({ href, label, icon: Icon }) => {
              const isActive =
                href === "/" ? pathname === "/" : pathname.startsWith(href);
              return (
                <Link
                  key={href}
                  href={href}
                  className={cn(
                    "flex items-center gap-2.5 rounded-md px-3 py-2 transition-colors",
                    isActive
                      ? "bg-muted font-medium text-primary"
                      : "text-secondary hover:bg-muted/60 hover:text-primary"
                  )}
                >
                  <Icon className="h-4 w-4 shrink-0" />
                  <span>{label}</span>
                </Link>
              );
            })}
            <div className="px-3 pt-5 pb-1 text-[11px] font-medium uppercase tracking-wider text-faint">
              Planned
            </div>
            {plannedNavItems.map(({ label, icon: Icon }) => (
              <div
                key={label}
                className="flex items-center justify-between rounded-md px-3 py-2 text-faint"
                aria-disabled="true"
              >
                <span className="flex items-center gap-2.5">
                  <Icon className="h-4 w-4 shrink-0" />
                  <span>{label}</span>
                </span>
                <Badge variant="outline" className="px-1.5 py-0 text-[10px]">
                  Soon
                </Badge>
              </div>
            ))}
          </nav>
        </div>

        <button
          type="button"
          onClick={toggleTheme}
          aria-label={`Switch to ${theme === "dark" ? "light" : "dark"} theme`}
          className="mt-6 flex items-center justify-between rounded-md border border-strong bg-input px-3 py-2 text-sm text-secondary transition-colors hover:bg-muted/60 cursor-pointer"
        >
          <span className="flex items-center gap-2">
            {theme === "dark" ? (
              <Moon className="h-4 w-4 text-accent-text" />
            ) : (
              <Sun className="h-4 w-4 text-amber-500" />
            )}
            <span>Theme</span>
          </span>
          <span className="font-medium text-primary">
            {theme === "dark" ? "Dark" : "Light"}
          </span>
        </button>
      </aside>
      <main id="main-content" tabIndex={-1} className="px-4 py-6 focus:outline-none md:ml-64 md:px-8">
        {children}
      </main>
    </div>
  );
}
