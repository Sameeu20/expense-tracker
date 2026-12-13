import type { Metadata } from "next";
import Link from "next/link";
import { TransactionForm } from "@/components/transaction-form";
import { api } from "@/lib/api";
import { requireUser } from "@/lib/current-user";
import { todayIn } from "@/lib/format";

export const metadata: Metadata = { title: "Add transaction · Expense Tracker" };

export default async function NewTransactionPage({ searchParams }: { searchParams: Promise<{ saved?: string }> }) {
  const { user, accessToken } = await requireUser("/transactions/new");
  const { saved } = await searchParams;
  const categories = await api(accessToken).categories.list();
  return (
    <>
      <p><Link href="/transactions">‹ Transactions</Link></p>
      <h1>Add transaction</h1>
      {saved && <p className="alert alert-success" role="status">Saved. Add the next one.</p>}
      <section className="card">
        <TransactionForm categories={categories} currency={user.baseCurrency} today={todayIn(user.timeZone)} />
      </section>
    </>
  );
}
