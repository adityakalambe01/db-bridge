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

function encodeBasicAuth(username: string, password: string): string {
  const bytes = new TextEncoder().encode(`${username}:${password}`);
  let binary = "";
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary);
}

async function request<T>(
  path: string,
  username: string,
  password: string,
  method: string,
  body?: unknown
) {
  const response = await fetch(path, {
    method,
    headers: {
      Authorization: `Basic ${encodeBasicAuth(username, password)}`,
      "Content-Type": "application/json"
    },
    body: body ? JSON.stringify(body) : undefined
  });
  if (!response.ok) {
    const error = await response.json().catch(() => null) as { message?: string } | null;
    throw new Error(error?.message || "Migration API request failed.");
  }
  if (response.status === 204) {
    return null as T;
  }
  return await response.json() as T;
}
