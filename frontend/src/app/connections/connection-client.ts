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

export async function discoverSchema(
  username: string,
  password: string,
  id: string,
  limit = 100
) {
  return request<{profileId: string; snapshotId: string; discovery: unknown}>(
    `/api/v1/connections/${id}/discover?limit=${limit}`,
    username, password, "POST");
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
