"use client";

import type { BudgetProgress, Category } from "@expense-tracker/api-client";
import { useActionState, useState } from "react";
import { deleteBudgetAction, saveBudgetAction } from "@/lib/budget-actions";
import { initialFormState } from "@/lib/form";
import { CategorySelect } from "./category-select";
import { Field, FormMessage, SubmitButton } from "./form-parts";

const THRESHOLD_HINT = "Percentages, separated by commas. Leave blank for 50, 80, 100.";

/** Adds the overall budget (when there is none) or a budget for one expense category. */
export function AddBudgetForm({
  categories,
  hasOverall,
  budgetedIds,
  currency,
}: {
  categories: Category[];
  hasOverall: boolean;
  budgetedIds: string[];
  currency: string;
}) {
  const [state, action] = useActionState(saveBudgetAction, initialFormState);
  const available = categories.filter((c) => c.kind === "EXPENSE" && !c.archived && !budgetedIds.includes(c.id));
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      <div className="row">
        <div className="field">
          <label htmlFor="categoryId">Budget for</label>
          {hasOverall ? (
            <CategorySelect categories={available} name="categoryId" kinds={["EXPENSE"]} required />
          ) : (
            <select id="categoryId" name="categoryId" defaultValue="">
              <option value="">All spending (overall budget)</option>
              <CategoryOptions categories={available} />
            </select>
          )}
        </div>
        <Field label={`Monthly limit (${currency})`} name="amount" inputMode="decimal" required placeholder="5000"
          error={state.fields?.amount} />
      </div>
      <Field label="Alert me at (%)" name="alertThresholds" placeholder="50, 80, 100" hint={THRESHOLD_HINT}
        error={state.fields?.alertThresholds} />
      <SubmitButton pendingText="Adding…">Add budget</SubmitButton>
    </form>
  );
}

function CategoryOptions({ categories }: { categories: Category[] }) {
  const parents = categories.filter((c) => c.parentId === null);
  return parents.map((parent) => {
    const children = categories.filter((c) => c.parentId === parent.id);
    return children.length === 0 ? (
      <option key={parent.id} value={parent.id}>{parent.name}</option>
    ) : (
      <optgroup key={parent.id} label={parent.name}>
        <option value={parent.id}>{parent.name} (all)</option>
        {children.map((child) => <option key={child.id} value={child.id}>{child.name}</option>)}
      </optgroup>
    );
  });
}

/** Edit and delete controls shown under a budget. */
export function BudgetControls({ budget }: { budget: BudgetProgress }) {
  const [editing, setEditing] = useState(false);
  const [state, action] = useActionState(saveBudgetAction, initialFormState);
  // Close the editor once a save succeeds; errors keep it open.
  const [seen, setSeen] = useState(state);
  if (state !== seen) {
    setSeen(state);
    if (state.success) setEditing(false);
  }
  if (!editing) {
    return (
      <div className="budget-controls">
        {state.success && <span className="small success-text" role="status">{state.success}</span>}
        <button type="button" className="link-button" onClick={() => setEditing(true)}>Edit</button>
        <form action={deleteBudgetAction}>
          <input type="hidden" name="id" value={budget.id} />
          <button type="submit" className="link-button">Remove</button>
        </form>
      </div>
    );
  }
  return (
    <form action={action} className="form budget-edit" noValidate>
      <FormMessage state={state} />
      <input type="hidden" name="id" value={budget.id} />
      <div className="row">
        <Field label={`Monthly limit (${budget.currency})`} name="amount" inputMode="decimal" required
          defaultValue={budget.amount} />
        <Field label="Alert me at (%)" name="alertThresholds" defaultValue={budget.alertThresholds.join(", ")} />
      </div>
      <div className="actions">
        <SubmitButton pendingText="Saving…">Save</SubmitButton>
        <button type="button" className="button button-secondary" onClick={() => setEditing(false)}>Cancel</button>
      </div>
    </form>
  );
}
