import type { BudgetOverview, BudgetProgress } from "@expense-tracker/api-client";
import type { Metadata } from "next";
import Link from "next/link";
import { BudgetBar } from "@/components/budget-bar";
import { AddBudgetForm, BudgetControls } from "@/components/budget-forms";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { formatDate, formatMoney } from "@/lib/format";

export const metadata: Metadata = { title: "Budgets · Expense Tracker" };

const STATUS_TEXT = { ON_TRACK: "On track", NEAR_LIMIT: "Near the limit", OVER: "Over budget" } as const;

export default async function BudgetsPage({ searchParams }: { searchParams: Promise<{ date?: string }> }) {
  const { date } = await searchParams;
  const valid = date && /^\d{4}-\d{2}-\d{2}$/.test(date) ? date : undefined;
  const { accessToken } = await requireUser(valid ? `/budgets?date=${valid}` : "/budgets");
  const client = api(accessToken);
  const [overview, categories] = await Promise.all([client.budgets.overview(valid), client.categories.list()]);
  const { period, currency } = overview;

  return (
    <>
      <h1>Budgets</h1>

      <div className="month-nav">
        <Link href={`/budgets?date=${period.previousStart}`} aria-label="Previous month">‹</Link>
        <strong>{formatDate(period.start)} to {formatDate(period.end)}</strong>
        <Link href={`/budgets?date=${period.nextStart}`} aria-label="Next month">›</Link>
        {!period.current && <Link href="/budgets" className="small">This month</Link>}
      </div>

      {overview.overall ? (
        <BudgetCard budget={overview.overall} title="All spending" overview={overview} />
      ) : (
        <section className="card">
          <h2>All spending</h2>
          <p className="muted">
            No overall budget yet. Spent so far: <strong>{formatMoney(overview.totalSpent, currency)}</strong>. Set a
            monthly limit below to get a daily allowance and alerts.
          </p>
        </section>
      )}

      {overview.categories.length > 0 && (
        <section className="card">
          <h2>By category</h2>
          <ul className="budget-list">
            {overview.categories.map((budget) => (
              <li key={budget.id}>
                <BudgetRow budget={budget} overview={overview} />
              </li>
            ))}
          </ul>
          {overview.unbudgetedSpentMinor > 0 && (
            <p className="muted small">
              {formatMoney(overview.unbudgetedSpent, currency)} spent in categories without a budget.
            </p>
          )}
        </section>
      )}

      <section className="card">
        <h2>Add a budget</h2>
        <AddBudgetForm
          categories={categories}
          hasOverall={overview.overall !== null}
          budgetedIds={overview.categories.map((b) => b.category?.id ?? "")}
          currency={currency}
        />
      </section>
    </>
  );
}

function BudgetCard({ budget, title, overview }: { budget: BudgetProgress; title: string; overview: BudgetOverview }) {
  const { period } = overview;
  return (
    <section className="card">
      <div className="budget-head">
        <h2>{title}</h2>
        <span className={`badge status-${budget.status.toLowerCase()}`}>{STATUS_TEXT[budget.status]}</span>
      </div>
      <p className="budget-figures">
        <strong>{formatMoney(budget.spent, budget.currency)}</strong>
        <span className="muted"> of {formatMoney(budget.amount, budget.currency)} · {budget.percentUsed}%</span>
      </p>
      <BudgetBar budget={budget} showPace={period.current} />
      <div className="totals-row">
        <div>
          <span className="muted">{budget.remainingMinor < 0 ? "Over by" : "Left"}</span>
          <strong>{formatMoney(budget.remaining.replace("-", ""), budget.currency)}</strong>
        </div>
        {period.daysLeft > 0 && (
          <div>
            <span className="muted">You can spend</span>
            <strong>{formatMoney(budget.dailyAllowance, budget.currency)} a day</strong>
          </div>
        )}
        <div>
          <span className="muted">Days left</span>
          <strong>{period.daysLeft}</strong>
        </div>
      </div>
      <BudgetControls budget={budget} />
    </section>
  );
}

function BudgetRow({ budget, overview }: { budget: BudgetProgress; overview: BudgetOverview }) {
  const category = budget.category;
  return (
    <div className="budget-row">
      <div className="budget-line">
        <span className="category-name">
          <span className="dot" style={{ background: category?.colour ?? "var(--muted)" }} />
          {category?.name ?? "Unknown category"}
          {category?.archived && <span className="muted small"> (archived)</span>}
        </span>
        <span>
          <strong>{formatMoney(budget.spent, budget.currency)}</strong>
          <span className="muted"> / {formatMoney(budget.amount, budget.currency)}</span>
        </span>
      </div>
      <BudgetBar budget={budget} showPace={overview.period.current} />
      <div className="budget-line small">
        <span className={`status-text status-${budget.status.toLowerCase()}`}>
          {budget.remainingMinor < 0
            ? `${formatMoney(budget.remaining.replace("-", ""), budget.currency)} over`
            : `${formatMoney(budget.remaining, budget.currency)} left`}
          {overview.period.daysLeft > 0 && budget.remainingMinor > 0 &&
            ` · ${formatMoney(budget.dailyAllowance, budget.currency)} a day`}
        </span>
        <BudgetControls budget={budget} />
      </div>
    </div>
  );
}
