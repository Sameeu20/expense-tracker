"use server";

import type { CategoryKind, RuleField, RuleOperator } from "@expense-tracker/api-client";
import { revalidatePath } from "next/cache";
import { asUser } from "./authed";
import { field, toFormState, type FormState } from "./form";

export async function createCategoryAction(_: FormState, formData: FormData): Promise<FormState> {
  const parentId = field(formData, "parentId");
  try {
    await asUser("/categories", (client) =>
      client.categories.create({
        name: field(formData, "name"),
        parentId: parentId || undefined,
        kind: parentId ? undefined : ((field(formData, "kind") || "EXPENSE") as CategoryKind),
      }),
    );
  } catch (error) {
    return toFormState(error);
  }
  revalidatePath("/categories");
  return { success: `Added “${field(formData, "name")}”.` };
}

/** Renames, archives or restores a category; the form's "intent" picks the success message. */
export async function updateCategoryAction(_: FormState, formData: FormData): Promise<FormState> {
  const intent = field(formData, "intent");
  try {
    await asUser("/categories", (client) =>
      client.categories.update(field(formData, "id"), {
        name: field(formData, "name"),
        colour: field(formData, "colour") || null,
        icon: field(formData, "icon") || null,
        archived: field(formData, "archived") === "true",
      }),
    );
  } catch (error) {
    return toFormState(error);
  }
  revalidatePath("/categories");
  revalidatePath("/transactions");
  return { success: intent === "archive" ? "Archived." : intent === "restore" ? "Restored." : "Saved." };
}

export async function mergeCategoryAction(_: FormState, formData: FormData): Promise<FormState> {
  const targetId = field(formData, "targetId");
  if (!targetId) return { error: "Choose a category to merge into." };
  try {
    await asUser("/categories", (client) => client.categories.merge(field(formData, "id"), targetId));
  } catch (error) {
    return toFormState(error);
  }
  revalidatePath("/categories");
  revalidatePath("/transactions");
  return { success: "Merged. Its transactions and rules now use the other category." };
}

export async function createRuleAction(_: FormState, formData: FormData): Promise<FormState> {
  try {
    await asUser("/categories", (client) =>
      client.rules.create({
        categoryId: field(formData, "categoryId"),
        pattern: field(formData, "pattern"),
        matchField: (field(formData, "matchField") || "MERCHANT") as RuleField,
        operator: (field(formData, "operator") || "CONTAINS") as RuleOperator,
      }),
    );
  } catch (error) {
    return toFormState(error);
  }
  revalidatePath("/categories");
  return { success: "Rule added. New transactions that match will be categorized automatically." };
}

export async function deleteRuleAction(formData: FormData) {
  await asUser("/categories", (client) => client.rules.delete(field(formData, "id")));
  revalidatePath("/categories");
}

export async function applyRulesAction(_: FormState): Promise<FormState> {
  const { updated } = await asUser("/categories", (client) => client.transactions.applyRules(true));
  revalidatePath("/transactions");
  return {
    success: updated === 1 ? "1 transaction was categorized." : `${updated} transactions were categorized.`,
  };
}
