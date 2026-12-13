import "server-only";
import { ApiError, type ApiClient } from "@expense-tracker/api-client";
import { redirect } from "next/navigation";
import { api } from "./api";
import { readSession } from "./session";

/**
 * Runs an API call as the signed-in user from a server action. A missing or expired access token sends the
 * user through the refresh route and back to {@code returnTo}.
 */
export async function asUser<T>(returnTo: string, call: (client: ApiClient) => Promise<T>): Promise<T> {
  const { accessToken } = await readSession();
  const refresh = `/auth/refresh?next=${encodeURIComponent(returnTo)}`;
  if (!accessToken) redirect(refresh);
  try {
    return await call(api(accessToken));
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) redirect(refresh);
    throw error;
  }
}
