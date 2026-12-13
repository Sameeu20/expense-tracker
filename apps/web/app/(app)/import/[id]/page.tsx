import type { Category, ImportRow } from "@expense-tracker/api-client";
import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { ApiError } from "@expense-tracker/api-client";
import { CategorySelect } from "@/components/category-select";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { formatDate, formatMoney, PAYMENT_METHODS } from "@/lib/format";
import { confirmImportAction, discardImportAction } from "@/lib/import-actions";

export const metadata: Metadata = { title: "Review import · Expense Tracker" };

type Params = Promise<{ id: string }>;
type Search = Promise<{ imported?: string; skipped?: string }>;

export default async function ReviewImportPage({ params, searchParams }: { params: Params; searchParams: Search }) {
  const { id } = await params;
  const query = await searchParams;
  const { accessToken } = await requireUser(`/import/${id}`);
  const client = api(accessToken);
  const [statement, categories] = await Promise.all([
    client.imports.get(id).catch((error) => {
      if (error instanceof ApiError && error.status === 404) notFound();
      throw error;
    }),
    client.categories.list(),
  ]);
  const money = (amount: string | null) => (amount === null ? "–" : formatMoney(amount, statement.currency));
  const title = [statement.bank ?? "Statement", statement.accountMasked].filter(Boolean).join(" · ");
  const period = statement.periodFrom && statement.periodTo
    ? `${formatDate(statement.periodFrom)} to ${formatDate(statement.periodTo)}` : null;

  if (statement.status !== "PENDING") {
    return (
      <>
        <div className="page-header"><h1>{title}</h1></div>
        {query.imported !== undefined && (
          <p className="alert alert-success" role="status">
            Added {query.imported} transaction{query.imported === "1" ? "" : "s"}
            {query.skipped && query.skipped !== "0" ? `, skipped ${query.skipped}` : ""}. Your budgets and streak are up to date.
          </p>
        )}
        <section className="card">
          <p>
            {statement.status === "CONFIRMED"
              ? `${statement.importedCount} transactions were imported from this statement${period ? ` (${period})` : ""}.`
              : "This import was discarded, so nothing was added."}
          </p>
          <div className="actions">
            <Link className="button" href="/transactions">See transactions</Link>
            <Link className="button button-secondary" href="/insights">See insights</Link>
            <Link className="arrow-link" href="/import">Import another</Link>
          </div>
        </section>
      </>
    );
  }

  const { counts } = statement;
  return (
    <>
      <div className="page-header">
        <div>
          <span className="eyebrow">Review before importing</span>
          <h1>{title}</h1>
          {period && <p className="muted">{period}</p>}
        </div>
      </div>

      <section className="card import-summary">
        <div className="chip-row">
          {statement.reconciled === true && <span className="chip check-ok">✓ Totals match the closing balance</span>}
          {statement.reconciled === false && <span className="chip check-warn">! Totals don&apos;t match the closing balance</span>}
          <span className="chip">{counts.rows} rows</span>
          {counts.duplicates > 0 && <span className="chip">{counts.duplicates} already added</span>}
          {counts.needsReview > 0 && <span className="chip check-warn">{counts.needsReview} to check</span>}
        </div>
        <dl className="import-figures">
          <div><dt>Opening balance</dt><dd className="stat-value">{money(statement.openingBalance)}</dd></div>
          <div><dt>Money in</dt><dd className="stat-value success-text">{money(statement.totalCredits)}</dd></div>
          <div><dt>Money out</dt><dd className="stat-value">{money(statement.totalDebits)}</dd></div>
          <div><dt>Closing balance</dt><dd className="stat-value">{money(statement.closingBalance)}</dd></div>
        </dl>
        {statement.warnings.map((w) => <p key={w} className="alert alert-error">{w}</p>)}
      </section>

      <form action={confirmImportAction} className="card">
        <input type="hidden" name="importId" value={statement.id} />
        <p className="muted small">
          Untick anything you don&apos;t want. Rows that match a transaction you already have start unticked.
          Fix a category or merchant here and it&apos;s saved with the transaction.
        </p>
        <ul className="import-rows">
          {statement.rows.map((row) => <ReviewRow key={row.id} row={row} categories={categories} currency={statement.currency} />)}
        </ul>
        <div className="actions">
          <button type="submit" className="button">Import ticked rows</button>
          <button type="submit" formAction={discardImportAction} className="button button-secondary">Discard</button>
        </div>
      </form>
    </>
  );
}

function ReviewRow({ row, categories, currency }: { row: ImportRow; categories: Category[]; currency: string }) {
  const debit = row.direction === "DEBIT";
  const method = PAYMENT_METHODS.find((m) => m.value === row.paymentMethod)?.label ?? row.paymentMethod;
  const flagged = row.confidence < 0.9 || row.issues.length > 0;
  return (
    <li className={`import-row${row.included ? "" : " unticked"}${flagged ? " flagged" : ""}`}>
      <input type="hidden" name="row" value={row.id} />
      <label className="import-tick">
        <input type="checkbox" name="include" value={row.id} defaultChecked={row.included} />
        <span className="visually-hidden">Import {row.merchant ?? row.description}</span>
      </label>
      <div className="import-main">
        <div className="import-top">
          <span className="txn-date">{formatDate(row.occurredOn)}</span>
          <span className={debit ? "txn-amount" : "txn-amount success-text"}>
            {debit ? "−" : "+"}{formatMoney(row.amount, currency)}
          </span>
        </div>
        <p className="import-desc" title={row.description}>{row.description}</p>
        <div className="import-edit">
          <label>
            <span className="visually-hidden">Merchant</span>
            <input name={`merchant-${row.id}`} defaultValue={row.merchant ?? ""} placeholder="Merchant" maxLength={120} />
          </label>
          <label>
            <span className="visually-hidden">Category</span>
            <CategorySelect categories={categories} name={`category-${row.id}`} id={`category-${row.id}`}
              defaultValue={row.category?.id ?? ""} emptyLabel="No category"
              kinds={debit ? ["EXPENSE", "TRANSFER"] : ["INCOME", "TRANSFER"]} />
          </label>
          <span className="chip">{method}</span>
          {row.duplicate && <span className="chip">Already added</span>}
        </div>
        {row.issues.map((issue) => <p key={issue} className="field-error">{issue}</p>)}
      </div>
    </li>
  );
}
