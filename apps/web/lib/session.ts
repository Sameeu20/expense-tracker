import "server-only";
import type { TokenResponse } from "@expense-tracker/api-client";
import { cookies } from "next/headers";

/**
 * Tokens live in httpOnly cookies set by the Next.js server, so browser JavaScript never sees them.
 * The access token cookie expires with the token; the refresh token cookie lasts as long as the session.
 */
export const ACCESS_COOKIE = "et_at";
export const REFRESH_COOKIE = "et_rt";
const REFRESH_MAX_AGE = 60 * 60 * 24 * 30;

const base = {
  httpOnly: true,
  sameSite: "lax" as const,
  secure: process.env.NODE_ENV === "production",
  path: "/",
};

export async function saveSession(tokens: TokenResponse) {
  const jar = await cookies();
  jar.set(ACCESS_COOKIE, tokens.accessToken, { ...base, maxAge: Math.max(tokens.expiresIn - 30, 30) });
  jar.set(REFRESH_COOKIE, tokens.refreshToken, { ...base, maxAge: REFRESH_MAX_AGE });
}

export async function clearSession() {
  const jar = await cookies();
  jar.delete(ACCESS_COOKIE);
  jar.delete(REFRESH_COOKIE);
}

export async function readSession() {
  const jar = await cookies();
  return {
    accessToken: jar.get(ACCESS_COOKIE)?.value,
    refreshToken: jar.get(REFRESH_COOKIE)?.value,
  };
}
