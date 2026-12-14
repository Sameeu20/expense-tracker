import { ApiError } from "@expense-tracker/api-client";
import { cookies } from "next/headers";
import type { NextRequest } from "next/server";
import { authApi } from "@/lib/api";
import { exchangeCode, OAUTH_COOKIE, OAUTH_COOKIE_PATH, type PendingSignIn, sameState } from "@/lib/google";
import { redirectTo } from "@/lib/redirect";
import { saveSession } from "@/lib/session";

/** Google sends the visitor back here with a code. Checks state, gets the ID token, and signs in through the API. */
export async function GET(request: NextRequest) {
  const jar = await cookies();
  const raw = jar.get(OAUTH_COOKIE)?.value;
  jar.delete({ name: OAUTH_COOKIE, path: OAUTH_COOKIE_PATH });

  let pending: PendingSignIn | undefined;
  try {
    pending = raw ? (JSON.parse(raw) as PendingSignIn) : undefined;
  } catch {
    pending = undefined;
  }
  const params = request.nextUrl.searchParams;
  const code = params.get("code");
  if (params.get("error") === "access_denied") return redirectTo("/login?google=cancelled");
  if (!pending || !code || !sameState(pending.state, params.get("state"))) {
    return redirectTo("/login?google=failed");
  }

  try {
    const idToken = await exchangeCode(code, pending.verifier);
    await saveSession(await (await authApi()).auth.google(idToken, pending.nonce));
  } catch (error) {
    if (error instanceof ApiError && error.code === "PROVIDER_EMAIL_UNVERIFIED") {
      return redirectTo("/login?google=unverified");
    }
    console.error("Google sign-in failed", error instanceof Error ? error.message : error);
    return redirectTo("/login?google=failed");
  }
  return redirectTo(pending.next);
}
