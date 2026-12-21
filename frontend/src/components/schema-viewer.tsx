"use client";

import { useState } from "react";
import { AlertTriangle, KeyRound, Link2, Table2 } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import type { DiscoveryResult } from "@/app/connections/connection-client";

type Props = {
  discovery: DiscoveryResult;
  snapshotId?: string;
};

export function SchemaViewer({ discovery, snapshotId }: Props) {
  const entities = discovery.entities ?? [];
  const warnings = discovery.warnings ?? [];
  const relationships = discovery.relationships ?? [];
  const namespaces = discovery.namespaces ?? [];
  const [selectedIndex, setSelectedIndex] = useState(0);
  const safeIndex = selectedIndex < entities.length ? selectedIndex : 0;
  const active = entities[safeIndex];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-2 text-xs text-muted-text">
        <Badge variant="secondary">{discovery.provider}</Badge>
        {snapshotId && (
          <span>
            Snapshot: <code className="text-secondary">{snapshotId}</code>
          </span>
        )}
        <span>{entities.length} entities</span>
        {namespaces.length > 0 && <span>{namespaces.length} namespaces</span>}
        {relationships.length > 0 && <span>{relationships.length} relationships</span>}
      </div>

      {warnings.length > 0 && (
        <div
          role="status"
          className="space-y-1 rounded-md border border-amber-500/40 bg-amber-500/10 p-3 text-xs text-secondary"
        >
          <p className="flex items-center gap-1.5 font-medium text-amber-500">
            <AlertTriangle className="h-3.5 w-3.5" />
            Discovery warnings ({warnings.length})
          </p>
          <ul className="list-disc space-y-0.5 pl-5">
            {warnings.map((warning, idx) => (
              <li key={idx}>{warning}</li>
            ))}
          </ul>
        </div>
      )}

      {entities.length === 0 ? (
        <Card>
          <CardContent className="p-6 text-sm text-muted-text">
            No entities returned by this discovery snapshot.
          </CardContent>
        </Card>
      ) : (
        <div className="grid gap-4 lg:grid-cols-[260px_minmax(0,1fr)]">
          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="text-sm">Entities</CardTitle>
              <CardDescription className="text-xs">Select to inspect fields</CardDescription>
            </CardHeader>
            <CardContent className="max-h-96 space-y-1 overflow-y-auto pt-2">
              {entities.map((entity, idx) => {
                const label = entity.namespace
                  ? `${entity.namespace}.${entity.name}`
                  : entity.name;
                const isActive = idx === safeIndex;
                return (
                  <button
                    key={`${label}-${idx}`}
                    type="button"
                    onClick={() => setSelectedIndex(idx)}
                    className={`flex w-full items-center justify-between gap-2 rounded-md px-2.5 py-2 text-left text-xs transition-colors cursor-pointer ${
                      isActive
                        ? "bg-muted font-medium text-primary"
                        : "text-secondary hover:bg-muted/60"
                    }`}
                  >
                    <span className="flex min-w-0 items-center gap-1.5">
                      <Table2 className="h-3.5 w-3.5 shrink-0 text-accent-text" />
                      <span className="truncate font-mono">{label}</span>
                    </span>
                    <Badge variant="outline" className="shrink-0 text-[10px]">
                      {entity.type || "entity"}
                    </Badge>
                  </button>
                );
              })}
            </CardContent>
          </Card>

          <Card>
            <CardHeader className="pb-3">
              <CardTitle className="font-mono text-base">
                {active.namespace ? `${active.namespace}.${active.name}` : active.name}
              </CardTitle>
              <CardDescription className="flex flex-wrap items-center gap-2 text-xs">
                <span>{(active.fields ?? []).length} fields</span>
                {(active.primaryKeys ?? []).length > 0 && (
                  <span className="inline-flex items-center gap-1">
                    <KeyRound className="h-3 w-3 text-accent-text" />
                    PK: {(active.primaryKeys ?? []).join(", ")}
                  </span>
                )}
                {(active.indexes ?? []).length > 0 && (
                  <span>Indexes: {(active.indexes ?? []).join(", ")}</span>
                )}
              </CardDescription>
            </CardHeader>
            <CardContent className="overflow-x-auto pt-0">
              {(active.fields ?? []).length === 0 ? (
                <p className="text-xs text-muted-text">No field metadata reported.</p>
              ) : (
                <table className="w-full border-collapse text-left text-xs">
                  <thead>
                    <tr className="border-b border-subtle text-[11px] uppercase tracking-wider text-faint">
                      <th className="py-2 pr-3 font-medium">Field</th>
                      <th className="py-2 pr-3 font-medium">Canonical type</th>
                      <th className="py-2 pr-3 font-medium">Native type</th>
                      <th className="py-2 pr-3 font-medium">Nullable</th>
                      <th className="py-2 font-medium">Confidence</th>
                    </tr>
                  </thead>
                  <tbody>
                    {active.fields.map((field) => (
                      <tr key={field.name} className="border-b border-subtle/60 last:border-0">
                        <td className="py-2 pr-3 font-mono font-medium text-primary">
                          {field.name}
                        </td>
                        <td className="py-2 pr-3 font-mono text-accent-text">
                          {field.dataType}
                        </td>
                        <td className="py-2 pr-3 font-mono text-secondary">
                          {field.nativeType || "—"}
                        </td>
                        <td className="py-2 pr-3 text-secondary">
                          {field.nullable ? "YES" : "NO"}
                        </td>
                        <td className="py-2 font-mono text-secondary">
                          {Number.isFinite(field.samplingConfidence)
                            ? `${Math.round(field.samplingConfidence * 100)}%`
                            : "—"}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </CardContent>
          </Card>
        </div>
      )}

      {relationships.length > 0 && (
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="flex items-center gap-1.5 text-sm">
              <Link2 className="h-4 w-4 text-accent-text" />
              Relationships ({relationships.length})
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-1 text-xs text-secondary">
            {relationships.map((rel, idx) => (
              <div key={idx} className="font-mono">
                {rel.sourceEntity}.{rel.sourceField} → {rel.targetEntity}.{rel.targetField}{" "}
                <Badge variant="outline" className="ml-1 text-[10px]">
                  {rel.type}
                </Badge>
              </div>
            ))}
          </CardContent>
        </Card>
      )}
    </div>
  );
}
