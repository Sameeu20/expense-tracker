import type { Metadata } from "next";
import Link from "next/link";
import { CategorySelect } from "@/components/category-select";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { formatDate, formatMoney, monthLabel, monthRange, shiftMonth, todayIn } from "@/lib/format";
import { restoreTransactionAction } from "@/lib/transaction-actions";

export const metadata: Metadata = { title: "Transactions · Expense Tracker" };

type Search = Promise<{
  month?: string;
  category?: string;
  q?: string;
  type?: string;
  page?: string;
  saved?: string;
  deleted?: string;
}>;

const SAVED_MESSAGES: Record<string, string> = {
  added: "Transaction added.",
  updated: "Transaction updated.",
  restored: "Transaction restored.",
};

export default async function TransactionsPage({ searchParams }: { searchParams: Search }) {
  const params = await searchParams;
  const { user, accessToken } = await requireUser("/transactions");
  const client = api(accessToken);

  const month = /^\d{4}-\d{2}$/.test(params.month ?? "") ? params.month! : todayIn(user.timeZone).slice(0, 7);
  const page = Math.max(Number(params.page ?? 0) || 0, 0);
  const uncategorized = params.category === "none";
  const [categories, result] = await Promise.all([
    client.categories.list(),
    client.transactions.list({
      ...monthRange(month),
      categoryId: params.category && !uncategorized ? [params.category] : undefined,
      uncategorized,
      direction: params.type === "income" ? "CREDIT" : params.type === "expense" ? "DEBIT" : undefined,
      q: params.q,
      page,
      size: 50,
    }),
  ]);

  const link = (changes: Record<string, string | number | undefined>) => {
    const next = new URLSearchParams();
    const merged = { month, category: params.category, q: params.q, type: params.type, ...changes };
    for (const [key, value] of Object.entries(merged)) if (value !== undefined && value !== "") next.set(key, String(value));
    return `/transactions?${next.toString()}`;
  };

  return (
    <>
      <div className="page-header">
        <h1>Transactions</h1>
        <Link className="button" href="/transactions/new">Add transaction</Link>
      </div>

      {params.saved && SAVED_MESSAGES[params.saved] && (
        <p className="alert alert-success" role="status">{SAVED_MESSAGES[params.saved]}</p>
      )}
      {params.deleted && (
        <form action={restoreTransactionAction} className="alert alert-success inline-form" role="status">
          Transaction deleted.
          <input type="hidden" name="id" value={params.deleted} />
          <button type="submit" className="link-button">Undo</button>
        </form>
      )}

      <nav className="month-nav" aria-label="Month">
        <Link href={link({ month: shiftMonth(month, -1), page: undefined })} aria-label="Previous month">‹</Link>
        <strong>{monthLabel(month)}</strong>
        <Link href={link({ month: shiftMonth(month, 1), page: undefined })} aria-label="Next month">›</Link>
      </nav>

      <section className="totals" aria-label="Totals">
        {(result.totals.length ? result.totals : [{ currency: user.baseCurrency, spent: "0", received: "0", count: 0 }])
          .map((t) => (
            <div key={t.currency} className="totals-row">
              <div><span className="muted">Spent</span><strong>{formatMoney(t.spent, t.currency)}</strong></div>
              <div><span className="muted">Received</span><strong>{formatMoney(t.received, t.currency)}</strong></div>
              <div><span className="muted">Transactions</span><strong>{t.count}</strong></div>
            </div>
          ))}
      </section>

      <form className="filters" method="get" action="/transactions">
        <input type="hidden" name="month" value={month} />
        <input type="search" name="q" placeholder="Search merchant or note" defaultValue={params.q ?? ""}
          aria-label="Search" />
        <select name="type" defaultValue={params.type ?? ""} aria-label="Type">
          <option value="">All types</option>
          <option value="expense">Expenses</option>
          <option value="income">Income</option>
        </select>
        <CategorySelect categories={categories} name="category" defaultValue={params.category ?? ""}
          emptyLabel="All categories" />
        <button type="submit" className="button button-secondary">Filter</button>
        {(params.q || params.type || params.category) && <Link href={`/transactions?month=${month}`}>Clear</Link>}
      </form>
      <p className="muted small">
        <Link href={link({ category: "none", page: undefined })}>Show uncategorized</Link>
      </p>

      {result.items.length === 0 ? (
        <div className="card empty">
          <p>No transactions for {monthLabel(month)} yet.</p>
          <Link className="button" href="/transactions/new">Add your first one</Link>
        </div>
      ) : (
        <ul className="txn-list">
          {result.items.map((t) => (
            <li key={t.id}>
              <Link href={`/transactions/${t.id}`} className="txn">
                <span className="txn-date">{formatDate(t.occurredOn)}</span>
                <span className="txn-main">
                  <span className="txn-merchant">{t.merchant ?? t.note ?? "No description"}</span>
                  <span className="txn-category">
                    <span className="dot" style={{ background: t.category?.colour ?? "var(--border)" }} />
                    {t.category?.name ?? "Uncategorized"}
                  </span>
                </span>
                <span className={t.direction === "CREDIT" ? "txn-amount credit" : "txn-amount"}>
                  {t.direction === "CREDIT" ? "+" : "−"}{formatMoney(t.amount, t.currency)}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}

      {result.totalPages > 1 && (
        <nav className="pager" aria-label="Pages">
          {page > 0 && <Link href={link({ page: page - 1 })}>Newer</Link>}
          <span className="muted">Page {page + 1} of {result.totalPages}</span>
          {page + 1 < result.totalPages && <Link href={link({ page: page + 1 })}>Older</Link>}
        </nav>
      )}
    </>
  );
}
