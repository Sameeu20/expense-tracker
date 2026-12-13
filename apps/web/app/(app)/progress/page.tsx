import type { Metadata } from "next";
import { StreakCard } from "@/components/streak-card";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { formatDate, formatMoney } from "@/lib/format";

export const metadata: Metadata = { title: "Progress · Expense Tracker" };

const RESULT_TEXT = { UNDER: "Under budget", OVER: "Over budget", FROZEN: "Saved by a freeze", OPEN: "Today" } as const;
const REASON_TEXT: Record<string, string> = {
  UNDER_BUDGET_DAY: "Under-budget day",
  STREAK_MILESTONE: "7-day streak",
  FIRST_BUDGET: "Set up your first budget",
};

export default async function ProgressPage() {
  const { accessToken, user } = await requireUser("/progress");
  const progress = await api(accessToken).progress();
  const currency = progress.streak.today?.currency ?? user.baseCurrency;

  return (
    <>
      <h1>Progress</h1>
      <StreakCard progress={progress} />

      <section className="card">
        <h2>Last 30 days</h2>
        {progress.days.length === 0 ? (
          <p className="muted">Your days show up here once you have an overall budget.</p>
        ) : (
          <ol className="day-grid">
            {progress.days.map((d) => (
              <li key={d.day} className={`day day-${d.result.toLowerCase()}`}
                title={`${formatDate(d.day)}: ${RESULT_TEXT[d.result]}, spent ${formatMoney(d.spent, currency)} of ${formatMoney(d.allowance, currency)}`}>
                <span className="visually-hidden">{formatDate(d.day)}: {RESULT_TEXT[d.result]}</span>
                <span aria-hidden="true">{Number(d.day.slice(8))}</span>
              </li>
            ))}
          </ol>
        )}
        <p className="muted small">
          A day counts when you spend no more than that day&apos;s allowance: what&apos;s left of your monthly budget
          spread over the days left. Changes to the last {progress.streak.graceDays} days still count. Every 7-day
          streak earns a freeze (up to {progress.streak.maxFreezes}), which protects your streak on one over-budget
          day.
        </p>
      </section>

      <section className="card">
        <h2>XP</h2>
        {progress.recentXp.length === 0 ? (
          <p className="muted">No XP yet. Set a budget and stay under it to earn some.</p>
        ) : (
          <ul className="xp-list">
            {progress.recentXp.map((x) => (
              <li key={`${x.reason}-${x.day}-${x.createdAt}`}>
                <span>{REASON_TEXT[x.reason] ?? x.reason}<span className="muted small"> · {formatDate(x.day)}</span></span>
                <strong>+{x.amount} XP</strong>
              </li>
            ))}
          </ul>
        )}
      </section>
    </>
  );
}
