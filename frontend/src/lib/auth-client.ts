import { apiRequest } from "@/lib/api-client";

export type AuthStatusResponse = {
  hasUsers: boolean;
};

export type LoginResponse = {
  username: string;
  role: string;
  passwordChangeRequired: boolean;
  enabled: boolean;
};

export function getAuthStatus(): Promise<AuthStatusResponse> {
  return apiRequest<AuthStatusResponse>("/api/v1/auth/status");
}

export function loginWithCredentials(
  username: string,
  password: string
): Promise<LoginResponse> {
  return apiRequest<LoginResponse>("/api/v1/auth/login", {
    method: "POST",
    body: { username, password },
  });
}

export function signupFirstAdmin(
  username: string,
  password: string,
  confirmation: string
): Promise<LoginResponse> {
  return apiRequest<LoginResponse>("/api/v1/auth/signup", {
    method: "POST",
    body: { username, password, confirmation },
  });
}
