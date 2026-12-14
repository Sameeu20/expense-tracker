import "server-only";
import { createHash, randomBytes, timingSafeEqual } from "node:crypto";

/**
 * Google sign-in with OpenID Connect: authorization code flow with PKCE, run by this server. The browser only
 * ever sees Google's sign-in page; the code is exchanged here with the client secret, and the ID token is sent
 * to the core API, which verifies it and issues our own tokens.
 */
const AUTHORIZE_URL = "https://accounts.google.com/o/oauth2/v2/auth";
const TOKEN_URL = "https://oauth2.googleapis.com/token";

/** Holds state, nonce and PKCE verifier between the redirect to Google and the callback. */
export const OAUTH_COOKIE = "et_oauth";
export const OAUTH_COOKIE_PATH = "/auth/google";

export interface PendingSignIn {
  state: string;
  nonce: string;
  verifier: string;
  next: string;
}

export function googleEnabled() {
  return Boolean(process.env.GOOGLE_CLIENT_ID && process.env.GOOGLE_CLIENT_SECRET);
}

/** Must match an "Authorized redirect URI" of the OAuth client in Google Cloud exactly. */
function redirectUri() {
  const base = (process.env.WEB_BASE_URL ?? "http://localhost:3000").replace(/\/$/, "");
  return `${base}/auth/google/callback`;
}

const random = () => randomBytes(32).toString("base64url");

export function startSignIn(next: string): { url: string; pending: PendingSignIn } {
  const pending: PendingSignIn = { state: random(), nonce: random(), verifier: random(), next };
  const params = new URLSearchParams({
    client_id: process.env.GOOGLE_CLIENT_ID!,
    redirect_uri: redirectUri(),
    response_type: "code",
    scope: "openid email profile",
    state: pending.state,
    nonce: pending.nonce,
    code_challenge: createHash("sha256").update(pending.verifier).digest("base64url"),
    code_challenge_method: "S256",
    prompt: "select_account",
  });
  return { url: `${AUTHORIZE_URL}?${params}`, pending };
}

export function sameState(expected: string, received: string | null) {
  if (!received) return false;
  const a = Buffer.from(expected);
  const b = Buffer.from(received);
  return a.length === b.length && timingSafeEqual(a, b);
}

/** Swaps the authorization code for Google's ID token. */
export async function exchangeCode(code: string, verifier: string): Promise<string> {
  const response = await fetch(TOKEN_URL, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      code,
      client_id: process.env.GOOGLE_CLIENT_ID!,
      client_secret: process.env.GOOGLE_CLIENT_SECRET!,
      redirect_uri: redirectUri(),
      grant_type: "authorization_code",
      code_verifier: verifier,
    }),
    cache: "no-store",
  });
  const body = (await response.json().catch(() => ({}))) as { id_token?: string };
  if (!response.ok || !body.id_token) throw new Error(`Google token exchange failed (${response.status})`);
  return body.id_token;
}
