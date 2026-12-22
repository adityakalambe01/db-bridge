"use client";

import { useEffect, useState } from "react";
import { ArrowRight, CheckSquare, Loader2, RefreshCw, Square } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  discoverSchema,
  type ConnectionProfile,
  type DiscoveryEntity,
  type DiscoveryResult,
} from "../connections/connection-client";
import { isSqlConnector } from "@/lib/connector-family";
import {
  collectRelationships,
  MigrationRelationshipsCard,
  type DisplayRelationship,
} from "./migration-relationships-card";

export type EntityMappingRow = {
  sourceName: string;
  targetName: string;
  selected: boolean;
  existsOnTarget: boolean;
  sourceFields: string[];
  targetFields: string[];
};

type Props = {
  username: string;
  password: string;
  sourceProfile?: ConnectionProfile;
  targetProfile?: ConnectionProfile;
  onConfigChange: (configJson: string) => void;
};

function normalizeTargetName(name: string): string {
  return name.trim().replaceAll(/[^A-Za-z0-9_]/g, "_").slice(0, 63);
}

function buildRows(
  src: DiscoveryResult | null,
  tgt: DiscoveryResult | null
): EntityMappingRow[] {
  if (!src) return [];
  const targetByName = new Map<string, DiscoveryEntity>();
  for (const entity of tgt?.entities ?? []) {
    targetByName.set(entity.name.toLowerCase(), entity);
  }
  return src.entities.map((entity) => {
    const match = targetByName.get(entity.name.toLowerCase());
    const targetName = match ? match.name : normalizeTargetName(entity.name);
    return {
      sourceName: entity.name,
      targetName,
      selected: true,
      existsOnTarget: Boolean(match),
      sourceFields: entity.fields.slice(0, 8).map((f) => `${f.name}:${f.dataType}`),
      targetFields: match ? match.fields.slice(0, 8).map((f) => `${f.name}:${f.dataType}`) : [],
    };
  });
}

function toConfigJson(rows: EntityMappingRow[]): string {
  const selected = rows.filter((r) => r.selected);
  const targetMap: Record<string, string> = {};
  for (const r of selected) {
    if (r.targetName.trim()) targetMap[r.sourceName] = r.targetName.trim();
  }
  return JSON.stringify({ collections: selected.map((r) => r.sourceName), targetMap, batchSize: 500 }, null, 2);
}

