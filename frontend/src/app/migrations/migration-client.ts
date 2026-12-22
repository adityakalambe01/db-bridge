import { apiRequest, encodeBasicAuth } from "@/lib/api-client";
import { connectorFamilyFor } from "@/lib/connector-family";

export type MigrationJobStatus =
  | "CREATED"
  | "QUEUED"
  | "RUNNING"
  | "VALIDATING"
  | "COMPLETED"
  | "COMPLETED_WITH_WARNINGS"
  | "FAILED"
  | "CANCELLED";

export type MigrationDefinition = {
  id: string;
  displayName: string;
  sourceProfileId: string;
  targetProfileId: string;
  sourceSnapshotId: string | null;
  targetSnapshotId: string | null;
  mappingRevision: number;
  configJson: string | null;
  createdAt: string;
  updatedAt: string;
};

export type MigrationJob = {
  id: string;
  definitionId: string;
  status: MigrationJobStatus;
  dryRun: boolean;
  mappingRevision: number;
  sourceProfileId: string;
  targetProfileId: string;
  totalRecords: number | null;
  processedRecords: number;
  succeededRecords: number;
  skippedRecords: number;
  failedRecords: number;
  validationStatus: string | null;
  errorCode: string | null;
  errorMessage: string | null;
  createdAt: string;
  startedAt: string | null;
  completedAt: string | null;
  durationMillis: number | null;
};

export type MigrationTiming = {
  jobId: string;
  status: MigrationJobStatus;
  elapsedMillis: number;
  recordsPerSecond: number | null;
  etaAvailable: boolean;
  estimatedRemainingMillis: number | null;
  confidence: string;
  unavailableReason: string | null;
};

export type MigrationEvent = {
  id: string;
  jobId: string;
  eventType: string;
  fromStatus: string | null;
  toStatus: string | null;
  errorCode: string | null;
  message: string | null;
  occurredAt: string;
};

export type MigrationSummary = {
  totalJobs: number;
  byStatus: Record<string, number>;
  totalProcessedRecords: number;
  totalSucceededRecords: number;
  totalSkippedRecords: number;
  totalFailedRecords: number;
  totalDurationMillis: number;
  averageDurationMillis: number | null;
  generatedAt: string;
};

export function listMigrationDefinitions(username: string, password: string) {
  return request<MigrationDefinition[]>(
    "/api/v1/migrations/definitions", username, password, "GET");
}

export function createMigrationDefinition(
  username: string,
  password: string,
  body: {
    displayName: string;
    sourceProfileId: string;
    targetProfileId: string;
    mappingRevision?: number;
    configJson?: string;
  }
) {
  return request<MigrationDefinition>(
    "/api/v1/migrations/definitions", username, password, "POST", body);
}

export function createMigrationJob(
  username: string,
  password: string,
  body: {
    definitionId: string;
    dryRun: boolean;
    totalRecords?: number;
  }
) {
  return request<MigrationJob>(
    "/api/v1/migrations/jobs", username, password, "POST", body);
}

export function listMigrationJobs(username: string, password: string) {
  return request<MigrationJob[]>(
    "/api/v1/migrations/jobs", username, password, "GET");
}

export function getMigrationTiming(
  username: string,
  password: string,
  jobId: string
) {
  return request<MigrationTiming>(
    `/api/v1/migrations/jobs/${jobId}/timing`, username, password, "GET");
}

export function listMigrationEvents(
  username: string,
  password: string,
  jobId: string
) {
  return request<MigrationEvent[]>(
    `/api/v1/migrations/jobs/${jobId}/events`, username, password, "GET");
}

export function startMigrationJob(
  username: string,
  password: string,
  jobId: string
) {
  return request<MigrationJob>(
    `/api/v1/migrations/jobs/${jobId}/start`, username, password, "POST");
}

export function cancelMigrationJob(
  username: string,
  password: string,
  jobId: string
) {
  return request<MigrationJob>(
    `/api/v1/migrations/jobs/${jobId}/cancel`, username, password, "POST");
}

export async function deleteMigrationJob(
  username: string,
  password: string,
  jobId: string
) {
  await request<never>(
    `/api/v1/migrations/jobs/${jobId}`, username, password, "DELETE");
}

export function getMigrationSummary(
  username: string,
  password: string,
  filters: { status?: string; from?: string; to?: string; query?: string } = {}
) {
  const params = new URLSearchParams();
  if (filters.status && filters.status !== "ALL") params.set("status", filters.status);
  if (filters.from) params.set("from", filters.from);
  if (filters.to) params.set("to", filters.to);
  if (filters.query?.trim()) params.set("query", filters.query.trim());
  const qs = params.toString() ? `?${params.toString()}` : "";
  return request<MigrationSummary>(
    `/api/v1/migrations/summary${qs}`, username, password, "GET");
}

export async function downloadMigrationReport(
  username: string,
  password: string,
  jobId: string,
  format: "json" | "csv"
): Promise<void> {
  const response = await fetch(
    `/api/v1/migrations/jobs/${jobId}/report?format=${format}`,
    {
      headers: { Authorization: `Basic ${encodeBasicAuth(username, password)}` }
    }
  );
  if (!response.ok) {
    throw new Error("Could not download migration report.");
  }
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = `migration-${jobId}.${format}`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export type CompatibilityResult = {
  status: string;
  requiredPolicies: string[];
  warnings: string[];
  reason: string;
};

export function checkPairCompatibility(
  username: string,
  password: string,
  sourceProvider: string,
  targetProvider: string
) {
  return request<CompatibilityResult>(
    "/api/v1/compatibility/check",
    username,
    password,
    "POST",
    {
      sourceFamily: connectorFamilyFor(sourceProvider),
      sourceBoundedRead: true,
      targetFamily: connectorFamilyFor(targetProvider),
      targetBoundedWrite: true,
      suppliedPolicies: [],
    }
  );
}

function request<T>(
  path: string,
  username: string,
  password: string,
  method: string,
  body?: unknown
) {
  return apiRequest<T>(path, { method, username, password, body });
}
