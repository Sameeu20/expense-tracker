import { NextResponse, type NextRequest } from "next/server";
import { apiBaseUrl } from "@/lib/api";
import { readSession } from "@/lib/session";

/** Streams the CSV from the core API with the user's token, so the browser gets a normal file download. */
export async function GET(request: NextRequest) {
  const { accessToken } = await readSession();
  const here = `/export/transactions.csv${request.nextUrl.search}`;
  if (!accessToken) {
    return NextResponse.redirect(new URL(`/auth/refresh?next=${encodeURIComponent(here)}`, request.url));
  }
  const params = new URLSearchParams();
  for (const key of ["from", "to"]) {
    const value = request.nextUrl.searchParams.get(key);
    if (value && /^\d{4}-\d{2}-\d{2}$/.test(value)) params.set(key, value);
  }
  const query = params.toString();
  const upstream = await fetch(`${apiBaseUrl}/api/v1/transactions/export.csv${query ? `?${query}` : ""}`, {
    headers: { Authorization: `Bearer ${accessToken}` },
    cache: "no-store",
  });
  if (upstream.status === 401) {
    return NextResponse.redirect(new URL(`/auth/refresh?next=${encodeURIComponent(here)}`, request.url));
  }
  if (!upstream.ok || !upstream.body) {
    return new NextResponse("Export failed. Please try again.", { status: 502 });
  }
  const stamp = new Date().toISOString().slice(0, 10);
  return new NextResponse(upstream.body, {
    headers: {
      "Content-Type": "text/csv; charset=utf-8",
      "Content-Disposition": `attachment; filename="expense-tracker-${stamp}.csv"`,
      "Cache-Control": "no-store",
    },
  });
}
