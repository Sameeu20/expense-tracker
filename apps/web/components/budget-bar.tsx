import type { BudgetProgress } from "@expense-tracker/api-client";

/** Spent so far against the limit, with a tick where spending "should" be if spread evenly through the month. */
export function BudgetBar({ budget, showPace }: { budget: BudgetProgress; showPace: boolean }) {
  const filled = Math.min(budget.percentUsed, 100);
  const pace = Math.min((Number(budget.expectedByToday) / Number(budget.amount)) * 100, 100);
  return (
    <div
      className={`budget-bar status-${budget.status.toLowerCase()}`}
      role="progressbar"
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={filled}
      aria-label={`${budget.percentUsed}% used`}
    >
      <div className="budget-bar-fill" style={{ width: `${filled}%` }} />
      {showPace && <div className="budget-bar-pace" style={{ left: `${pace}%` }} title="Even pace for today" />}
    </div>
  );
}
