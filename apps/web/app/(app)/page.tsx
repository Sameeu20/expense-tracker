import type { Metadata } from "next";
import Link from "next/link";
import { BudgetBar } from "@/components/budget-bar";
import { ResendVerification } from "@/components/settings-forms";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { formatMoney } from "@/lib/format";

export const metadata: Metadata = { title: "Dashboard · Expense Tracker" };

export default async function DashboardPage({ searchParams }: { searchParams: Promise<{ welcome?: string }> }) {
  const { user, accessToken } = await requireUser("/");
  const { welcome } = await searchParams;
  const overview = await api(accessToken).budgets.overview();
  const overall = overview.overall;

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
        <h2>This month</h2>
        {overall ? (
          <>
            <p className="budget-figures">
              <strong>{formatMoney(overall.spent, overall.currency)}</strong>
              <span className="muted"> of {formatMoney(overall.amount, overall.currency)} budget</span>
            </p>
            <BudgetBar budget={overall} showPace />
            <p>
              {overall.remainingMinor > 0 ? (
                <>
                  You can spend <strong>{formatMoney(overall.dailyAllowance, overall.currency)} a day</strong> for
                  the next {overview.period.daysLeft} {overview.period.daysLeft === 1 ? "day" : "days"}.
                </>
              ) : (
                <>You&apos;ve used your whole budget this month.</>
              )}{" "}
              <Link href="/budgets">See budgets</Link>
            </p>
          </>
        ) : (
          <p>
            You&apos;ve spent <strong>{formatMoney(overview.totalSpent, overview.currency)}</strong> so far.{" "}
            <Link href="/budgets">Set a monthly budget</Link> to get a daily allowance and alerts.
          </p>
        )}
      </section>

      <section className="card">
        <h2>Get started</h2>
        <p>
          <Link href="/transactions/new">Add a transaction</Link>, set up{" "}
          <Link href="/categories">merchant rules</Link> so expenses categorize themselves, and{" "}
          <Link href="/budgets">set budgets</Link>.
        </p>
        <p className="muted">
          Your under-budget streak and XP arrive in the next milestone. Your budget month starts on day{" "}
          {user.monthStartDay}.
        </p>
      </section>
    </>
  );
}
