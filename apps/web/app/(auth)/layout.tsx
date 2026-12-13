import Link from "next/link";
import type { ReactNode } from "react";

export default function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <main className="auth-shell">
      <section className="auth-hero">
        <Link href="/" className="brand">
          <span className="brand-mark" aria-hidden="true">₹</span>
          <span>Expense Tracker</span>
        </Link>
        <p className="auth-tagline">
          spend less.<br />
          <span className="gradient-text">flex more.</span>
        </p>
        <div className="auth-chips">
          <span className="chip"><span aria-hidden="true">🔥 </span>under-budget streaks</span>
          <span className="chip"><span aria-hidden="true">⚡ </span>XP &amp; levels</span>
          <span className="chip"><span aria-hidden="true">📊 </span>where it all went</span>
        </div>
      </section>
      <div className="auth-card">{children}</div>
    </main>
  );
}
