import "server-only";
import { isIP } from "node:net";
import { headers } from "next/headers";

/**
 * The visitor's IP address, so the API can rate limit sign-in attempts per visitor instead of counting every
 * request as coming from this server.
 *
 * Next.js puts the socket address in X-Forwarded-For when the request has none, and each proxy in front of
 * us appends the address it saw. TRUSTED_PROXY_COUNT says how many of those right-most entries to trust:
 * 1 (the default) takes the last entry, which is right with no proxy or with one proxy that appends, such as
 * nginx. Set 2 behind a CDN plus a load balancer, and so on. Earlier entries are ignored, since a visitor
 * can write anything there.
 */
export async function clientIp(): Promise<string | undefined> {
  const hops = Number.parseInt(process.env.TRUSTED_PROXY_COUNT ?? "1", 10);
  if (!Number.isFinite(hops) || hops < 1) return undefined;
  const chain = ((await headers()).get("x-forwarded-for") ?? "")
    .split(",")
    .map((entry) => entry.trim())
    .filter(Boolean);
  const candidate = chain[chain.length - hops]?.replace(/^::ffff:/, "");
  return candidate && isIP(candidate) ? candidate : undefined;
}
