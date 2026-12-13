import { ApiError } from "@expense-tracker/api-client";
import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { TransactionForm } from "@/components/transaction-form";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { todayIn } from "@/lib/format";
import { deleteTransactionAction } from "@/lib/transaction-actions";

export const metadata: Metadata = { title: "Edit transaction · Expense Tracker" };

export default async function EditTransactionPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  const { user, accessToken } = await requireUser(`/transactions/${id}`);
  const client = api(accessToken);
  const [categories, transaction] = await Promise.all([
    client.categories.list(),
    client.transactions.get(id).catch((error) => {
      if (error instanceof ApiError && (error.status === 404 || error.status === 400)) return null;
      throw error;
    }),
  ]);
  if (!transaction) notFound();

  return (
    <>
      <p><Link href="/transactions">‹ Transactions</Link></p>
      <h1>Edit transaction</h1>
      <section className="card">
        <TransactionForm categories={categories} currency={user.baseCurrency} today={todayIn(user.timeZone)}
          transaction={transaction} />
      </section>
      <form action={deleteTransactionAction} className="danger-zone">
        <input type="hidden" name="id" value={transaction.id} />
        <button type="submit" className="button button-danger">Delete transaction</button>
      </form>
    </>
  );
}
