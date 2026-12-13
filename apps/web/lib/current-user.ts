import "server-only";
import { ApiError, type Profile } from "@expense-tracker/api-client";
import { redirect } from "next/navigation";
import { api } from "./api";
import { readSession } from "./session";

/** Only same-site paths are allowed as a post-login destination, so links cannot redirect elsewhere. */
export function safeNext(next: string | null | undefined, fallback = "/") {
  return next && next.startsWith("/") && !next.startsWith("//") ? next : fallback;
}

/**
 * Returns the signed-in user, or redirects: to the refresh route when only the refresh token is left
 * (server components cannot set cookies), otherwise to the login page.
 */
export async function requireUser(currentPath: string): Promise<{ user: Profile; accessToken: string }> {
  const { accessToken, refreshToken } = await readSession();
  const next = encodeURIComponent(currentPath);

  if (accessToken) {
    try {
      const user = await api(accessToken).me.get();
      return { user, accessToken };
    } catch (error) {
      if (!(error instanceof ApiError) || error.status !== 401) throw error;
    }
  }
  if (refreshToken) redirect(`/auth/refresh?next=${next}`);
  redirect(`/login?next=${next}`);
}
