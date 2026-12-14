import "server-only";
import { createApiClient } from "@expense-tracker/api-client";
import { clientIp } from "./client-ip";

/** Base URL of the core API as seen from the Next.js server. The browser never calls it directly. */
export const apiBaseUrl = process.env.API_BASE_URL ?? "http://localhost:8080";

/** A client for one request: pass the user's access token for authenticated calls. */
export function api(accessToken?: string) {
  return createApiClient(apiBaseUrl, { accessToken, init: { cache: "no-store" } });
}

/**
 * A client for the sign-in endpoints (login, signup, refresh, password reset, email verification). It passes
 * the visitor's IP on, so the API's per-IP rate limit counts each visitor separately.
 */
export async function authApi() {
  const ip = await clientIp();
  return createApiClient(apiBaseUrl, {
    init: { cache: "no-store" },
    headers: ip ? { "X-Forwarded-For": ip } : undefined,
  });
}
