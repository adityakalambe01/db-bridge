/**
 * Ephemeral in-memory session state for the Electron main process.
 * Credentials are never written to disk, environment files, or renderer localStorage.
 */
export interface DesktopSession {
  readonly username: string;
  readonly token: string;
  readonly createdAtMs: number;
}

export class SessionManager {
  private current: DesktopSession | null = null;
  private readonly maxAgeMs: number;

  constructor(maxAgeMs = 8 * 60 * 60 * 1000) {
    this.maxAgeMs = maxAgeMs;
  }

  login(username: string, token: string, nowMs = Date.now()): DesktopSession {
    if (!username.trim() || username.length > 128) {
      throw new Error("A valid username is required");
    }
    if (!token || token.length > 1024) {
      throw new Error("A valid session credential is required");
    }
    this.current = Object.freeze({
      username: username.trim(),
      token,
      createdAtMs: nowMs
    });
    return this.current;
  }

  getActive(nowMs = Date.now()): DesktopSession | null {
    if (!this.current) return null;
    if (nowMs - this.current.createdAtMs > this.maxAgeMs) {
      this.clear();
      return null;
    }
    return this.current;
  }

  clear(): void {
    this.current = null;
  }
}
