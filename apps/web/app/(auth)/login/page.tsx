import type { Metadata } from "next";
import { LoginForm } from "@/components/auth-forms";
import { GoogleButton } from "@/components/google-button";
import { safeNext } from "@/lib/current-user";
import { googleEnabled } from "@/lib/google";

export const metadata: Metadata = { title: "Sign in · Expense Tracker" };

type Search = Promise<{ next?: string; reset?: string; passwordChanged?: string; deleted?: string; google?: string }>;

const GOOGLE_ERRORS: Record<string, string> = {
  cancelled: "Google sign-in was cancelled.",
  unverified: "That Google account has no verified email, so it can't be used here.",
  failed: "Google sign-in didn't work. Please try again.",
};

export default async function LoginPage({ searchParams }: { searchParams: Search }) {
  const params = await searchParams;
  const googleError = params.google ? (GOOGLE_ERRORS[params.google] ?? GOOGLE_ERRORS.failed) : null;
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
      {googleError && <p className="alert alert-error" role="alert">{googleError}</p>}
      {googleEnabled() && <GoogleButton next={safeNext(params.next)} />}
      <LoginForm next={safeNext(params.next)} />
    </>
  );
}
