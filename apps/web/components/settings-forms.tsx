"use client";

import type { Profile } from "@expense-tracker/api-client";
import { useActionState } from "react";
import { changePasswordAction, resendVerificationAction, updateProfileAction, deleteAccountAction } from "@/lib/actions";
import { initialFormState } from "@/lib/form";
import { Field, FormMessage, SubmitButton } from "./form-parts";

const CURRENCIES = ["INR", "USD", "EUR", "GBP", "AED", "SGD"];
const TIME_ZONES = ["Asia/Kolkata", "Asia/Dubai", "Asia/Singapore", "Europe/London", "America/New_York", "UTC"];

export function ProfileForm({ user }: { user: Profile }) {
  const [state, action] = useActionState(updateProfileAction, initialFormState);
  const currencies = CURRENCIES.includes(user.baseCurrency) ? CURRENCIES : [user.baseCurrency, ...CURRENCIES];
  const zones = TIME_ZONES.includes(user.timeZone) ? TIME_ZONES : [user.timeZone, ...TIME_ZONES];
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      <Field label="Name" name="displayName" defaultValue={user.displayName} required maxLength={80}
        error={state.fields?.displayName} />
      <div className="field">
        <label htmlFor="baseCurrency">Currency</label>
        <select id="baseCurrency" name="baseCurrency" defaultValue={user.baseCurrency}>
          {currencies.map((code) => <option key={code} value={code}>{code}</option>)}
        </select>
      </div>
      <div className="field">
        <label htmlFor="timeZone">Time zone</label>
        <select id="timeZone" name="timeZone" defaultValue={user.timeZone}>
          {zones.map((zone) => <option key={zone} value={zone}>{zone}</option>)}
        </select>
      </div>
      <Field label="Budget month starts on day" name="monthStartDay" type="number" min={1} max={28}
        defaultValue={user.monthStartDay} hint="Use your salary day, for example 1 or 25 (1 to 28)."
        error={state.fields?.monthStartDay} />
      <SubmitButton pendingText="Saving…">Save profile</SubmitButton>
    </form>
  );
}

export function DeleteAccountForm({ hasPassword }: { hasPassword: boolean }) {
  const [state, action] = useActionState(deleteAccountAction, initialFormState);
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      <p>
        This permanently deletes your account, transactions, categories, budgets, streak and XP. It can&apos;t be
        undone, so export your transactions first if you want to keep them.
      </p>
      <div className="row">
        {hasPassword && (
          <Field label="Password" name="password" type="password" autoComplete="current-password" required
            error={state.fields?.password} />
        )}
        <Field label="Type DELETE to confirm" name="confirm" autoComplete="off" required
          error={state.fields?.confirm} />
      </div>
      <button type="submit" className="button button-danger">Delete my account</button>
    </form>
  );
}

/** Without a password yet (Google sign-up), this sets the first one and needs no current password. */
export function ChangePasswordForm({ hasPassword }: { hasPassword: boolean }) {
  const [state, action] = useActionState(changePasswordAction, initialFormState);
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      {hasPassword ? (
        <Field label="Current password" name="currentPassword" type="password" autoComplete="current-password"
          required error={state.fields?.currentPassword} />
      ) : (
        <p className="muted">You sign in with Google. Set a password if you also want to sign in with your email.</p>
      )}
      <Field label="New password" name="newPassword" type="password" autoComplete="new-password" required
        minLength={10} error={state.fields?.newPassword} />
      <Field label="Confirm new password" name="confirmPassword" type="password" autoComplete="new-password"
        required error={state.fields?.confirmPassword} />
      <SubmitButton pendingText="Saving…">{hasPassword ? "Change password" : "Set password"}</SubmitButton>
      <p className="field-hint">You will be signed out on all devices.</p>
    </form>
  );
}

export function ResendVerification() {
  const [state, action] = useActionState(resendVerificationAction, initialFormState);
  return (
    <form action={action} className="inline-form">
      {state.success || state.error ? <FormMessage state={state} /> : <SubmitButton pendingText="Sending…">Resend email</SubmitButton>}
    </form>
  );
}
