import { ApiError } from "@expense-tracker/api-client";
import type { Metadata } from "next";
import Link from "next/link";
import { authApi } from "@/lib/api";

export const metadata: Metadata = { title: "Verify email · Expense Tracker" };

export default async function VerifyEmailPage({ searchParams }: { searchParams: Promise<{ token?: string }> }) {
  const { token } = await searchParams;
  let verified = false;
  let message = "This verification link is missing its token.";

  if (token) {
    try {
      await (await authApi()).auth.verifyEmail(token);
      verified = true;
    } catch (error) {
      if (!(error instanceof ApiError)) throw error;
      message = error.message;
    }
  }

  return verified ? (
    <>
      <h1>Email verified</h1>
      <p>Thanks, your email address is confirmed.</p>
      <Link className="button" href="/">Go to your dashboard</Link>
    </>
  ) : (
    <>
      <h1>Could not verify</h1>
      <p>{message} You can send a new link from your dashboard.</p>
      <Link href="/">Go to your dashboard</Link>
    </>
  );
}
