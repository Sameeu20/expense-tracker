import Link from "next/link";
import type { ReactNode } from "react";
import { logoutAction } from "@/lib/actions";

export default function AppLayout({ children }: { children: ReactNode }) {
  return (
    <>
      <header className="topbar">
        <Link href="/" className="brand">Expense Tracker</Link>
        <nav>
          <Link href="/">Dashboard</Link>
          <Link href="/transactions">Transactions</Link>
          <Link href="/categories">Categories</Link>
          <Link href="/settings">Settings</Link>
          <form action={logoutAction}>
            <button type="submit" className="link-button">Sign out</button>
          </form>
        </nav>
      </header>
      <main className="container">{children}</main>
    </>
  );
}
