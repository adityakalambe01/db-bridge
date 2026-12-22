"use client";

import { createContext, type ReactNode, useContext, useState } from "react";

type CredentialsState = {
  username: string;
  password: string;
  setUsername: (value: string) => void;
  setPassword: (value: string) => void;
  clear: () => void;
};

const CredentialsContext = createContext<CredentialsState | null>(null);

export function CredentialsProvider({ children }: { children: ReactNode }) {
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");

  function clear() {
    setPassword("");
  }

  return (
    <CredentialsContext.Provider
      value={{ username, password, setUsername, setPassword, clear }}
    >
      {children}
    </CredentialsContext.Provider>
  );
}

export function useCredentials(): CredentialsState {
  const ctx = useContext(CredentialsContext);
  if (ctx) return ctx;
  throw new Error("useCredentials must be used within CredentialsProvider");
}
