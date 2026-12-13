import type { Metadata } from "next";
import Link from "next/link";
import { ResendVerification } from "@/components/settings-forms";
import { requireUser } from "@/lib/current-user";

export const metadata: Metadata = { title: "Dashboard · Expense Tracker" };

export default async function DashboardPage({ searchParams }: { searchParams: Promise<{ welcome?: string }> }) {
  const { user } = await requireUser("/");
  const { welcome } = await searchParams;

  return (
    <>
      <h1>{welcome ? `Welcome, ${user.displayName}!` : `Hi, ${user.displayName}`}</h1>

      {!user.emailVerified && (
        <section className="card notice" aria-label="Email verification">
          <p>
            Please verify <strong>{user.email}</strong>. We sent you a link when you signed up.
          </p>
          <ResendVerification />
        </section>
      )}

      <section className="card">
        <h2>Get started</h2>
        <p>
          <Link href="/transactions/new">Add a transaction</Link> or set up{" "}
          <Link href="/categories">merchant rules</Link> so expenses categorize themselves.
        </p>
        <p className="muted">
          Budgets and your under-budget streak arrive in the next milestones. Your budget month starts on day{" "}
          {user.monthStartDay}.
        </p>
      </section>
    </>
  );
}
