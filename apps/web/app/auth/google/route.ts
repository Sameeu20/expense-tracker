import type { NextRequest } from "next/server";
import { safeNext } from "@/lib/current-user";
import { googleEnabled, OAUTH_COOKIE, OAUTH_COOKIE_PATH, startSignIn } from "@/lib/google";
import { redirectTo } from "@/lib/redirect";
import { cookieOptions } from "@/lib/session";
import { cookies } from "next/headers";

/** Sends the visitor to Google's sign-in page. Used for both sign-in and sign-up. */
export async function GET(request: NextRequest) {
  if (!googleEnabled()) return redirectTo("/login");
  const { url, pending } = startSignIn(safeNext(request.nextUrl.searchParams.get("next")));
  (await cookies()).set(OAUTH_COOKIE, JSON.stringify(pending), {
    ...(await cookieOptions()),
    path: OAUTH_COOKIE_PATH,
    maxAge: 600,
  });
  return redirectTo(url);
}
