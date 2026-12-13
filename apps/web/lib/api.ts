import { createApiClient } from "@expense-tracker/api-client";

/** Server-side base URL of the core API; the browser will call it through the same origin later. */
export const apiBaseUrl = process.env.API_BASE_URL ?? "http://localhost:8080";

export const api = createApiClient(apiBaseUrl, { cache: "no-store" });
