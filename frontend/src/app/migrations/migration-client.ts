export type MigrationJobStatus =
  | "CREATED"
  | "QUEUED"
  | "RUNNING"
  | "VALIDATING"
  | "COMPLETED"
  | "COMPLETED_WITH_WARNINGS"
  | "FAILED"
  | "CANCELLED";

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

export function listMigrationJobs(username: string, password: string) {
  return request<MigrationJob[]>("/api/v1/migrations/jobs", username, password, "GET");
}

export function getMigrationTiming(username: string, password: string, jobId: string) {
  return request<MigrationTiming>(
    `/api/v1/migrations/jobs/${jobId}/timing`, username, password, "GET");
}

export function listMigrationEvents(username: string, password: string, jobId: string) {
  return request<MigrationEvent[]>(
    `/api/v1/migrations/jobs/${jobId}/events`, username, password, "GET");
}

export function cancelMigrationJob(username: string, password: string, jobId: string) {
  return request<MigrationJob>(
    `/api/v1/migrations/jobs/${jobId}/cancel`, username, password, "POST");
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
  method: string
) {
  const response = await fetch(path, {
    method,
    headers: {
      Authorization: `Basic ${encodeBasicAuth(username, password)}`,
      "Content-Type": "application/json"
    }
  });
  if (!response.ok) {
    const error = await response.json().catch(() => null) as { message?: string } | null;
    throw new Error(error?.message || "Migration API request failed.");
  }
  return await response.json() as T;
}
