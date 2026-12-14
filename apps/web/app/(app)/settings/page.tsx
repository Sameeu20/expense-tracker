import type { Metadata } from "next";
import { ChangePasswordForm, DeleteAccountForm, ProfileForm } from "@/components/settings-forms";
import { requireUser } from "@/lib/current-user";

export const metadata: Metadata = { title: "Settings · Expense Tracker" };

export default async function SettingsPage() {
  const { user } = await requireUser("/settings");
  return (
    <>
      <h1>Settings</h1>
      <section className="card">
        <h2>Profile</h2>
        <p className="muted">Signed in as {user.email}{user.emailVerified ? " (verified)" : " (not verified yet)"}</p>
        <ProfileForm user={user} />
      </section>
      <section className="card">
        <h2>Password</h2>
        <ChangePasswordForm hasPassword={user.hasPassword} />
      </section>
      <section className="card">
        <h2>Your data</h2>
        <p>Download every transaction as a CSV file that opens in Excel or Google Sheets.</p>
        <p><a className="button button-secondary" href="/export/transactions.csv" download>Export transactions (CSV)</a></p>
      </section>
      <section className="card danger-zone">
        <h2>Delete account</h2>
        <DeleteAccountForm hasPassword={user.hasPassword} />
      </section>
    </>
  );
}
