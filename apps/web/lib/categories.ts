import type { Category, CategoryKind } from "@expense-tracker/api-client";

export interface CategoryGroup {
  parent: Category;
  children: Category[];
}

/** Builds the two-level tree from the API's flat list, keeping the API's order. */
export function groupCategories(categories: Category[], { includeArchived = false } = {}): CategoryGroup[] {
  const visible = includeArchived ? categories : categories.filter((c) => !c.archived);
  return visible
    .filter((c) => c.parentId === null)
    .map((parent) => ({ parent, children: visible.filter((c) => c.parentId === parent.id) }));
}

export const KIND_LABELS: Record<CategoryKind, string> = {
  EXPENSE: "Expenses",
  INCOME: "Income",
  TRANSFER: "Transfers",
};
