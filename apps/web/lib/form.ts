import { ApiError } from "@expense-tracker/api-client";

/** State returned by server actions to the forms that call them. */
export interface FormState {
  error?: string;
  fields?: Record<string, string>;
  success?: string;
}

export const initialFormState: FormState = {};

export function field(formData: FormData, name: string) {
  const value = formData.get(name);
  return typeof value === "string" ? value : "";
}

const FIELD_LABELS: Record<string, string> = {
  email: "Email",
  password: "Password",
  newPassword: "New password",
  currentPassword: "Current password",
  displayName: "Name",
  baseCurrency: "Currency",
  timeZone: "Time zone",
  monthStartDay: "Month start day",
  amount: "Amount",
  occurredOn: "Date",
  merchant: "Merchant",
  note: "Note",
  name: "Name",
  pattern: "Text to match",
  colour: "Colour",
};

/** Turns an API error into form state, keeping per-field messages. */
export function toFormState(error: unknown): FormState {
  if (error instanceof ApiError) {
    const fields = Object.fromEntries(
      Object.entries(error.fields).map(([name, message]) => [name, `${FIELD_LABELS[name] ?? name} ${message}`]),
    );
    if (error.code === "VALIDATION_FAILED") return { error: "Please fix the highlighted fields.", fields };
    return { error: error.message, fields };
  }
  throw error;
}
