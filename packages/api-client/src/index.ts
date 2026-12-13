/**
 * Typed client for the Spring Boot core API, shared by the web app and (later) the mobile app.
 *
 * Types are written by hand for now and mirror the API's OpenAPI spec (`/api-docs`).
 * `pnpm api:generate` writes generated types to `src/schema.d.ts` for comparison.
 */

export interface MetaResponse {
  name: string;
  version: string;
  defaultCurrency: string;
  defaultTimeZone: string;
}

export interface Profile {
  id: string;
  email: string;
  displayName: string;
  emailVerified: boolean;
  baseCurrency: string;
  timeZone: string;
  monthStartDay: number;
  createdAt: string;
}

export interface TokenResponse {
  accessToken: string;
  tokenType: "Bearer";
  /** Access token lifetime in seconds. */
  expiresIn: number;
  refreshToken: string;
  user: Profile;
}

export interface SignupRequest {
  email: string;
  password: string;
  displayName: string;
}

export interface UpdateProfileRequest {
  displayName: string;
  baseCurrency: string;
  timeZone: string;
  monthStartDay: number;
}

/** An RFC 9457 problem response from the API, with its stable `code`. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly fields: Record<string, string> = {},
  ) {
    super(message);
    this.name = "ApiError";
  }
}

export interface ApiClientOptions {
  /** Access token sent as a Bearer header. */
  accessToken?: string;
  /** Extra fetch options, for example `{ cache: "no-store" }` in Next.js. */
  init?: RequestInit;
}

export function createApiClient(baseUrl: string, options: ApiClientOptions = {}) {
  const root = baseUrl.replace(/\/$/, "");

  async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
    const headers: Record<string, string> = { Accept: "application/json" };
    if (body !== undefined) headers["Content-Type"] = "application/json";
    if (options.accessToken) headers.Authorization = `Bearer ${options.accessToken}`;

    let response: Response;
    try {
      response = await fetch(`${root}${path}`, {
        ...options.init,
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch {
      throw new ApiError(0, "NETWORK_ERROR", "Could not reach the server. Please try again.");
    }

    if (response.ok) {
      if (response.status === 204 || response.status === 202) return undefined as T;
      return (await response.json()) as T;
    }

    let problem: { code?: string; detail?: string; fields?: Record<string, string> } = {};
    try {
      problem = await response.json();
    } catch {
      // Not JSON (for example a bare 401 from the security layer).
    }
    throw new ApiError(
      response.status,
      problem.code ?? (response.status === 401 ? "UNAUTHORIZED" : "HTTP_" + response.status),
      problem.detail ?? `${method} ${path} failed with ${response.status}`,
      problem.fields ?? {},
    );
  }

  return {
    meta: () => request<MetaResponse>("GET", "/api/v1/meta"),

    auth: {
      signup: (body: SignupRequest) => request<TokenResponse>("POST", "/api/v1/auth/signup", body),
      login: (email: string, password: string) =>
        request<TokenResponse>("POST", "/api/v1/auth/login", { email, password }),
      refresh: (refreshToken: string) =>
        request<TokenResponse>("POST", "/api/v1/auth/refresh", { refreshToken }),
      logout: (refreshToken: string) => request<void>("POST", "/api/v1/auth/logout", { refreshToken }),
      verifyEmail: (token: string) => request<void>("POST", "/api/v1/auth/verify-email", { token }),
      forgotPassword: (email: string) => request<void>("POST", "/api/v1/auth/forgot-password", { email }),
      resetPassword: (token: string, newPassword: string) =>
        request<void>("POST", "/api/v1/auth/reset-password", { token, newPassword }),
    },

    me: {
      get: () => request<Profile>("GET", "/api/v1/me"),
      update: (body: UpdateProfileRequest) => request<Profile>("PATCH", "/api/v1/me", body),
      changePassword: (currentPassword: string, newPassword: string) =>
        request<void>("POST", "/api/v1/me/password", { currentPassword, newPassword }),
      resendVerification: () => request<void>("POST", "/api/v1/me/resend-verification"),
    },
  };
}

export type ApiClient = ReturnType<typeof createApiClient>;
