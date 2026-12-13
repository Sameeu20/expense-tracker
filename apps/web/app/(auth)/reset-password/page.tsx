import type { Metadata } from "next";
import Link from "next/link";
import { ResetPasswordForm } from "@/components/auth-forms";

export const metadata: Metadata = { title: "Choose a new password · Expense Tracker" };

export default async function ResetPasswordPage({ searchParams }: { searchParams: Promise<{ token?: string }> }) {
  const { token } = await searchParams;
  if (!token) {
    return (
      <>
        <h1>Link incomplete</h1>
        <p>This reset link is missing its token. <Link href="/forgot-password">Request a new link</Link>.</p>
      </>
    );
  }
  return (
    <>
      <h1>Choose a new password</h1>
      <ResetPasswordForm token={token} />
    </>
  );
}
