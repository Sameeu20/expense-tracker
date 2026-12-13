import type { Metadata } from "next";
import { api } from "@/lib/api";
import { markAllReadAction, openNotificationAction } from "@/lib/budget-actions";
import { requireUser } from "@/lib/current-user";

export const metadata: Metadata = { title: "Alerts · Expense Tracker" };


export default async function NotificationsPage() {
  const { accessToken, user } = await requireUser("/notifications");
  const notifications = await api(accessToken).notifications.list();
  const unread = notifications.some((n) => !n.read);
  const format = new Intl.DateTimeFormat("en-IN", { dateStyle: "medium", timeStyle: "short", timeZone: user.timeZone });

  return (
    <>
      <div className="page-header">
        <h1>Alerts</h1>
        {unread && (
          <form action={markAllReadAction}>
            <button type="submit" className="button button-secondary">Mark all as read</button>
          </form>
        )}
      </div>
      {notifications.length === 0 ? (
        <p className="card empty">No alerts yet. You&apos;ll see one here when spending reaches a budget alert.</p>
      ) : (
        <ul className="card notification-list">
          {notifications.map((n) => (
            <li key={n.id} className={n.read ? "read" : "unread"}>
              <form action={openNotificationAction}>
                <input type="hidden" name="id" value={n.id} />
                <input type="hidden" name="link" value={n.link ?? "/notifications"} />
                <button type="submit" className="notification">
                  <span className="notification-title">{n.title}</span>
                  {n.body && <span className="notification-body">{n.body}</span>}
                  <span className="muted small">{format.format(new Date(n.createdAt))}</span>
                </button>
              </form>
            </li>
          ))}
        </ul>
      )}
    </>
  );
}
