import "server-only";
import type { TokenResponse } from "@expense-tracker/api-client";
import { cookies, headers } from "next/headers";

/**
 * Tokens live in httpOnly cookies set by the Next.js server, so browser JavaScript never sees them.
 * The access token cookie expires with the token; the refresh token cookie lasts as long as the session.
 */
export const ACCESS_COOKIE = "et_at";
export const REFRESH_COOKIE = "et_rt";
const REFRESH_MAX_AGE = 60 * 60 * 24 * 30;

/**
 * Secure cookies are only stored over https (Safari also refuses them on http://localhost), so the flag
 * follows the request: COOKIE_SECURE=true|false forces it, otherwise it is on when the request (or the
 * proxy in front of us, via x-forwarded-proto) used https.
 */
export async function cookieOptions() {
  const forced = process.env.COOKIE_SECURE;
  let secure: boolean;
  if (forced === "true" || forced === "false") {
    secure = forced === "true";
  } else {
    const proto = (await headers()).get("x-forwarded-proto")?.split(",")[0]?.trim();
    secure = proto === "https";
  }
  return { httpOnly: true, sameSite: "lax" as const, secure, path: "/" };
}

export async function saveSession(tokens: TokenResponse) {
  const jar = await cookies();
  const base = await cookieOptions();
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
