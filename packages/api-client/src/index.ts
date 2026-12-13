/**
 * Typed client for the Spring Boot core API.
 *
 * From M1 on, request and response types are generated from the API's OpenAPI spec:
 * run the core API locally, then `pnpm api:generate` to refresh `src/schema.d.ts`.
 */

export interface MetaResponse {
  name: string;
  version: string;
  defaultCurrency: string;
  defaultTimeZone: string;
}

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

export function createApiClient(baseUrl: string, init: RequestInit = {}) {
  async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
    const response = await fetch(`${baseUrl.replace(/\/$/, "")}${path}`, {
      ...init,
      ...options,
      headers: { Accept: "application/json", ...init.headers, ...options.headers },
    });
    if (!response.ok) {
      throw new ApiError(response.status, `${options.method ?? "GET"} ${path} failed with ${response.status}`);
    }
    return (await response.json()) as T;
  }

  return {
    meta: () => request<MetaResponse>("/api/v1/meta"),
  };
}

export type ApiClient = ReturnType<typeof createApiClient>;
