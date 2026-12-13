"use server";

import type { Direction, PaymentMethod, TransactionRequest } from "@expense-tracker/api-client";
import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";
import { asUser } from "./authed";
import { field, toFormState, type FormState } from "./form";

function toRequest(formData: FormData): TransactionRequest {
  const categoryId = field(formData, "categoryId");
  return {
    direction: (field(formData, "direction") || "DEBIT") as Direction,
    amount: field(formData, "amount").replace(/,/g, "").trim(),
    currency: field(formData, "currency") || undefined,
    occurredOn: field(formData, "occurredOn"),
    merchant: field(formData, "merchant") || undefined,
    note: field(formData, "note") || undefined,
    categoryId: categoryId || undefined,
    paymentMethod: (field(formData, "paymentMethod") || "OTHER") as PaymentMethod,
  };
}

export async function saveTransactionAction(_: FormState, formData: FormData): Promise<FormState> {
  const id = field(formData, "id");
  const returnTo = id ? `/transactions/${id}` : "/transactions/new";
  try {
    await asUser(returnTo, (client) =>
      id ? client.transactions.update(id, toRequest(formData)) : client.transactions.create(toRequest(formData)),
    );
  } catch (error) {
    return toFormState(error);
  }
  revalidatePath("/transactions");
  if (field(formData, "addAnother") === "1") {
    redirect("/transactions/new?saved=1");
  }
  redirect(`/transactions?saved=${id ? "updated" : "added"}`);
}

export async function deleteTransactionAction(formData: FormData) {
  const id = field(formData, "id");
  await asUser("/transactions", (client) => client.transactions.delete(id));
  revalidatePath("/transactions");
  redirect(`/transactions?deleted=${id}`);
}

export async function restoreTransactionAction(formData: FormData) {
  const id = field(formData, "id");
  await asUser("/transactions", (client) => client.transactions.restore(id));
  revalidatePath("/transactions");
  redirect("/transactions?saved=restored");
}
