import Link from "next/link";
import type { ReactNode } from "react";
import { AppNav } from "@/components/app-nav";
import { Icon } from "@/components/icons";
import { logoutAction } from "@/lib/actions";
import { api } from "@/lib/api";
import { readSession } from "@/lib/session";

/** Unread alert count for the nav; never breaks the page if it can't be loaded. */
async function unreadCount() {
  try {
    const { accessToken } = await readSession();
    return accessToken ? (await api(accessToken).notifications.unreadCount()).count : 0;
  } catch {
    return 0;
  }
}

export default async function AppLayout({ children }: { children: ReactNode }) {
  const unread = await unreadCount();
  return (
    <div className="app-shell">
      <aside className="sidebar">
        <Link href="/" className="brand">
          <span className="brand-mark" aria-hidden="true">₹</span>
          <span>Expense Tracker</span>
        </Link>
        <Link href="/transactions/new" className="button sidebar-cta">
          <Icon name="plus" /> Add expense
        </Link>
        <AppNav unread={unread} />
        <form action={logoutAction} className="sidebar-foot">
          <button type="submit" className="nav-link">
            <Icon name="logout" /> <span>Sign out</span>
          </button>
        </form>
      </aside>
      <main className="container">{children}</main>
      <Link href="/transactions/new" className="fab" aria-label="Add expense">
        <Icon name="plus" width={26} height={26} />
      </Link>
    </div>
  );
}
