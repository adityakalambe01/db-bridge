import { validateHttpUrl } from "./security";

const LOOPBACK_HOSTS = new Set(["127.0.0.1", "localhost", "::1"]);
const MAX_CONFIG_BYTES = 64 * 1024;
const SENSITIVE_KEYS = new Set([
  "password",
  "passwd",
  "secret",
  "token",
  "apikey",
  "api_key",
  "authorization"
]);

/**
 * Validates the configured DB Bridge API endpoint.
 * Remote endpoints MUST use HTTPS; plaintext HTTP is allowed only for loopback.
 */
export function validateApiEndpoint(rawUrl: string): URL {
  const parsed = validateHttpUrl(rawUrl);
  if (!parsed) {
    throw new Error("API endpoint must be a valid http or https URL");
  }
  const hostname = parsed.hostname.toLowerCase();
  if (parsed.protocol === "http:" && !LOOPBACK_HOSTS.has(hostname)) {
    throw new Error("Remote API endpoints must use https:// with TLS verification");
  }
  return parsed;
}

/**
 * Parses and sanitizes an imported local JSON config object.
 * Enforces a size limit and recursively redacts sensitive credential fields.
 */
export function sanitizeImportedConfig(rawJson: string): Record<string, unknown> {
  if (typeof rawJson !== "string" || !rawJson.trim()) {
    throw new Error("Configuration content must be a non-empty JSON string");
  }
  if (Buffer.byteLength(rawJson, "utf8") > MAX_CONFIG_BYTES) {
    throw new Error(`Configuration exceeds maximum size of ${MAX_CONFIG_BYTES} bytes`);
  }
  let parsed: unknown;
  try {
    parsed = JSON.parse(rawJson);
  } catch {
    throw new Error("Configuration content is not valid JSON");
  }
  if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
    throw new Error("Configuration root must be a JSON object");
  }
  return redactObject(parsed as Record<string, unknown>);
}

function redactObject(source: Record<string, unknown>): Record<string, unknown> {
  const clean: Record<string, unknown> = {};
  for (const [key, value] of Object.entries(source)) {
    if (SENSITIVE_KEYS.has(key.toLowerCase())) {
      clean[key] = "[REDACTED]";
    } else if (value && typeof value === "object" && !Array.isArray(value)) {
      clean[key] = redactObject(value as Record<string, unknown>);
    } else if (Array.isArray(value)) {
      clean[key] = value.map((item) =>
        item && typeof item === "object" && !Array.isArray(item)
          ? redactObject(item as Record<string, unknown>)
          : item
      );
    } else {
      clean[key] = value;
    }
  }
  return clean;
}