export function MigrationMappingPanel({
  username, password, sourceProfile, targetProfile, onConfigChange,
}: Props) {
  const [rows, setRows] = useState<EntityMappingRow[]>([]);
  const [relationships, setRelationships] = useState<DisplayRelationship[]>([]);
  const [targetEntities, setTargetEntities] = useState<DiscoveryEntity[]>([]);
  const [loadedKey, setLoadedKey] = useState("");
  const [error, setError] = useState("");
  const [reloadTick, setReloadTick] = useState(0);

  const sourceId = sourceProfile?.id ?? "";
  const targetId = targetProfile?.id ?? "";
  const requestKey = `${sourceId}:${targetId}:${reloadTick}`;
  const loading = Boolean(sourceId && targetId && username && password && loadedKey !== requestKey);
  const sourceIsSql = sourceProfile ? isSqlConnector(sourceProfile.connectorId) : false;
  const targetIsSql = targetProfile ? isSqlConnector(targetProfile.connectorId) : false;

  useEffect(() => {
    if (!sourceId || !targetId || !username || !password) return;
    let cancelled = false;
    Promise.all([
      discoverSchema(username, password, sourceId, 100),
      discoverSchema(username, password, targetId, 100).catch(() => null),
    ])
      .then(([srcRes, tgtRes]) => {
        if (cancelled) return;
        const nextRows = buildRows(srcRes.discovery, tgtRes?.discovery ?? null);
        setRows(nextRows);
        setRelationships(
          collectRelationships(srcRes.discovery.entities, srcRes.discovery.relationships ?? [])
        );
        setTargetEntities(tgtRes?.discovery.entities ?? []);
        setError("");
        onConfigChange(toConfigJson(nextRows));
      })
      .catch((err: unknown) => {
        if (!cancelled) setError(err instanceof Error ? err.message : "Could not auto-discover schemas.");
      })
      .finally(() => {
        if (!cancelled) setLoadedKey(requestKey);
      });
    return () => { cancelled = true; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [username, password, sourceId, targetId, reloadTick, requestKey]);

  function updateRows(next: EntityMappingRow[]) {
    setRows(next);
    onConfigChange(toConfigJson(next));
  }

  function toggleOne(index: number) {
    updateRows(rows.map((r, i) => (i === index ? { ...r, selected: !r.selected } : r)));
  }

  function toggleAll(selected: boolean) {
    updateRows(rows.map((r) => ({ ...r, selected })));
  }

  function renameTarget(index: number, value: string) {
    const exists = targetEntities.some((e) => e.name.toLowerCase() === value.trim().toLowerCase());
    updateRows(
      rows.map((r, i) => (i === index ? { ...r, targetName: value, existsOnTarget: exists } : r))
    );
  }

  if (!sourceProfile || !targetProfile) return null;

  const selectedCount = rows.filter((r) => r.selected).length;

  return (
    <div className="space-y-3 rounded-xl border border-subtle bg-card-elevated p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <p className="text-sm font-semibold text-primary">
            Source → Target mapping ({selectedCount}/{rows.length} selected)
          </p>
          <p className="text-xs text-muted-text">
            {sourceIsSql ? "SQL tables & columns" : "NoSQL collections & fields"}{" "}
            → {targetIsSql ? "SQL tables" : "NoSQL collections"} auto-discovered from both connections.
          </p>
        </div>
        <div className="flex flex-wrap gap-1.5">
          <Button type="button" size="sm" variant="outline" onClick={() => toggleAll(true)} disabled={rows.length === 0}>
            <CheckSquare className="h-3.5 w-3.5" /> All
          </Button>
          <Button type="button" size="sm" variant="outline" onClick={() => toggleAll(false)} disabled={rows.length === 0}>
            <Square className="h-3.5 w-3.5" /> None
          </Button>
          <Button type="button" size="sm" variant="secondary" onClick={() => setReloadTick((t) => t + 1)} disabled={loading}>
            {loading ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <RefreshCw className="h-3.5 w-3.5" />}
            Refresh
          </Button>
        </div>
      </div>

      {error && (
        <p role="alert" className="rounded-md border border-red-500/40 bg-red-500/10 px-3 py-2 text-xs text-red-400">
          {error}
        </p>
      )}

      {loading ? (
        <div className="flex items-center gap-2 py-4 text-xs text-muted-text">
          <Loader2 className="h-4 w-4 animate-spin text-accent-text" />
          Discovering {sourceIsSql ? "tables" : "collections"} and target schema...
        </div>
      ) : rows.length === 0 ? (
        <p className="text-xs text-muted-text">
          No {sourceIsSql ? "tables" : "collections"} discovered yet. Verify credentials and click Refresh.
        </p>
      ) : (
        <div className="space-y-2">
          {rows.map((row, index) => (
            <div
              key={row.sourceName}
              className="rounded-lg border border-subtle bg-input px-3 py-2.5 text-xs"
            >
              <div className="grid items-center gap-2 md:grid-cols-[auto_1fr_auto_1fr_auto]">
                <input
                  type="checkbox"
                  checked={row.selected}
                  onChange={() => toggleOne(index)}
                  aria-label={`Include ${row.sourceName}`}
                  className="h-4 w-4 accent-blue-600"
                />
                <div className="min-w-0">
                  <div className="truncate font-mono font-medium text-primary">{row.sourceName}</div>
                  <div className="mt-1 flex flex-wrap gap-1">
                    {row.sourceFields.slice(0, 5).map((f) => (
                      <span key={f} className="rounded bg-muted px-1.5 py-0.5 font-mono text-[10px] text-muted-text">
                        {f}
                      </span>
                    ))}
                    {row.sourceFields.length > 5 && (
                      <span className="text-[10px] text-faint">+{row.sourceFields.length - 5} more</span>
                    )}
                  </div>
                </div>
                <ArrowRight className="hidden h-4 w-4 text-faint md:block" />
                <div className="min-w-0 space-y-1">
                  <Input
                    className="h-8 font-mono text-xs"
                    aria-label={`Target name for ${row.sourceName}`}
                    value={row.targetName}
                    onChange={(e) => renameTarget(index, e.target.value)}
                  />
                  {row.targetFields.length > 0 && (
                    <div className="flex flex-wrap gap-1">
                      {row.targetFields.slice(0, 4).map((f) => (
                        <span key={f} className="rounded bg-emerald-500/10 px-1.5 py-0.5 font-mono text-[10px] text-emerald-400">
                          {f}
                        </span>
                      ))}
                    </div>
                  )}
                </div>
                <Badge variant={row.existsOnTarget ? "success" : "default"}>
                  {row.existsOnTarget ? "Existing" : "Will create"}
                </Badge>
              </div>
            </div>
          ))}
        </div>
      )}
      <MigrationRelationshipsCard relationships={relationships} />
    </div>
  );
}
