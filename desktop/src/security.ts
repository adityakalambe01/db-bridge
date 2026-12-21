export interface BrowserSecurity {
  contextIsolation: true;
  nodeIntegration: false;
  sandbox: true;
}

export const browserSecurity: BrowserSecurity = {
  contextIsolation: true,
  nodeIntegration: false,
  sandbox: true
};

export function validateHttpUrl(value: string): URL | null {
  try {
    const url = new URL(value);
    return url.protocol === "http:" || url.protocol === "https:" ? url : null;
  } catch {
    return null;
  }
}

export function sameOrigin(value: string, allowedOrigin: string): boolean {
  const valueUrl = validateHttpUrl(value);
  const allowedUrl = validateHttpUrl(allowedOrigin);
  return valueUrl !== null
    && allowedUrl !== null
    && valueUrl.origin === allowedUrl.origin;
}

export function isAllowedExternalUrl(
  value: string,
  allowedHosts: readonly string[]
): boolean {
  const parsed = validateHttpUrl(value);
  if (!parsed) return false;
  return allowedHosts.includes(parsed.hostname.toLowerCase());
}
