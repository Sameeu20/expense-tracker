"use server";

import { ApiError } from "@expense-tracker/api-client";
import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";
import { api, authApi } from "./api";
import { safeNext } from "./current-user";
import { field, toFormState, type FormState } from "./form";
import { clearSession, readSession, saveSession } from "./session";

export async function loginAction(_: FormState, formData: FormData): Promise<FormState> {
  try {
    await saveSession(await (await authApi()).auth.login(field(formData, "email"), field(formData, "password")));
  } catch (error) {
    return toFormState(error);
  }
  redirect(safeNext(field(formData, "next")));
}

export async function signupAction(_: FormState, formData: FormData): Promise<FormState> {
  try {
    const tokens = await (await authApi()).auth.signup({
      email: field(formData, "email"),
      password: field(formData, "password"),
      displayName: field(formData, "displayName"),
    });
    await saveSession(tokens);
  } catch (error) {
    return toFormState(error);
  }
  redirect("/?welcome=1");
}

export async function logoutAction() {
  const { refreshToken } = await readSession();
  if (refreshToken) {
    try {
      await (await authApi()).auth.logout(refreshToken);
    } catch {
      // Signing out locally still works if the API is unreachable.
    }
  }
  await clearSession();
  redirect("/login");
}

export async function forgotPasswordAction(_: FormState, formData: FormData): Promise<FormState> {
  try {
    await (await authApi()).auth.forgotPassword(field(formData, "email"));
  } catch (error) {
    return toFormState(error);
  }
  return { success: "If an account exists for that email, a reset link is on its way. It expires in 30 minutes." };
}

export async function resetPasswordAction(_: FormState, formData: FormData): Promise<FormState> {
  const newPassword = field(formData, "newPassword");
  if (newPassword !== field(formData, "confirmPassword")) {
    return { fields: { confirmPassword: "Passwords do not match." } };
  }
  try {
    await (await authApi()).auth.resetPassword(field(formData, "token"), newPassword);
  } catch (error) {
    return toFormState(error);
  }
  await clearSession();
  redirect("/login?reset=1");
}

export async function updateProfileAction(_: FormState, formData: FormData): Promise<FormState> {
  const { accessToken } = await readSession();
  if (!accessToken) redirect("/auth/refresh?next=/settings");
  try {
    await api(accessToken).me.update({
      displayName: field(formData, "displayName"),
      baseCurrency: field(formData, "baseCurrency"),
      timeZone: field(formData, "timeZone"),
      monthStartDay: Number(field(formData, "monthStartDay")),
    });
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) redirect("/auth/refresh?next=/settings");
    return toFormState(error);
  }
  revalidatePath("/", "layout");
  return { success: "Profile saved." };
}

export async function changePasswordAction(_: FormState, formData: FormData): Promise<FormState> {
  const newPassword = field(formData, "newPassword");
  if (newPassword !== field(formData, "confirmPassword")) {
    return { fields: { confirmPassword: "Passwords do not match." } };
  }
  const { accessToken } = await readSession();
  if (!accessToken) redirect("/auth/refresh?next=/settings");
  try {
    await api(accessToken).me.changePassword(field(formData, "currentPassword") || undefined, newPassword);
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) redirect("/auth/refresh?next=/settings");
    return toFormState(error);
  }
  // Changing the password signs out every session, this one included.
  await clearSession();
  redirect("/login?passwordChanged=1");
}

export async function resendVerificationAction(_: FormState): Promise<FormState> {
  const { accessToken } = await readSession();
  if (!accessToken) redirect("/auth/refresh?next=/");
  try {
    await api(accessToken).me.resendVerification();
  } catch (error) {
    return toFormState(error);
  }
  return { success: "Verification email sent." };
}

export async function deleteAccountAction(_: FormState, formData: FormData): Promise<FormState> {
  if (field(formData, "confirm") !== "DELETE") {
    return { error: "Type DELETE to confirm.", fields: { confirm: "Type DELETE in capitals." } };
  }
  const { accessToken } = await readSession();
  if (!accessToken) redirect("/auth/refresh?next=/settings");
  try {
    await api(accessToken).me.deleteAccount(field(formData, "password") || undefined);
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) redirect("/auth/refresh?next=/settings");
    return toFormState(error);
  }
  await clearSession();
  redirect("/login?deleted=1");
}
