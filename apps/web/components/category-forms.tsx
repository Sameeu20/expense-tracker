"use client";

import type { Category, CategoryRule } from "@expense-tracker/api-client";
import { useActionState, useState } from "react";
import {
  applyRulesAction,
  createCategoryAction,
  createRuleAction,
  deleteRuleAction,
  mergeCategoryAction,
  updateCategoryAction,
} from "@/lib/category-actions";
import { KIND_LABELS } from "@/lib/categories";
import { initialFormState } from "@/lib/form";
import { CategorySelect } from "./category-select";
import { Field, FormMessage, SubmitButton } from "./form-parts";

export function AddCategoryForm({ categories }: { categories: Category[] }) {
  const [state, action] = useActionState(createCategoryAction, initialFormState);
  const [parentId, setParentId] = useState("");
  const parents = categories.filter((c) => c.parentId === null && !c.archived);
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      <div className="row">
        <Field label="Name" name="name" required maxLength={60} error={state.fields?.name} />
        <div className="field">
          <label htmlFor="parentId">Inside</label>
          <select id="parentId" name="parentId" value={parentId} onChange={(e) => setParentId(e.target.value)}>
            <option value="">Nothing (top level)</option>
            {parents.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </select>
        </div>
        {parentId === "" && (
          <div className="field">
            <label htmlFor="kind">Used for</label>
            <select id="kind" name="kind" defaultValue="EXPENSE">
              <option value="EXPENSE">{KIND_LABELS.EXPENSE}</option>
              <option value="INCOME">{KIND_LABELS.INCOME}</option>
              <option value="TRANSFER">{KIND_LABELS.TRANSFER}</option>
            </select>
          </div>
        )}
      </div>
      <SubmitButton pendingText="Adding…">Add category</SubmitButton>
    </form>
  );
}

export function CategoryRow({ category, categories }: { category: Category; categories: Category[] }) {
  const [editing, setEditing] = useState(false);
  const [state, action] = useActionState(updateCategoryAction, initialFormState);
  const [mergeState, mergeAction] = useActionState(mergeCategoryAction, initialFormState);
  const mergeTargets = categories.filter(
    (c) => c.id !== category.id && !c.archived && c.kind === category.kind && c.parentId !== category.id,
  );
  const hidden = (
    <>
      <input type="hidden" name="id" value={category.id} />
      <input type="hidden" name="colour" value={category.colour ?? ""} />
      <input type="hidden" name="icon" value={category.icon ?? ""} />
    </>
  );

  return (
    <div className={category.archived ? "category-row archived" : "category-row"}>
      <div className="category-line">
        <span className="dot" style={{ background: category.colour ?? "var(--border)" }} />
        {editing ? (
          <form action={action} className="inline-form" onSubmit={() => setEditing(false)}>
            {hidden}
            <input type="hidden" name="intent" value="rename" />
            <input type="hidden" name="archived" value={String(category.archived)} />
            <input name="name" defaultValue={category.name} maxLength={60} aria-label="Category name" autoFocus />
            <button type="submit" className="link-button">Save</button>
            <button type="button" className="link-button" onClick={() => setEditing(false)}>Cancel</button>
          </form>
        ) : (
          <span className="category-name">{category.name}{category.archived && " (archived)"}</span>
        )}
        {!editing && (
          <span className="category-actions">
            {!category.archived && (
              <button type="button" className="link-button" onClick={() => setEditing(true)}>Rename</button>
            )}
            <form action={action} className="inline-form">
              {hidden}
              <input type="hidden" name="name" value={category.name} />
              <input type="hidden" name="intent" value={category.archived ? "restore" : "archive"} />
              <input type="hidden" name="archived" value={String(!category.archived)} />
              <button type="submit" className="link-button">{category.archived ? "Restore" : "Archive"}</button>
            </form>
          </span>
        )}
      </div>
      {!category.archived && !editing && mergeTargets.length > 0 && (
        <details className="merge">
          <summary>Merge into…</summary>
          <form action={mergeAction} className="inline-form">
            <input type="hidden" name="id" value={category.id} />
            <CategorySelect categories={mergeTargets} name="targetId" id={`merge-${category.id}`}
              emptyLabel="Choose a category" />
            <button type="submit" className="link-button">Merge</button>
          </form>
        </details>
      )}
      {(state.error || mergeState.error || mergeState.success) && (
        <FormMessage state={state.error ? state : mergeState} />
      )}
    </div>
  );
}

export function AddRuleForm({ categories }: { categories: Category[] }) {
  const [state, action] = useActionState(createRuleAction, initialFormState);
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      <div className="row">
        <div className="field">
          <label htmlFor="matchField">When the</label>
          <select id="matchField" name="matchField" defaultValue="MERCHANT">
            <option value="MERCHANT">merchant</option>
            <option value="NOTE">note</option>
          </select>
        </div>
        <div className="field">
          <label htmlFor="operator">&nbsp;</label>
          <select id="operator" name="operator" defaultValue="CONTAINS">
            <option value="CONTAINS">contains</option>
            <option value="STARTS_WITH">starts with</option>
            <option value="EQUALS">is exactly</option>
          </select>
        </div>
        <Field label="Text" name="pattern" required maxLength={120} placeholder="swiggy"
          error={state.fields?.pattern} />
      </div>
      <div className="field">
        <label htmlFor="rule-category">use category</label>
        <CategorySelect categories={categories} name="categoryId" id="rule-category" required />
      </div>
      <SubmitButton pendingText="Adding…">Add rule</SubmitButton>
    </form>
  );
}

const OPERATOR_WORDS = { CONTAINS: "contains", STARTS_WITH: "starts with", EQUALS: "is exactly" } as const;

export function RuleList({ rules, categories }: { rules: CategoryRule[]; categories: Category[] }) {
  const names = new Map(categories.map((c) => [c.id, c.name]));
  if (rules.length === 0) return <p className="muted">No rules yet.</p>;
  return (
    <ul className="rule-list">
      {rules.map((rule) => (
        <li key={rule.id}>
          <span>
            {rule.matchField === "MERCHANT" ? "Merchant" : "Note"} {OPERATOR_WORDS[rule.operator]}{" "}
            <strong>“{rule.pattern}”</strong> → {names.get(rule.categoryId) ?? "Unknown"}
          </span>
          <form action={deleteRuleAction}>
            <input type="hidden" name="id" value={rule.id} />
            <button type="submit" className="link-button">Delete</button>
          </form>
        </li>
      ))}
    </ul>
  );
}

export function ApplyRulesButton() {
  const [state, action] = useActionState(applyRulesAction, initialFormState);
  return (
    <form action={action} className="inline-form">
      <SubmitButton pendingText="Applying…">Apply rules to uncategorized transactions</SubmitButton>
      <FormMessage state={state} />
    </form>
  );
}
