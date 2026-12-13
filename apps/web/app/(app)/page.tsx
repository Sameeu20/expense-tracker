import type { Metadata } from "next";
import Link from "next/link";
import { BudgetBar } from "@/components/budget-bar";
import { CategoryBreakdown, DailySpendChart } from "@/components/charts";
import { ResendVerification } from "@/components/settings-forms";
import { StreakCard } from "@/components/streak-card";
import { TransactionRow } from "@/components/transaction-row";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { formatMoney } from "@/lib/format";

export const metadata: Metadata = { title: "Dashboard · Expense Tracker" };

export default async function DashboardPage({ searchParams }: { searchParams: Promise<{ welcome?: string }> }) {
  const { user, accessToken } = await requireUser("/");
  const { welcome } = await searchParams;
  const client = api(accessToken);
  const [overview, progress, summary, recent] = await Promise.all([
    client.budgets.overview(),
    client.progress(),
    client.reports.summary(),
    client.transactions.list({ size: 5 }),
  ]);
  const overall = overview.overall;
  const isNew = recent.totalItems === 0;

  return (
    <>
      <header className="page-hero">
        <div>
          <p className="eyebrow">{new Date().toLocaleDateString("en-IN", { weekday: "long", day: "numeric", month: "long", timeZone: user.timeZone })}</p>
          <h1>{welcome ? `Welcome, ${user.displayName}!` : `Hey ${user.displayName}`} <span aria-hidden="true">👋</span></h1>
        </div>
        <Link href="/transactions/new" className="button hide-mobile">+ Add expense</Link>
      </header>

      {!user.emailVerified && (
        <section className="card notice" aria-label="Email verification">
          <p>
            Please verify <strong>{user.email}</strong>. We sent you a link when you signed up.
          </p>
          <ResendVerification />
        </section>
      )}

      {isNew && (
        <section className="card">
          <h2>Get started</h2>
          <ol>
            <li><Link href="/budgets">Set a monthly budget</Link> to get a daily allowance and start your streak.</li>
            <li><Link href="/transactions/new">Add your first transaction</Link>.</li>
            <li>Set up <Link href="/categories">merchant rules</Link> so expenses categorize themselves.</li>
          </ol>
        </section>
      )}

      <div className="hero-grid">
      <StreakCard progress={progress} showLink />

      <section className="card month-card">
        <h2>This month</h2>
        {overall ? (
          <>
            <p className="budget-figures big">
              <strong>{formatMoney(overall.spent, overall.currency)}</strong>
              <span className="muted"> of {formatMoney(overall.amount, overall.currency)}</span>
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
              <Link href="/budgets" className="arrow-link">See budgets</Link>
            </p>
          </>
        ) : (
          <p>
            You&apos;ve spent <strong>{formatMoney(summary.spent, summary.currency)}</strong> so far.{" "}
            <Link href="/budgets">Set a monthly budget</Link> to get a daily allowance and alerts.
          </p>
        )}
      </section>
      </div>

      {summary.spentMinor > 0 && (
        <section className="card">
          <h2>Spending per day</h2>
          <DailySpendChart daily={summary.daily} currency={summary.currency} />
        </section>
      )}

      <div className="dashboard-grid">
        <section className="card">
          <h2>Top categories</h2>
          <CategoryBreakdown categories={summary.categories} currency={summary.currency} limit={4} />
          <p className="small"><Link href="/reports" className="arrow-link">All reports</Link></p>
        </section>
        <section className="card">
          <h2>Recent transactions</h2>
          {recent.items.length === 0 ? (
            <p className="muted">Nothing yet. <Link href="/transactions/new">Add a transaction</Link>.</p>
          ) : (
            <ul className="txn-list compact">
              {recent.items.map((t) => <li key={t.id}><TransactionRow t={t} /></li>)}
            </ul>
          )}
          <p className="small"><Link href="/transactions" className="arrow-link">All transactions</Link></p>
        </section>
      </div>
    </>
  );
}
