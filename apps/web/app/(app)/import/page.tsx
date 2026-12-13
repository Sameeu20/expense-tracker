import type { Metadata } from "next";
import Link from "next/link";
import { UploadStatementForm } from "@/components/import-forms";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { formatDate } from "@/lib/format";

export const metadata: Metadata = { title: "Import statement · Expense Tracker" };

const STATUS_LABELS = { PENDING: "Waiting for review", CONFIRMED: "Imported", DISCARDED: "Discarded" } as const;

export default async function ImportPage({ searchParams }: { searchParams: Promise<{ discarded?: string }> }) {
  const params = await searchParams;
  const { accessToken } = await requireUser("/import");
  const recent = await api(accessToken).imports.list();

  return (
    <>
      <div className="page-header">
        <h1>Import a statement</h1>
      </div>
      {params.discarded && <p className="alert alert-success" role="status">Import discarded. Nothing was added.</p>}
      <section className="card">
        <p className="lead">
          Upload a PDF bank statement. We read every transaction, check the totals against your balance and suggest
          categories. You review everything before anything is added.
        </p>
        <UploadStatementForm />
        <p className="muted small">
          Your PDF is read in memory and never saved. Only the rows you confirm are kept, as transactions.
        </p>
      </section>

      {recent.length > 0 && (
        <section className="card">
          <h2>Recent imports</h2>
          <ul className="txn-list compact">
            {recent.map((i) => (
              <li key={i.id}>
                <Link className="txn import-item" href={`/import/${i.id}`}>
                  <span className="txn-main">
                    <span className="txn-merchant">{[i.bank ?? "Statement", i.accountMasked].filter(Boolean).join(" · ")}</span>
                    <span className="muted small">
                      {i.periodFrom && i.periodTo ? `${formatDate(i.periodFrom)} to ${formatDate(i.periodTo)}` : i.fileName}
                    </span>
                  </span>
                  <span className={`badge ${i.status === "PENDING" ? "status-near_limit" : "status-on_track"}`}>
                    {i.status === "CONFIRMED" ? `${i.importedCount} imported` : STATUS_LABELS[i.status]}
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
  );
}
