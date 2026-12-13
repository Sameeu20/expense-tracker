import type { Metadata } from "next";
import Link from "next/link";
import { CategoryBreakdown, DailySpendChart, MonthlyChart } from "@/components/charts";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { formatDate, formatMoney } from "@/lib/format";

export const metadata: Metadata = { title: "Reports · Expense Tracker" };

export default async function ReportsPage({ searchParams }: { searchParams: Promise<{ date?: string }> }) {
  const { date } = await searchParams;
  const valid = date && /^\d{4}-\d{2}-\d{2}$/.test(date) ? date : undefined;
  const { accessToken } = await requireUser(valid ? `/reports?date=${valid}` : "/reports");
  const client = api(accessToken);
  // The budget overview knows the user's budget month boundaries and its neighbours.
  const { period } = await client.budgets.overview(valid);
  const [summary, monthly] = await Promise.all([client.reports.summary(period.start, period.end), client.reports.monthly(6)]);
  const { currency } = summary;

  return (
    <>
      <div className="page-header">
        <h1>Reports</h1>
        <a className="button button-secondary" href={`/export/transactions.csv?from=${period.start}&to=${period.end}`} download>
          Export this month (CSV)
        </a>
      </div>

      <div className="month-nav">
        <Link href={`/reports?date=${period.previousStart}`} aria-label="Previous month">‹</Link>
        <strong>{formatDate(period.start)} to {formatDate(period.end)}</strong>
        <Link href={`/reports?date=${period.nextStart}`} aria-label="Next month">›</Link>
        {!period.current && <Link href="/reports" className="small">This month</Link>}
      </div>

      <div className="totals-row">
        <div><span className="muted">Spent</span><strong>{formatMoney(summary.spent, currency)}</strong></div>
        <div><span className="muted">Received</span><strong>{formatMoney(summary.received, currency)}</strong></div>
        <div><span className="muted">Transactions</span><strong>{summary.transactionCount}</strong></div>
      </div>

      <section className="card">
        <h2>By category</h2>
        <CategoryBreakdown categories={summary.categories} currency={currency} />
      </section>

      <section className="card">
        <h2>Day by day</h2>
        <DailySpendChart daily={summary.daily} currency={currency} />
      </section>

      <section className="card">
        <h2>Top merchants</h2>
        {summary.topMerchants.length === 0 ? (
          <p className="muted">No merchants yet this month.</p>
        ) : (
          <ol className="merchant-list">
            {summary.topMerchants.map((m) => (
              <li key={m.merchant}>
                <span>{m.merchant} <span className="muted small">· {m.count} {m.count === 1 ? "payment" : "payments"}</span></span>
                <strong>{formatMoney(m.spent, currency)}</strong>
              </li>
            ))}
          </ol>
        )}
      </section>

      <section className="card">
        <h2>Last 6 months</h2>
        <MonthlyChart report={monthly} />
      </section>

      <p className="muted small">Transfers such as credit card bills count as neither spending nor income.</p>
    </>
  );
}
