"use client";

import Link from "next/link";
import { useActionState } from "react";
import {
  forgotPasswordAction,
  loginAction,
  resetPasswordAction,
  signupAction,
} from "@/lib/actions";
import { initialFormState } from "@/lib/form";
import { Field, FormMessage, SubmitButton } from "./form-parts";

export function LoginForm({ next }: { next: string }) {
  const [state, action] = useActionState(loginAction, initialFormState);
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      <input type="hidden" name="next" value={next} />
      <Field label="Email" name="email" type="email" autoComplete="email" required error={state.fields?.email} />
      <Field label="Password" name="password" type="password" autoComplete="current-password" required
        error={state.fields?.password} />
      <SubmitButton pendingText="Signing in…">Sign in</SubmitButton>
      <p className="form-links">
        <Link href="/forgot-password">Forgot password?</Link>
        <span>New here? <Link href="/signup">Create an account</Link></span>
      </p>
    </form>
  );
}

export function SignupForm() {
  const [state, action] = useActionState(signupAction, initialFormState);
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      <Field label="Name" name="displayName" autoComplete="name" required maxLength={80}
        error={state.fields?.displayName} />
      <Field label="Email" name="email" type="email" autoComplete="email" required error={state.fields?.email} />
      <Field label="Password" name="password" type="password" autoComplete="new-password" required minLength={10}
        hint="At least 10 characters. A short sentence works well." error={state.fields?.password} />
      <SubmitButton pendingText="Creating account…">Create account</SubmitButton>
      <p className="form-links">
        <span>Already have an account? <Link href="/login">Sign in</Link></span>
      </p>
    </form>
  );
}

export function ForgotPasswordForm() {
  const [state, action] = useActionState(forgotPasswordAction, initialFormState);
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      <Field label="Email" name="email" type="email" autoComplete="email" required error={state.fields?.email} />
      <SubmitButton pendingText="Sending…">Send reset link</SubmitButton>
      <p className="form-links"><Link href="/login">Back to sign in</Link></p>
    </form>
  );
}

export function ResetPasswordForm({ token }: { token: string }) {
  const [state, action] = useActionState(resetPasswordAction, initialFormState);
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      <input type="hidden" name="token" value={token} />
      <Field label="New password" name="newPassword" type="password" autoComplete="new-password" required
        minLength={10} hint="At least 10 characters." error={state.fields?.newPassword} />
      <Field label="Confirm new password" name="confirmPassword" type="password" autoComplete="new-password"
        required error={state.fields?.confirmPassword} />
      <SubmitButton pendingText="Saving…">Set new password</SubmitButton>
    </form>
  );
}
