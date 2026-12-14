import type { NextRequest } from "next/server";
import { authApi } from "@/lib/api";
import { safeNext } from "@/lib/current-user";
import { redirectTo } from "@/lib/redirect";
import { clearSession, readSession, saveSession } from "@/lib/session";

/** Swaps the refresh token for new tokens, then sends the user back where they were going. */
export async function GET(request: NextRequest) {
  const next = safeNext(request.nextUrl.searchParams.get("next"));
  const { refreshToken } = await readSession();

  if (refreshToken) {
    try {
      await saveSession(await (await authApi()).auth.refresh(refreshToken));
      return redirectTo(next);
    } catch {
      // Expired, revoked or reused: fall through to a fresh sign-in.
    }
  }
  await clearSession();
  return redirectTo(`/login?next=${encodeURIComponent(next)}`);
}
