import type { Progress } from "@expense-tracker/api-client";
import Link from "next/link";
import { formatMoney } from "@/lib/format";

/** Streak, today's allowance and level, for the dashboard and the progress page. */
export function StreakCard({ progress, showLink }: { progress: Progress; showLink?: boolean }) {
  const { streak, xp } = progress;
  const levelSpan = Math.max(xp.nextLevelXp - xp.levelStartXp, 1);
  const levelPercent = Math.min(((xp.total - xp.levelStartXp) / levelSpan) * 100, 100);
  return (
    <section className="card streak-card">
      <div className="streak-grid">
        <div className="streak-main">
          <span className="streak-number">{streak.current}</span>
          <span>
            day{streak.current === 1 ? "" : "s"} under budget
            <span className="muted small"> · best {streak.best}</span>
          </span>
          <span className="muted small">
            Streak freezes: {streak.freezes} of {streak.maxFreezes}
          </span>
        </div>
        <div>
          <div className="muted small">Level {xp.level}</div>
          <strong>{xp.levelName}</strong>
          <div className="level-bar" role="progressbar" aria-valuemin={0} aria-valuemax={100}
            aria-valuenow={Math.round(levelPercent)} aria-label="Progress to next level">
            <div style={{ width: `${levelPercent}%` }} />
          </div>
          <div className="muted small">{xp.total} / {xp.nextLevelXp} XP</div>
        </div>
      </div>
      {streak.today ? (
        <p className={streak.today.onTrack ? "status-on_track" : "status-over"}>
          {streak.today.onTrack
            ? <>Today: {formatMoney(streak.today.spent, streak.today.currency)} of {formatMoney(streak.today.allowance, streak.today.currency)}. {formatMoney(streak.today.left, streak.today.currency)} left to keep your streak.</>
            : <>Today: {formatMoney(streak.today.spent, streak.today.currency)}, over today&apos;s {formatMoney(streak.today.allowance, streak.today.currency)} allowance. {streak.freezes > 0 ? "A freeze will protect your streak." : "Tomorrow is a fresh start."}</>}
        </p>
      ) : (
        <p className="muted">
          <Link href="/budgets">Set an overall monthly budget</Link> to start your under-budget streak.
        </p>
      )}
      {showLink && <p className="small"><Link href="/progress">See your progress</Link></p>}
    </section>
  );
}
