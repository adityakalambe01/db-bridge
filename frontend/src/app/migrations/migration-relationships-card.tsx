"use client";

import { ArrowRight, GitBranch } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import type {
  DiscoveryEntity,
  DiscoveryRelationship,
} from "../connections/connection-client";

export type DisplayRelationship = {
  sourceEntity: string;
  sourceField: string;
  targetEntity: string;
  targetField: string;
  type: string;
  inferred: boolean;
};

export function collectRelationships(
  entities: DiscoveryEntity[],
  explicit: DiscoveryRelationship[]
): DisplayRelationship[] {
  const result: DisplayRelationship[] = [];
  const seen = new Set<string>();

  for (const rel of explicit) {
    const key = `${rel.sourceEntity}.${rel.sourceField}->${rel.targetEntity}.${rel.targetField}`;
    if (seen.has(key)) continue;
    seen.add(key);
    result.push({
      sourceEntity: rel.sourceEntity,
      sourceField: rel.sourceField,
      targetEntity: rel.targetEntity,
      targetField: rel.targetField,
      type: rel.type || "FOREIGN_KEY",
      inferred: false,
    });
  }

  const byLowerName = new Map<string, DiscoveryEntity>();
  for (const entity of entities) {
    byLowerName.set(entity.name.toLowerCase(), entity);
  }

  for (const entity of entities) {
    for (const field of entity.fields) {
      const lowerField = field.name.toLowerCase();
      if (!lowerField.endsWith("_id") || lowerField === "_id") continue;
      const base = lowerField.slice(0, -3);
      const target =
        byLowerName.get(base) ??
        byLowerName.get(`${base}s`) ??
        byLowerName.get(`${base}es`);
      if (!target || target.name === entity.name) continue;
      const targetKey = target.primaryKeys[0] ?? (
        target.fields.some((f) => f.name === "_id") ? "_id" : "id"
      );
      const key = `${entity.name}.${field.name}->${target.name}.${targetKey}`;
      if (seen.has(key)) continue;
      seen.add(key);
      result.push({
        sourceEntity: entity.name,
        sourceField: field.name,
        targetEntity: target.name,
        targetField: targetKey,
        type: "INFERRED_REF",
        inferred: true,
      });
    }
  }

  return result;
}

export function MigrationRelationshipsCard({
  relationships,
}: {
  relationships: DisplayRelationship[];
}) {
  if (relationships.length === 0) return null;

  return (
    <div className="space-y-2 rounded-lg border border-subtle bg-input/60 p-3">
      <div className="flex items-center justify-between gap-2">
        <span className="flex items-center gap-1.5 text-xs font-semibold text-primary">
          <GitBranch className="h-3.5 w-3.5 text-accent-text" />
          Detected relationships ({relationships.length})
        </span>
        <span className="text-[11px] text-faint">Foreign keys &amp; inferred references</span>
      </div>
      <div className="grid gap-1.5 md:grid-cols-2">
        {relationships.map((rel) => (
          <div
            key={`${rel.sourceEntity}.${rel.sourceField}->${rel.targetEntity}.${rel.targetField}`}
            className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-subtle bg-card px-2.5 py-1.5 text-[11px]"
          >
            <span className="flex flex-wrap items-center gap-1.5 font-mono text-secondary">
              <strong className="text-primary">{rel.sourceEntity}</strong>
              <span className="text-faint">.{rel.sourceField}</span>
              <ArrowRight className="h-3 w-3 text-accent-text" />
              <strong className="text-primary">{rel.targetEntity}</strong>
              <span className="text-faint">.{rel.targetField}</span>
            </span>
            <Badge variant={rel.inferred ? "warning" : "success"} className="px-1.5 py-0 text-[10px]">
              {rel.inferred ? "Inferred" : rel.type}
            </Badge>
          </div>
        ))}
      </div>
    </div>
  );
}
