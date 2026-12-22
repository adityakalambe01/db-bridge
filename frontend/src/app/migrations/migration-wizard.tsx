"use client";

import { type FormEvent, useEffect, useState } from "react";
import { AlertTriangle, Play, Rocket } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Input, Select, Textarea } from "@/components/ui/input";
import type { ConnectionProfile } from "../connections/connection-client";
import {
  checkPairCompatibility,
  type CompatibilityResult,
  createMigrationDefinition,
  createMigrationJob,
  startMigrationJob,
} from "./migration-client";
import { MigrationMappingPanel } from "./migration-mapping-panel";

type Props = {
  username: string;
  password: string;
  profiles: ConnectionProfile[];
  onCreated: () => Promise<void>;
  onMessage: (message: string) => void;
  onError: (message: string) => void;
};

export function MigrationWizard({
  username, password, profiles, onCreated, onMessage, onError,
}: Props) {
  const [displayName, setDisplayName] = useState("");
  const [sourceProfileId, setSourceProfileId] = useState("");
  const [targetProfileId, setTargetProfileId] = useState("");
  const [dryRun, setDryRun] = useState(true);
  const [startImmediately, setStartImmediately] = useState(false);
  const [totalRecords, setTotalRecords] = useState("");
  const [configJson, setConfigJson] = useState("{}");
  const [compatibility, setCompatibility] = useState<CompatibilityResult | null>(null);
  const [acknowledgeWarnings, setAcknowledgeWarnings] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const sourceProfile = profiles.find((p) => p.id === sourceProfileId);
  const targetProfile = profiles.find((p) => p.id === targetProfileId);

  useEffect(() => {
    if (!sourceProfile || !targetProfile || !username || !password) return;
    let cancelled = false;
    checkPairCompatibility(
      username,
      password,
      sourceProfile.connectorId,
      targetProfile.connectorId
    )
      .then((res) => {
        if (!cancelled) setCompatibility(res);
      })
      .catch(() => {
        if (!cancelled) setCompatibility(null);
      });
    return () => {
      cancelled = true;
    };
  }, [username, password, sourceProfile, targetProfile]);

  const hasWarnings = Boolean(
    sourceProfile && targetProfile && (
      compatibility?.status === "BLOCKED"
      || compatibility?.status === "NEEDS_USER_DECISION"
      || (compatibility?.warnings?.length ?? 0) > 0
      || sourceProfile.connectorId !== targetProfile.connectorId
    )
  );

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    onError("");
    onMessage("");
    if (!username || !password) {
      onError("Enter API credentials first.");
      return;
    }
    if (!sourceProfileId || !targetProfileId) {
      onError("Select both a source and target connection.");
      return;
    }
    setSubmitting(true);
    try {
      const parsedTotal = totalRecords.trim()
        ? Number.parseInt(totalRecords.trim(), 10)
        : undefined;
      if (parsedTotal !== undefined && (!Number.isFinite(parsedTotal) || parsedTotal < 0)) {
        throw new Error("Total records must be a non-negative integer.");
      }
      const trimmedConfig = configJson.trim();
      if (trimmedConfig) JSON.parse(trimmedConfig);
      const definition = await createMigrationDefinition(username, password, {
        displayName: displayName.trim() || "SQL migration",
        sourceProfileId,
        targetProfileId,
        mappingRevision: 1,
        configJson: trimmedConfig || "{}",
      });
      const job = await createMigrationJob(username, password, {
        definitionId: definition.id,
        dryRun,
        totalRecords: parsedTotal,
      });
      if (startImmediately) await startMigrationJob(username, password, job.id);
      setDisplayName("");
      setTotalRecords("");
      onMessage(
        `Created definition "${definition.displayName}" and job ${job.id}` +
          `${dryRun ? " (dry-run)" : ""}${startImmediately ? " and started it." : "."}`
      );
      await onCreated();
    } catch (err) {
      onError(err instanceof Error ? err.message : "Failed to create migration.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle>New migration</CardTitle>
        <CardDescription>
          Create a migration definition and queue a dry-run preview or execution job.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid gap-3 md:grid-cols-2">
            <label className="block space-y-1 text-sm text-secondary">
              <span>Display name</span>
              <Input
                placeholder="e.g. Postgres orders to MySQL"
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                required
              />
            </label>
            <label className="block space-y-1 text-sm text-secondary">
              <span>Estimated total records (optional)</span>
              <Input
                type="number"
                min={0}
                placeholder="Leave blank if unknown"
                value={totalRecords}
                onChange={(e) => setTotalRecords(e.target.value)}
              />
            </label>
            <label className="block space-y-1 text-sm text-secondary">
              <span>Source connection</span>
              <Select value={sourceProfileId} onChange={(e) => setSourceProfileId(e.target.value)} required>
                <option value="">Select source...</option>
                {profiles.map((p) => (
                  <option key={p.id} value={p.id}>{p.name} ({p.connectorId})</option>
                ))}
              </Select>
            </label>
            <label className="block space-y-1 text-sm text-secondary">
              <span>Target connection</span>
              <Select value={targetProfileId} onChange={(e) => setTargetProfileId(e.target.value)} required>
                <option value="">Select target...</option>
                {profiles.map((p) => (
                  <option key={p.id} value={p.id}>{p.name} ({p.connectorId})</option>
                ))}
              </Select>
            </label>
          </div>
          <MigrationMappingPanel
            username={username}
            password={password}
            sourceProfile={sourceProfile}
            targetProfile={targetProfile}
            onConfigChange={setConfigJson}
          />
          <label className="block space-y-1 text-sm text-secondary">
            <span>Mapping config JSON (auto-generated or edit manually)</span>
            <Textarea rows={3} className="font-mono text-xs" value={configJson} onChange={(e) => setConfigJson(e.target.value)} />
          </label>
          <div className="flex flex-wrap items-center gap-6 text-sm text-secondary">
            <label className="flex items-center gap-2">
              <input type="checkbox" checked={dryRun} onChange={(e) => setDryRun(e.target.checked)} />
              Dry-run (preview without writing target data)
            </label>
            <label className="flex items-center gap-2">
              <input type="checkbox" checked={startImmediately} onChange={(e) => setStartImmediately(e.target.checked)} />
              Start job immediately after creating
            </label>
          </div>
          {sourceProfile && targetProfile && (
            <div
              role="status"
              className="space-y-2 rounded-md border border-amber-500/40 bg-amber-500/10 px-3 py-2 text-xs text-secondary"
            >
              <div className="flex items-start gap-2">
                <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0 text-amber-500" />
                <span>
                  <strong>{sourceProfile.connectorId} → {targetProfile.connectorId}:</strong>{" "}
                  {compatibility?.reason
                    ?? (compatibility?.warnings?.length
                      ? compatibility.warnings.join(" ")
                      : "Server compatibility verified. Review warnings before running non-dry-run jobs.")}
                </span>
              </div>
              {!dryRun && hasWarnings && (
                <label className="flex items-center gap-2 text-secondary">
                  <input
                    type="checkbox"
                    checked={acknowledgeWarnings}
                    onChange={(e) => setAcknowledgeWarnings(e.target.checked)}
                  />
                  I acknowledge the compatibility and potential data-loss warnings.
                </label>
              )}
            </div>
          )}
          <Button
            type="submit"
            disabled={
              submitting
              || !username
              || !password
              || profiles.length === 0
              || (!dryRun && hasWarnings && !acknowledgeWarnings)
            }
          >
            {startImmediately ? <Rocket className="h-4 w-4" /> : <Play className="h-4 w-4" />}
            {submitting
              ? "Creating..."
              : dryRun
                ? "Create dry-run job"
                : "Create migration job"}
          </Button>
        </form>
      </CardContent>
    </Card>
  );
}
