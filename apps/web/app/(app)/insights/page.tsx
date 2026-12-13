import type { Insights } from "@expense-tracker/api-client";
import { ApiError } from "@expense-tracker/api-client";
import type { Metadata } from "next";
import Link from "next/link";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { formatDate, formatMoney } from "@/lib/format";

export const metadata: Metadata = { title: "Insights · Expense Tracker" };

const RANGES = [1, 3, 6, 12];
const CADENCE = { weekly: "Every week", monthly: "Every month", quarterly: "Every 3 months", yearly: "Every year" } as const;
const KIND_LABEL = { warning: "Heads up", saving_tip: "Save money", habit: "Habit", positive: "Nice" } as const;

export default async function InsightsPage({ searchParams }: { searchParams: Promise<{ months?: string }> }) {
  const params = await searchParams;
  const months = RANGES.includes(Number(params.months)) ? Number(params.months) : 3;
  const { accessToken } = await requireUser("/insights");

  let data: Insights;
  try {
    data = await api(accessToken).insights(months);
  } catch (error) {
    if (error instanceof ApiError && error.code === "INTEL_UNAVAILABLE") {
      return (
        <>
          <div className="page-header"><h1>Insights</h1></div>
          <p className="card empty">{error.message}</p>
        </>
      );
    }
    throw error;
  }

  const money = (minor: number) => formatMoney(minor / 100, data.currency);
  const subscriptions = data.recurring.filter((r) => r.likely_subscription);
  const subscriptionCost = subscriptions.reduce((sum, r) => sum + r.monthly_cost_minor, 0);

  return (
    <>
      <div className="page-header">
        <div>
          <span className="eyebrow">Spending patterns</span>
          <h1>Insights</h1>
          {data.period_from && data.period_to && (
            <p className="muted">{formatDate(data.period_from)} to {formatDate(data.period_to)}</p>
          )}
        </div>
        <nav className="segmented" aria-label="Period">
          {RANGES.map((m) => (
            <Link key={m} href={`/insights?months=${m}`} className={m === months ? "active" : undefined}
              aria-current={m === months ? "page" : undefined}>
              {m === 12 ? "1 year" : `${m} mo`}
            </Link>
          ))}
        </nav>
      </div>

      {data.total_spent_minor === 0 && data.total_received_minor === 0 ? (
        <section className="card empty">
          <p>No transactions in this period yet.</p>
          <Link className="button" href="/import">Import a statement</Link>
        </section>
      ) : (
        <>
          <section className="card">
            <dl className="import-figures">
              <div><dt>Spent</dt><dd className="stat-value">{money(data.total_spent_minor)}</dd></div>
              <div><dt>Received</dt><dd className="stat-value success-text">{money(data.total_received_minor)}</dd></div>
              <div><dt>Per day, on average</dt><dd className="stat-value">{money(data.average_daily_spend_minor)}</dd></div>
              <div>
                <dt>Weekend share</dt>
                <dd className="stat-value">{data.weekend_share === null ? "–" : `${Math.round(data.weekend_share * 100)}%`}</dd>
              </div>
            </dl>
            {data.busiest_weekday && <p className="muted small">{data.busiest_weekday} is your most expensive day of the week.</p>}
          </section>

          {data.insights.length > 0 && (
            <ul className="insight-list">
              {data.insights.map((i) => (
                <li key={i.title} className={`card insight insight-${i.kind}`}>
                  <span className="eyebrow">{KIND_LABEL[i.kind]}</span>
                  <h2>{i.title}</h2>
                  <p>{i.detail}</p>
                </li>
              ))}
            </ul>
          )}

          <div className="dashboard-grid">
            <section className="card">
              <h2>Recurring payments</h2>
              {data.recurring.length === 0 ? (
                <p className="muted">Nothing repeats yet. Recurring payments show up once they&apos;ve happened a few times.</p>
              ) : (
                <>
                  {subscriptions.length > 0 && (
                    <p className="muted small">Subscriptions cost you about {money(subscriptionCost)} a month.</p>
                  )}
                  <ul className="txn-list compact">
                    {data.recurring.map((r) => (
                      <li key={r.merchant} className="txn">
                        <span className="txn-main">
                          <span className="txn-merchant">
                            {r.merchant} {r.likely_subscription && <span className="chip">Subscription</span>}
                          </span>
                          <span className="muted small">
                            {CADENCE[r.cadence]} · next around {formatDate(r.next_expected)}
                          </span>
                        </span>
                        <span className="txn-amount">{money(r.typical_amount_minor)}</span>
                      </li>
                    ))}
                  </ul>
                </>
              )}
            </section>

            <section className="card">
              <h2>Where it goes</h2>
              <ul className="txn-list compact">
                {data.categories.slice(0, 8).map((c) => (
                  <li key={c.category} className="txn">
                    <span className="txn-main">
                      <span className="txn-merchant">{c.category}</span>
                      <span className="muted small">{Math.round(c.share * 100)}% of spending</span>
                    </span>
                    <span className="txn-amount">{money(c.total_minor)}</span>
                  </li>
                ))}
              </ul>
            </section>

            <section className="card">
              <h2>Top merchants</h2>
              <ul className="txn-list compact">
                {data.top_merchants.slice(0, 8).map((m) => (
                  <li key={m.merchant} className="txn">
                    <span className="txn-main">
                      <span className="txn-merchant">{m.merchant}</span>
                      <span className="muted small">{m.count} payment{m.count === 1 ? "" : "s"}</span>
                    </span>
                    <span className="txn-amount">{money(m.total_minor)}</span>
                  </li>
                ))}
              </ul>
            </section>

            <section className="card">
              <h2>Biggest expenses</h2>
              <ul className="txn-list compact">
                {data.largest_expenses.map((t, i) => (
                  <li key={`${t.occurred_on}-${i}`} className="txn">
                    <span className="txn-main">
                      <span className="txn-merchant">{t.merchant ?? "Unknown"}</span>
                      <span className="muted small">
                        {formatDate(t.occurred_on)}
                        {data.spike_days.includes(t.occurred_on) ? " · unusually expensive day" : ""}
                      </span>
                    </span>
                    <span className="txn-amount">{money(t.amount_minor)}</span>
                  </li>
                ))}
              </ul>
            </section>
          </div>
        </>
      )}
    </>
  );
}
