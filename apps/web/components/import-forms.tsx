"use client";

import { useActionState } from "react";
import { uploadStatementAction } from "@/lib/import-actions";
import { initialFormState } from "@/lib/form";
import { Field, FormMessage, SubmitButton } from "./form-parts";

export function UploadStatementForm() {
  const [state, action] = useActionState(uploadStatementAction, initialFormState);
  return (
    <form action={action} className="form" noValidate>
      <FormMessage state={state} />
      <div className="field">
        <label htmlFor="file">Bank statement (PDF)</label>
        <input id="file" name="file" type="file" accept="application/pdf,.pdf" required
          aria-describedby="file-hint" />
        <p id="file-hint" className="field-hint">
          Download it from net banking as a PDF. Scanned or photographed statements can&apos;t be read yet.
        </p>
      </div>
      <Field label="PDF password (if it has one)" name="password" type="password" autoComplete="off"
        hint="Banks often use your customer ID or date of birth. It's only used to open the file."
        error={state.fields?.password} />
      <SubmitButton pendingText="Reading statement…">Read statement</SubmitButton>
    </form>
  );
}
