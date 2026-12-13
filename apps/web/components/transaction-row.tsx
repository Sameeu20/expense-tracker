import type { Transaction } from "@expense-tracker/api-client";
import Link from "next/link";
import { formatDate, formatMoney } from "@/lib/format";

export function TransactionRow({ t }: { t: Transaction }) {
  return (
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
  );
}
