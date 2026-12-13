"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Icon, type IconName } from "./icons";

const LINKS: { href: string; label: string; icon: IconName }[] = [
  { href: "/", label: "Home", icon: "home" },
  { href: "/transactions", label: "Transactions", icon: "list" },
  { href: "/budgets", label: "Budgets", icon: "wallet" },
  { href: "/progress", label: "Streak", icon: "flame" },
  { href: "/reports", label: "Reports", icon: "chart" },
  { href: "/insights", label: "Insights", icon: "spark" },
  { href: "/import", label: "Import", icon: "upload" },
  { href: "/categories", label: "Categories", icon: "tag" },
  { href: "/notifications", label: "Alerts", icon: "bell" },
  { href: "/settings", label: "Settings", icon: "settings" },
];

function isActive(pathname: string, href: string) {
  return href === "/" ? pathname === "/" : pathname === href || pathname.startsWith(`${href}/`);
}

/** Sidebar on wide screens, a scrolling tab bar on phones. */
export function AppNav({ unread }: { unread: number }) {
  const pathname = usePathname();
  return (
    <nav className="app-nav" aria-label="Main">
      {LINKS.map(({ href, label, icon }) => {
        const active = isActive(pathname, href);
        const badge = href === "/notifications" && unread > 0 ? (unread > 99 ? "99+" : String(unread)) : null;
        return (
          <Link key={href} href={href} className={active ? "nav-link active" : "nav-link"}
            aria-current={active ? "page" : undefined}
            aria-label={badge ? `${label}, ${unread} unread` : undefined}>
            <Icon name={icon} />
            <span>{label}</span>
            {badge && <span className="count-badge">{badge}</span>}
          </Link>
        );
      })}
    </nav>
  );
}
