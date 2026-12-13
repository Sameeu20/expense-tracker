import "server-only";
import { NextResponse } from "next/server";

/**
 * A redirect with a relative Location header. Building an absolute URL from request.url breaks behind
 * Docker or a proxy: the server sees its bind address (http://0.0.0.0:3000), so the browser would leave
 * the site it is on and lose its session cookies. Cookies set through next/headers still go on this response.
 */
export function redirectTo(path: string, status: 303 | 307 = 307) {
  return new NextResponse(null, { status, headers: { Location: path } });
}
