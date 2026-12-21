"use client";

import { Input, Select } from "@/components/ui/input";

export type StructuredOptions = {
  host: string;
  port: string;
  database: string;
  schema: string;
  path: string;
  sslmode: string;
};

export const EMPTY_STRUCTURED: StructuredOptions = {
  host: "",
  port: "",
  database: "",
  schema: "",
  path: "",
  sslmode: "",
};

export function toOptionsRecord(
  connectorId: string,
  values: StructuredOptions
): Record<string, string> {
  const out: Record<string, string> = {};
  if (connectorId === "sqlite") {
    if (values.path.trim()) out.path = values.path.trim();
    return out;
  }
  if (values.host.trim()) out.host = values.host.trim();
  if (values.port.trim()) out.port = values.port.trim();
  if (values.database.trim()) out.database = values.database.trim();
  if (values.schema.trim()) out.schema = values.schema.trim();
  if (values.sslmode.trim()) out.sslmode = values.sslmode.trim();
  return out;
}

type Props = {
  connectorId: string;
  mode: "uri" | "structured";
  uri: string;
  structured: StructuredOptions;
  onModeChange: (mode: "uri" | "structured") => void;
  onUriChange: (value: string) => void;
  onStructuredChange: (next: StructuredOptions) => void;
};

export function ConnectionFormFields({
  connectorId,
  mode,
  uri,
  structured,
  onModeChange,
  onUriChange,
  onStructuredChange,
}: Props) {
  function setField<K extends keyof StructuredOptions>(key: K, value: string) {
    onStructuredChange({ ...structured, [key]: value });
  }

  return (
    <div className="space-y-3 md:col-span-2">
      <div className="flex flex-wrap items-center gap-2">
        <span className="text-xs font-medium text-muted-text">Input mode:</span>
        <div className="inline-flex rounded-md border border-subtle bg-input p-0.5 text-xs">
          <button
            type="button"
            onClick={() => onModeChange("uri")}
            className={`rounded px-2.5 py-1 transition-colors cursor-pointer ${
              mode === "uri"
                ? "bg-muted font-medium text-primary"
                : "text-muted-text hover:text-primary"
            }`}
          >
            Connection URI
          </button>
          <button
            type="button"
            onClick={() => onModeChange("structured")}
            className={`rounded px-2.5 py-1 transition-colors cursor-pointer ${
              mode === "structured"
                ? "bg-muted font-medium text-primary"
                : "text-muted-text hover:text-primary"
            }`}
          >
            Structured fields
          </button>
        </div>
      </div>

      {mode === "uri" ? (
        <label className="block space-y-1 text-sm text-secondary">
          <span>Connection URI</span>
          <Input
            aria-label="Connection URI"
            type="password"
            placeholder="jdbc:postgresql://..."
            value={uri}
            onChange={(e) => onUriChange(e.target.value)}
          />
        </label>
      ) : connectorId === "sqlite" ? (
        <label className="block space-y-1 text-sm text-secondary">
          <span>Database file path</span>
          <Input
            aria-label="Database file path"
            placeholder="/path/to/database.db"
            value={structured.path}
            onChange={(e) => setField("path", e.target.value)}
          />
        </label>
      ) : (
        <div className="grid gap-3 md:grid-cols-3">
          <label className="block space-y-1 text-sm text-secondary">
            <span>Host</span>
            <Input
              aria-label="Host"
              placeholder="db.internal"
              value={structured.host}
              onChange={(e) => setField("host", e.target.value)}
            />
          </label>
          <label className="block space-y-1 text-sm text-secondary">
            <span>Port</span>
            <Input
              aria-label="Port"
              placeholder="5432"
              value={structured.port}
              onChange={(e) => setField("port", e.target.value)}
            />
          </label>
          <label className="block space-y-1 text-sm text-secondary">
            <span>Database</span>
            <Input
              aria-label="Database"
              placeholder="app_db"
              value={structured.database}
              onChange={(e) => setField("database", e.target.value)}
            />
          </label>
          <label className="block space-y-1 text-sm text-secondary">
            <span>Schema (optional)</span>
            <Input
              aria-label="Schema"
              placeholder="public"
              value={structured.schema}
              onChange={(e) => setField("schema", e.target.value)}
            />
          </label>
          <label className="block space-y-1 text-sm text-secondary">
            <span>TLS / SSL mode</span>
            <Select
              aria-label="TLS mode"
              value={structured.sslmode}
              onChange={(e) => setField("sslmode", e.target.value)}
            >
              <option value="">Provider default</option>
              <option value="disable">disable</option>
              <option value="prefer">prefer</option>
              <option value="require">require</option>
              <option value="verify-ca">verify-ca</option>
              <option value="verify-full">verify-full</option>
            </Select>
          </label>
        </div>
      )}
    </div>
  );
}
