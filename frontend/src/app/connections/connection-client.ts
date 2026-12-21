export type ConnectionProfile = {
  id: string;
  name: string;
  connectorId: string;
  options: Record<string, string>;
  secretReference?: string;
  timeoutSeconds: number;
};

export async function listConnections(username: string, password: string) {
  return request<ConnectionProfile[]>(
    "/api/v1/connections", username, password, "GET");
}

export async function createConnection(
  username: string,
  password: string,
  requestBody: {
    name: string;
    connectorId: string;
    uri?: string;
    options?: Record<string, string>;
    secretReference?: string;
    timeoutSeconds: number;
  }
) {
  return request<ConnectionProfile>(
    "/api/v1/connections", username, password, "POST", requestBody);
}

export async function testConnection(
  username: string,
  password: string,
  id: string
) {
  return request<{profileId: string; connectorId: string; reachable: boolean}>(
    `/api/v1/connections/${id}/test`, username, password, "POST");
}

export async function updateConnection(
  username: string,
  password: string,
  id: string,
  requestBody: {
    name: string;
    connectorId: string;
    uri?: string;
    options?: Record<string, string>;
    secretReference?: string;
    timeoutSeconds: number;
  }
) {
  return request<ConnectionProfile>(
    `/api/v1/connections/${id}`, username, password, "PUT", requestBody);
}

export async function deleteConnection(
  username: string,
  password: string,
  id: string
) {
  await request<never>(
    `/api/v1/connections/${id}`, username, password, "DELETE");
}

export async function testSourceTarget(
  username: string,
  password: string,
  sourceProfileId: string,
  targetProfileId: string
) {
  return request<{
    source: {reachable: boolean; error?: string};
    target: {reachable: boolean; error?: string};
  }>(
    "/api/v1/connections/selection/test",
    username,
    password,
    "POST",
    { sourceProfileId, targetProfileId });
}

export type DiscoveryField = {
  name: string;
  dataType: string;
  nativeType: string;
  position: number;
  nullable: boolean;
  samplingConfidence: number;
};

export type DiscoveryEntity = {
  namespace: string;
  name: string;
  type: string;
  fields: DiscoveryField[];
  primaryKeys: string[];
  indexes: string[];
};

export type DiscoveryRelationship = {
  sourceEntity: string;
  targetEntity: string;
  sourceField: string;
  targetField: string;
  type: string;
};

export type DiscoveryResult = {
  provider: string;
  namespaces: string[];
  entities: DiscoveryEntity[];
  relationships: DiscoveryRelationship[];
  warnings: string[];
  metadata: Record<string, unknown>;
};

export type DiscoverySnapshot = {
  id: string;
  profileId: string;
  discoveredAt: string;
};

export async function discoverSchema(
  username: string,
  password: string,
  id: string,
  limit = 100
) {
  return request<{
    profileId: string;
    snapshotId: string;
    discoveredAt?: string;
    discovery: DiscoveryResult;
  }>(
    `/api/v1/connections/${id}/discover?limit=${limit}`,
    username, password, "POST");
}

export async function listSnapshots(
  username: string,
  password: string,
  id: string
) {
  return request<DiscoverySnapshot[]>(
    `/api/v1/connections/${id}/snapshots`,
    username, password, "GET");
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
      Authorization: `Basic ${btoa(`${username}:${password}`)}`,
      "Content-Type": "application/json"
    },
    body: body ? JSON.stringify(body) : undefined
  });
  if (!response.ok) {
    const error = await response.json().catch(() => null) as {message?: string} | null;
    throw new Error(error?.message || "Connection request failed.");
  }
  if (response.status === 204) {
    return null as T;
  }
  return await response.json() as T;
}
