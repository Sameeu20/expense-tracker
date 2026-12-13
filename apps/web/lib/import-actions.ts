"use server";

import type { ImportRowDecision } from "@expense-tracker/api-client";
import { ApiError } from "@expense-tracker/api-client";
import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";
import { asUser } from "./authed";
import { field, type FormState } from "./form";

const MAX_BYTES = 15 * 1024 * 1024;

/** Sends the PDF to the API, which reads it and keeps the rows for review. The file isn't saved anywhere. */
export async function uploadStatementAction(_: FormState, formData: FormData): Promise<FormState> {
  const file = formData.get("file");
  if (!(file instanceof File) || file.size === 0) return { error: "Choose a PDF statement to upload." };
  if (file.size > MAX_BYTES) return { error: "Statements up to 15 MB are supported." };
  if (file.type && file.type !== "application/pdf") return { error: "That isn't a PDF. Download the statement as a PDF from net banking." };

  const form = new FormData();
  form.append("file", file, file.name);
  const password = field(formData, "password");
  if (password) form.append("password", password);

  let id: string;
  try {
    id = (await asUser("/import", (client) => client.imports.upload(form))).id;
  } catch (error) {
    if (error instanceof ApiError) {
      if (error.code === "PASSWORD_REQUIRED") return { error: error.message, fields: { password: "Enter the PDF password." } };
      if (error.code === "WRONG_PASSWORD") return { error: error.message, fields: { password: "That password didn't open it." } };
      return { error: error.message };
    }
    throw error;
  }
  redirect(`/import/${id}`);
}

/** Reads every row's tick, category and merchant from the review form and confirms the import. */
export async function confirmImportAction(formData: FormData) {
  const id = field(formData, "importId");
  const included = new Set(formData.getAll("include").map(String));
  const rows: ImportRowDecision[] = formData.getAll("row").map(String).map((rowId) => {
    const categoryId = field(formData, `category-${rowId}`);
    return {
      id: rowId,
      include: included.has(rowId),
      ...(categoryId ? { categoryId } : { clearCategory: true }),
      merchant: field(formData, `merchant-${rowId}`),
    };
  });
  const result = await asUser(`/import/${id}`, (client) => client.imports.confirm(id, rows));
  revalidatePath("/transactions");
  revalidatePath("/");
  redirect(`/import/${id}?imported=${result.imported}&skipped=${result.skipped}`);
}

export async function discardImportAction(formData: FormData) {
  const id = field(formData, "importId");
  await asUser(`/import/${id}`, (client) => client.imports.discard(id));
  redirect("/import?discarded=1");
}
