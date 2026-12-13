"use server";

import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";
import { safeNext } from "./current-user";
import { asUser } from "./authed";
import { field, toFormState, type FormState } from "./form";

/** "50, 80, 100" as [50, 80, 100]; blank means the defaults. Anything unreadable is left to the API to reject. */
function thresholds(formData: FormData): number[] | undefined {
  const text = field(formData, "alertThresholds").trim();
  if (!text) return undefined;
  return text
    .split(/[\s,%]+/)
    .filter(Boolean)
    .map((part) => (/^\d+$/.test(part) ? Number(part) : NaN))
    .map((n) => (Number.isNaN(n) ? 0 : n));
}

function amount(formData: FormData) {
  return field(formData, "amount").replace(/,/g, "").trim();
}

export async function saveBudgetAction(_: FormState, formData: FormData): Promise<FormState> {
  const id = field(formData, "id");
  try {
    await asUser("/budgets", (client) =>
      id
        ? client.budgets.update(id, { amount: amount(formData), alertThresholds: thresholds(formData) })
        : client.budgets.create({
            categoryId: field(formData, "categoryId") || null,
            amount: amount(formData),
            alertThresholds: thresholds(formData),
          }),
    );
  } catch (error) {
    return toFormState(error);
  }
  revalidatePath("/budgets");
  revalidatePath("/");
  return { success: id ? "Budget updated." : "Budget added." };
}

export async function deleteBudgetAction(formData: FormData) {
  const id = field(formData, "id");
  await asUser("/budgets", (client) => client.budgets.delete(id));
  revalidatePath("/budgets");
  revalidatePath("/");
}

export async function markAllReadAction() {
  await asUser("/notifications", (client) => client.notifications.markAllRead());
  revalidatePath("/", "layout");
}

/** Marks one alert read and opens what it links to. */
export async function openNotificationAction(formData: FormData) {
  const id = field(formData, "id");
  await asUser("/notifications", (client) => client.notifications.markRead(id));
  revalidatePath("/", "layout");
  redirect(safeNext(field(formData, "link"), "/notifications"));
}
