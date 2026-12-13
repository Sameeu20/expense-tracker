import "server-only";
import { createApiClient } from "@expense-tracker/api-client";

/** Base URL of the core API as seen from the Next.js server. The browser never calls it directly. */
export const apiBaseUrl = process.env.API_BASE_URL ?? "http://localhost:8080";

/** A client for one request: pass the user's access token for authenticated calls. */
export function api(accessToken?: string) {
  return createApiClient(apiBaseUrl, { accessToken, init: { cache: "no-store" } });
}
