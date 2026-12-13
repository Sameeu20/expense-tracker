import type { Metadata } from "next";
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
        <h2>Coming next</h2>
        <p className="muted">
          Transactions, budgets and your under-budget streak arrive in the next milestones. Amounts will be shown in{" "}
          {user.baseCurrency}, and your budget month starts on day {user.monthStartDay}.
        </p>
      </section>
    </>
  );
}
