import type { Metadata } from "next";
import Link from "next/link";
import { UploadStatementForm } from "@/components/import-forms";
import { TransactionForm } from "@/components/transaction-form";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { todayIn } from "@/lib/format";

export const metadata: Metadata = { title: "Add transaction · Expense Tracker" };

type Mode = "manual" | "pdf";

const MODES: { mode: Mode; label: string; href: string }[] = [
  { mode: "manual", label: "Enter manually", href: "/transactions/new" },
  { mode: "pdf", label: "Import from PDF", href: "/transactions/new?via=pdf" },
];

export default async function NewTransactionPage({
  searchParams,
}: {
  searchParams: Promise<{ saved?: string; via?: string }>;
}) {
  const { saved, via } = await searchParams;
  const mode: Mode = via === "pdf" ? "pdf" : "manual";
  const { user, accessToken } = await requireUser(mode === "pdf" ? "/transactions/new?via=pdf" : "/transactions/new");
  const categories = mode === "manual" ? await api(accessToken).categories.list() : [];

  return (
    <>
      <p><Link href="/transactions">‹ Transactions</Link></p>
      <div className="page-header">
        <h1>Add transaction</h1>
        <nav className="segmented" aria-label="How to add">
          {MODES.map((m) => (
            <Link key={m.mode} href={m.href} className={m.mode === mode ? "active" : undefined}
              aria-current={m.mode === mode ? "page" : undefined} replace scroll={false}>
              {m.label}
            </Link>
          ))}
        </nav>
      </div>
      {saved && mode === "manual" && <p className="alert alert-success" role="status">Saved. Add the next one.</p>}
      {mode === "manual" ? (
        <section className="card">
          <TransactionForm categories={categories} currency={user.baseCurrency} today={todayIn(user.timeZone)} />
        </section>
      ) : (
        <section className="card">
          <p className="lead">
            Upload a PDF bank statement and we&apos;ll pull in every transaction from it. You review the rows and pick
            categories before anything is added.
          </p>
          <UploadStatementForm />
          <p className="muted small">
            Your PDF is read in memory and never saved. Past imports are on the <Link href="/import">Import</Link> page.
          </p>
        </section>
      )}
    </>
  );
}
