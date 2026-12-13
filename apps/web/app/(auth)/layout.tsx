import Link from "next/link";
import type { ReactNode } from "react";

export default function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <main className="auth-shell">
      <Link href="/" className="brand">Expense Tracker</Link>
      <div className="card auth-card">{children}</div>
    </main>
  );
}
