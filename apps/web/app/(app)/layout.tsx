import Link from "next/link";
import type { ReactNode } from "react";
import { logoutAction } from "@/lib/actions";
import { api } from "@/lib/api";
import { readSession } from "@/lib/session";

/** "Alerts" with the unread count; never breaks the page if the count can't be loaded. */
async function AlertsLink() {
  let count = 0;
  try {
    const { accessToken } = await readSession();
    if (accessToken) count = (await api(accessToken).notifications.unreadCount()).count;
  } catch {
    count = 0;
  }
  return (
    <Link href="/notifications" aria-label={count ? `Alerts, ${count} unread` : "Alerts"}>
      Alerts{count > 0 && <span className="count-badge">{count > 99 ? "99+" : count}</span>}
    </Link>
  );
}

export default function AppLayout({ children }: { children: ReactNode }) {
  return (
    <>
      <header className="topbar">
        <Link href="/" className="brand">Expense Tracker</Link>
        <nav>
          <Link href="/">Dashboard</Link>
          <Link href="/transactions">Transactions</Link>
          <Link href="/budgets">Budgets</Link>
          <Link href="/progress">Progress</Link>
          <Link href="/reports">Reports</Link>
          <Link href="/categories">Categories</Link>
          <AlertsLink />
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
