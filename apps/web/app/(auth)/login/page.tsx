import type { Metadata } from "next";
import { LoginForm } from "@/components/auth-forms";
import { safeNext } from "@/lib/current-user";

export const metadata: Metadata = { title: "Sign in · Expense Tracker" };

type Search = Promise<{ next?: string; reset?: string; passwordChanged?: string; deleted?: string }>;

export default async function LoginPage({ searchParams }: { searchParams: Search }) {
  const params = await searchParams;
  const notice = params.reset
    ? "Password updated. Sign in with your new password."
    : params.passwordChanged
      ? "Password changed. Please sign in again."
      : params.deleted
        ? "Your account and all of its data have been deleted."
        : null;
  return (
    <>
      <h1>Sign in</h1>
      {notice && <p className="alert alert-success" role="status">{notice}</p>}
      <LoginForm next={safeNext(params.next)} />
    </>
  );
}
