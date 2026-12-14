import type { Metadata } from "next";
import { SignupForm } from "@/components/auth-forms";
import { GoogleButton } from "@/components/google-button";
import { googleEnabled } from "@/lib/google";

export const metadata: Metadata = { title: "Create account · Expense Tracker" };

export default function SignupPage() {
  return (
    <>
      <h1>Create your account</h1>
      <p className="muted">Set a budget, stay under it, and build your streak.</p>
      {googleEnabled() && <GoogleButton />}
      <SignupForm />
    </>
  );
}
