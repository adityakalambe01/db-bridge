"use client";

import { useSyncExternalStore } from "react";
import { Toaster as SonnerToaster } from "sonner";

type Theme = "dark" | "light";

const STORAGE_KEY = "dbbridge-theme";

function readTheme(): Theme {
  if (typeof window === "undefined") return "dark";
  const saved = window.localStorage.getItem(STORAGE_KEY);
  if (saved === "light" || saved === "dark") return saved;
  return window.matchMedia("(prefers-color-scheme: light)").matches ? "light" : "dark";
}

function subscribeTheme(listener: () => void) {
  window.addEventListener("storage", listener);
  return () => window.removeEventListener("storage", listener);
}

export function Toaster() {
  const theme = useSyncExternalStore(subscribeTheme, readTheme, () => "dark" as Theme);

  return (
    <SonnerToaster
      theme={theme}
      position="bottom-right"
      richColors
      closeButton
      toastOptions={{
        style: {
          background: "var(--bg-card)",
          borderColor: "var(--border-strong)",
          color: "var(--text-primary)",
        },
      }}
    />
  );
}
