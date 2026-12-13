import type { Progress } from "@expense-tracker/api-client";
import Link from "next/link";
import { formatMoney } from "@/lib/format";

/** Streak, today's allowance and level, for the dashboard and the progress page. */
export function StreakCard({ progress, showLink }: { progress: Progress; showLink?: boolean }) {
  const { streak, xp } = progress;
  const levelSpan = Math.max(xp.nextLevelXp - xp.levelStartXp, 1);
  const levelPercent = Math.min(((xp.total - xp.levelStartXp) / levelSpan) * 100, 100);
  const lit = streak.current > 0;
  return (
    <section className={lit ? "card streak-card lit" : "card streak-card"} aria-label="Streak and level">
      <div className="streak-grid">
        <div className="streak-main">
          <span className="eyebrow">Under-budget streak</span>
          <div className="streak-figure">
            <span className="streak-flame" aria-hidden="true">{lit ? "🔥" : "🌱"}</span>
            <span className="streak-number">{streak.current}</span>
            <span className="streak-unit">day{streak.current === 1 ? "" : "s"}</span>
          </div>
          <div className="chip-row">
            <span className="chip">🏆 best {streak.best}</span>
            <span className="chip" title="A freeze protects your streak on one over-budget day">
              🧊 {streak.freezes}/{streak.maxFreezes} freezes
            </span>
          </div>
        </div>
        <div className="level-box">
          <span className="eyebrow">Level {xp.level}</span>
          <strong className="level-name">{xp.levelName}</strong>
          <div className="level-bar" role="progressbar" aria-valuemin={0} aria-valuemax={100}
            aria-valuenow={Math.round(levelPercent)} aria-label="Progress to next level">
            <div style={{ width: `${levelPercent}%` }} />
          </div>
          <span className="muted small">{xp.total} / {xp.nextLevelXp} XP</span>
        </div>
      </div>
      {streak.today ? (
        <p className={streak.today.onTrack ? "today-pill on-track" : "today-pill over"}>
          {streak.today.onTrack
            ? <>Today: {formatMoney(streak.today.spent, streak.today.currency)} of {formatMoney(streak.today.allowance, streak.today.currency)}. <strong>{formatMoney(streak.today.left, streak.today.currency)} left</strong> to keep your streak.</>
            : <>Today: {formatMoney(streak.today.spent, streak.today.currency)}, over today&apos;s {formatMoney(streak.today.allowance, streak.today.currency)} allowance. {streak.freezes > 0 ? "A freeze will protect your streak." : "Tomorrow is a fresh start."}</>}
        </p>
      ) : (
        <p className="muted">
          <Link href="/budgets">Set an overall monthly budget</Link> to start your under-budget streak.
        </p>
      )}
      {showLink && <p className="small"><Link href="/progress" className="arrow-link">See your progress</Link></p>}
    </section>
  );
}
