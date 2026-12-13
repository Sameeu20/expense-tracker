"use client";

import type { Category, Direction, Transaction } from "@expense-tracker/api-client";
import { useActionState, useState } from "react";
import { initialFormState } from "@/lib/form";
import { PAYMENT_METHODS } from "@/lib/format";
import { saveTransactionAction } from "@/lib/transaction-actions";
import { CategorySelect } from "./category-select";
import { Field, FormMessage, SubmitButton } from "./form-parts";

interface Props {
  categories: Category[];
  currency: string;
  today: string;
  transaction?: Transaction;
}

export function TransactionForm({ categories, currency, today, transaction }: Props) {
  const [state, action] = useActionState(saveTransactionAction, initialFormState);
  const [direction, setDirection] = useState<Direction>(transaction?.direction ?? "DEBIT");
  const [categoryId, setCategoryId] = useState(transaction?.category?.id ?? "");
  const kinds = direction === "DEBIT" ? (["EXPENSE", "TRANSFER"] as const) : (["INCOME", "TRANSFER"] as const);

  function switchDirection(next: Direction) {
    setDirection(next);
    const current = categories.find((c) => c.id === categoryId);
    if (current && !(kinds as readonly string[]).includes(current.kind)) setCategoryId("");
  }

  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      {transaction && <input type="hidden" name="id" value={transaction.id} />}
      <input type="hidden" name="currency" value={transaction?.currency ?? currency} />

      <fieldset className="segmented">
        <legend className="visually-hidden">Type</legend>
        <label>
          <input type="radio" name="direction" value="DEBIT" checked={direction === "DEBIT"}
            onChange={() => switchDirection("DEBIT")} />
          Expense
        </label>
        <label>
          <input type="radio" name="direction" value="CREDIT" checked={direction === "CREDIT"}
            onChange={() => switchDirection("CREDIT")} />
          Income
        </label>
      </fieldset>

      <div className="row">
        <Field label={`Amount (${transaction?.currency ?? currency})`} name="amount" inputMode="decimal"
          placeholder="0.00" autoFocus={!transaction} required defaultValue={transaction?.amount}
          error={state.fields?.amount} />
        <Field label="Date" name="occurredOn" type="date" required max={today}
          defaultValue={transaction?.occurredOn ?? today} error={state.fields?.occurredOn} />
      </div>

      <Field label={direction === "DEBIT" ? "Paid to" : "Received from"} name="merchant" maxLength={120}
        placeholder={direction === "DEBIT" ? "Swiggy, DMart, Uber…" : "Employer, client…"}
        defaultValue={transaction?.merchant ?? ""} error={state.fields?.merchant} />

      <div className="row">
        <div className="field">
          <label htmlFor="categoryId">Category</label>
          <CategorySelect categories={categories} name="categoryId" kinds={[...kinds]} value={categoryId}
            onChange={setCategoryId} emptyLabel="Auto (use my rules)" />
        </div>
        <div className="field">
          <label htmlFor="paymentMethod">Paid with</label>
          <select id="paymentMethod" name="paymentMethod" defaultValue={transaction?.paymentMethod ?? "UPI"}>
            {PAYMENT_METHODS.map((m) => <option key={m.value} value={m.value}>{m.label}</option>)}
          </select>
        </div>
      </div>

      <Field label="Note" name="note" maxLength={500} defaultValue={transaction?.note ?? ""}
        error={state.fields?.note} />

      <div className="actions">
        <SubmitButton pendingText="Saving…">{transaction ? "Save changes" : "Add transaction"}</SubmitButton>
        {!transaction && (
          <button type="submit" name="addAnother" value="1" className="button button-secondary">
            Save and add another
          </button>
        )}
      </div>
    </form>
  );
}
