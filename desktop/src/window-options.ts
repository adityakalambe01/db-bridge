import { browserSecurity } from "./security";

export function secureWebPreferences(preload: string) {
  if (!preload.trim()) {
    throw new Error("A preload script path is required");
  }
  return {
    ...browserSecurity,
    preload
  } as const;
}
