import { NextResponse, type NextRequest } from "next/server";
import { api } from "@/lib/api";
import { safeNext } from "@/lib/current-user";
import { clearSession, readSession, saveSession } from "@/lib/session";

/** Swaps the refresh token for new tokens, then sends the user back where they were going. */
export async function GET(request: NextRequest) {
  const next = safeNext(request.nextUrl.searchParams.get("next"));
  const { refreshToken } = await readSession();

  if (refreshToken) {
    try {
      await saveSession(await api().auth.refresh(refreshToken));
      return NextResponse.redirect(new URL(next, request.url));
    } catch {
      // Expired, revoked or reused: fall through to a fresh sign-in.
    }
  }
  await clearSession();
  return NextResponse.redirect(new URL(`/login?next=${encodeURIComponent(next)}`, request.url));
}
