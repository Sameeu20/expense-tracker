/**
 * Typed client for the Spring Boot core API, shared by the web app and (later) the mobile app.
 *
 * Types are written by hand for now and mirror the API's OpenAPI spec (`/api-docs`).
 * `pnpm api:generate` writes generated types to `src/schema.d.ts` for comparison.
 */

export interface MetaResponse {
  name: string;
  version: string;
  defaultCurrency: string;
  defaultTimeZone: string;
}

export interface Profile {
  id: string;
  email: string;
  displayName: string;
  emailVerified: boolean;
  baseCurrency: string;
  timeZone: string;
  monthStartDay: number;
  createdAt: string;
  /** False for an account made with Google sign-in that has not set a password yet. */
  hasPassword: boolean;
}

export interface TokenResponse {
  accessToken: string;
  tokenType: "Bearer";
  /** Access token lifetime in seconds. */
  expiresIn: number;
  refreshToken: string;
  user: Profile;
}

export interface SignupRequest {
  email: string;
  password: string;
  displayName: string;
}

export interface UpdateProfileRequest {
  displayName: string;
  baseCurrency: string;
  timeZone: string;
  monthStartDay: number;
}

export type CategoryKind = "EXPENSE" | "INCOME" | "TRANSFER";

export interface Category {
  id: string;
  parentId: string | null;
  name: string;
  kind: CategoryKind;
  icon: string | null;
  colour: string | null;
  archived: boolean;
}

export interface CreateCategoryRequest {
  name: string;
  parentId?: string;
  kind?: CategoryKind;
  icon?: string;
  colour?: string;
}

export interface UpdateCategoryRequest {
  name: string;
  icon?: string | null;
  colour?: string | null;
  archived: boolean;
}

export type RuleField = "MERCHANT" | "NOTE";
export type RuleOperator = "CONTAINS" | "EQUALS" | "STARTS_WITH";

export interface CategoryRule {
  id: string;
  categoryId: string;
  matchField: RuleField;
  operator: RuleOperator;
  pattern: string;
  priority: number;
  createdAt: string;
}

export interface CreateRuleRequest {
  categoryId: string;
  pattern: string;
  matchField?: RuleField;
  operator?: RuleOperator;
  priority?: number;
}

export type Direction = "DEBIT" | "CREDIT";
export type PaymentMethod = "UPI" | "CARD" | "CASH" | "NET_BANKING" | "WALLET" | "OTHER";

export interface Transaction {
  id: string;
  direction: Direction;
  /** Decimal string, for example "1234.50". */
  amount: string;
  amountMinor: number;
  currency: string;
  /** ISO date, for example "2026-12-13". */
  occurredOn: string;
  merchant: string | null;
  note: string | null;
  category: { id: string; name: string; colour: string | null; parentId: string | null } | null;
  paymentMethod: PaymentMethod;
  source: "MANUAL" | "IMPORT" | "RECURRING";
  createdAt: string;
}

export interface TransactionRequest {
  direction: Direction;
  amount: string;
  currency?: string;
  occurredOn: string;
  merchant?: string;
  note?: string;
  /** Leave out to let the user's merchant rules choose. */
  categoryId?: string;
  paymentMethod?: PaymentMethod;
}

export interface TransactionTotals {
  currency: string;
  spent: string;
  received: string;
  spentMinor: number;
  receivedMinor: number;
  count: number;
}

export interface TransactionPage {
  items: Transaction[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
  totals: TransactionTotals[];
}

export interface TransactionQuery {
  from?: string;
  to?: string;
  categoryId?: string[];
  uncategorized?: boolean;
  direction?: Direction;
  paymentMethod?: PaymentMethod;
  q?: string;
  minAmount?: string;
  maxAmount?: string;
  page?: number;
  size?: number;
  sort?: "date_desc" | "date_asc" | "amount_desc" | "amount_asc";
}

export type BudgetStatus = "ON_TRACK" | "NEAR_LIMIT" | "OVER";

/** One budget in one period. Decimal strings for display, `*Minor` twins (paise) for arithmetic. */
export interface BudgetProgress {
  id: string;
  /** `null` for the overall budget. */
  category: { id: string; parentId: string | null; name: string; colour: string | null; archived: boolean } | null;
  currency: string;
  amount: string;
  amountMinor: number;
  spent: string;
  spentMinor: number;
  /** Negative when over budget. */
  remaining: string;
  remainingMinor: number;
  percentUsed: number;
  /** What can still be spent per remaining day, today included. */
  dailyAllowance: string;
  dailyAllowanceMinor: number;
  /** Spending on a straight line through the period, up to today. */
  expectedByToday: string;
  status: BudgetStatus;
  alertThresholds: number[];
}

export interface BudgetPeriodInfo {
  start: string;
  end: string;
  days: number;
  daysLeft: number;
  current: boolean;
  previousStart: string;
  nextStart: string;
}

export interface BudgetOverview {
  period: BudgetPeriodInfo;
  currency: string;
  overall: BudgetProgress | null;
  categories: BudgetProgress[];
  totalSpent: string;
  totalSpentMinor: number;
  /** Spending in categories without a category budget. */
  unbudgetedSpent: string;
  unbudgetedSpentMinor: number;
}

export interface CreateBudgetRequest {
  /** Omit or `null` for the overall budget. */
  categoryId?: string | null;
  amount: string;
  /** Percentages, default [50, 80, 100]. */
  alertThresholds?: number[];
}

export interface UpdateBudgetRequest {
  amount: string;
  alertThresholds?: number[];
}

export interface AppNotification {
  id: string;
  type: string;
  title: string;
  body: string | null;
  link: string | null;
  createdAt: string;
  read: boolean;
}

export interface StreakToday {
  day: string;
  currency: string;
  /** Fixed at the start of the day. */
  allowance: string;
  allowanceMinor: number;
  spent: string;
  spentMinor: number;
  /** Negative when over today's allowance. */
  left: string;
  leftMinor: number;
  onTrack: boolean;
}

export interface Progress {
  streak: {
    /** False until the user sets an overall budget. */
    active: boolean;
    current: number;
    best: number;
    freezes: number;
    maxFreezes: number;
    graceDays: number;
    today: StreakToday | null;
  };
  xp: { total: number; level: number; levelName: string; levelStartXp: number; nextLevelXp: number };
  /** Up to the last 30 days, oldest first. */
  days: { day: string; result: "UNDER" | "OVER" | "FROZEN" | "OPEN"; allowance: string; spent: string }[];
  recentXp: { reason: string; amount: number; day: string; createdAt: string }[];
}

export interface CategorySpend {
  /** `null` for uncategorized spending. */
  id: string | null;
  name: string;
  colour: string | null;
  spent: string;
  spentMinor: number;
  sharePercent: number;
  children: CategorySpend[];
}

/** Spending in a date range. Transfers (for example credit card bills) count as neither spent nor received. */
export interface ReportSummary {
  from: string;
  to: string;
  currency: string;
  spent: string;
  spentMinor: number;
  received: string;
  receivedMinor: number;
  transactionCount: number;
  categories: CategorySpend[];
  /** One entry per day up to today. */
  daily: { day: string; spent: string; spentMinor: number }[];
  topMerchants: { merchant: string; spent: string; spentMinor: number; count: number }[];
}

export interface MonthlyReport {
  currency: string;
  months: { start: string; end: string; spent: string; spentMinor: number; received: string; receivedMinor: number }[];
}

function queryString(query: object) {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value === undefined || value === null || value === "") continue;
    if (Array.isArray(value)) value.forEach((v) => params.append(key, String(v)));
    else params.append(key, String(value));
  }
  const text = params.toString();
  return text ? `?${text}` : "";
}

export type ImportStatus = "PENDING" | "CONFIRMED" | "DISCARDED";

export interface ImportRow {
  id: string;
  occurredOn: string;
  description: string;
  merchant: string | null;
  direction: Direction;
  amount: string;
  amountMinor: number;
  balance: string | null;
  paymentMethod: PaymentMethod;
  category: { id: string; name: string; colour: string } | null;
  /** 0 to 1; below 0.9 the row needs a look. */
  confidence: number;
  issues: string[];
  /** Matches a transaction that already exists, so it starts unticked. */
  duplicate: boolean;
  included: boolean;
}

export interface StatementImport {
  id: string;
  status: ImportStatus;
  fileName: string | null;
  bank: string | null;
  accountMasked: string | null;
  currency: string;
  periodFrom: string | null;
  periodTo: string | null;
  openingBalance: string | null;
  closingBalance: string | null;
  totalDebits: string;
  totalCredits: string;
  reconciled: boolean | null;
  warnings: string[];
  counts: { rows: number; included: number; duplicates: number; needsReview: number };
  importedCount: number;
  createdAt: string;
  confirmedAt: string | null;
  rows: ImportRow[];
}

export interface ImportRowDecision {
  id: string;
  include?: boolean;
  categoryId?: string;
  clearCategory?: boolean;
  merchant?: string;
}

/** Spending patterns from the intel service. Field names are snake_case and amounts are in paise. */
export interface Insights {
  currency: string;
  period_from: string | null;
  period_to: string | null;
  total_spent_minor: number;
  total_received_minor: number;
  average_daily_spend_minor: number;
  weekend_share: number | null;
  busiest_weekday: string | null;
  recurring: {
    merchant: string;
    cadence: "weekly" | "monthly" | "quarterly" | "yearly";
    typical_amount_minor: number;
    occurrences: number;
    last_date: string;
    next_expected: string;
    monthly_cost_minor: number;
    likely_subscription: boolean;
  }[];
  top_merchants: { merchant: string; total_minor: number; count: number }[];
  categories: { category: string; total_minor: number; share: number }[];
  category_changes: { category: string; previous_minor: number; current_minor: number; change_pct: number | null }[];
  largest_expenses: { occurred_on: string; merchant: string | null; amount_minor: number; category: string | null }[];
  spike_days: string[];
  insights: { kind: "warning" | "saving_tip" | "habit" | "positive"; title: string; detail: string }[];
}

/** An RFC 9457 problem response from the API, with its stable `code`. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly fields: Record<string, string> = {},
  ) {
    super(message);
    this.name = "ApiError";
  }
}

export interface ApiClientOptions {
  /** Access token sent as a Bearer header. */
  accessToken?: string;
  /** Extra fetch options, for example `{ cache: "no-store" }` in Next.js. */
  init?: RequestInit;
  /** Extra headers sent with every request, for example `X-Forwarded-For` from a server-side caller. */
  headers?: Record<string, string>;
}

export function createApiClient(baseUrl: string, options: ApiClientOptions = {}) {
  const root = baseUrl.replace(/\/$/, "");

  async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
    const headers: Record<string, string> = { ...options.headers, Accept: "application/json" };
    const multipart = typeof FormData !== "undefined" && body instanceof FormData;
    if (body !== undefined && !multipart) headers["Content-Type"] = "application/json";
    if (options.accessToken) headers.Authorization = `Bearer ${options.accessToken}`;

    let response: Response;
    try {
      response = await fetch(`${root}${path}`, {
        ...options.init,
        method,
        headers,
        body: body === undefined ? undefined : multipart ? (body as FormData) : JSON.stringify(body),
      });
    } catch {
      throw new ApiError(0, "NETWORK_ERROR", "Could not reach the server. Please try again.");
    }

    if (response.ok) {
      if (response.status === 204 || response.status === 202) return undefined as T;
      return (await response.json()) as T;
    }

    let problem: { code?: string; detail?: string; fields?: Record<string, string> } = {};
    try {
      problem = await response.json();
    } catch {
      // Not JSON (for example a bare 401 from the security layer).
    }
    throw new ApiError(
      response.status,
      problem.code ?? (response.status === 401 ? "UNAUTHORIZED" : "HTTP_" + response.status),
      problem.detail ?? `${method} ${path} failed with ${response.status}`,
      problem.fields ?? {},
    );
  }

  return {
    meta: () => request<MetaResponse>("GET", "/api/v1/meta"),

    auth: {
      signup: (body: SignupRequest) => request<TokenResponse>("POST", "/api/v1/auth/signup", body),
      login: (email: string, password: string) =>
        request<TokenResponse>("POST", "/api/v1/auth/login", { email, password }),
      /** Signs in, or signs up on first use, with a Google ID token and the nonce sent to Google. */
      google: (idToken: string, nonce: string) =>
        request<TokenResponse>("POST", "/api/v1/auth/oauth/google", { idToken, nonce }),
      refresh: (refreshToken: string) =>
        request<TokenResponse>("POST", "/api/v1/auth/refresh", { refreshToken }),
      logout: (refreshToken: string) => request<void>("POST", "/api/v1/auth/logout", { refreshToken }),
      verifyEmail: (token: string) => request<void>("POST", "/api/v1/auth/verify-email", { token }),
      forgotPassword: (email: string) => request<void>("POST", "/api/v1/auth/forgot-password", { email }),
      resetPassword: (token: string, newPassword: string) =>
        request<void>("POST", "/api/v1/auth/reset-password", { token, newPassword }),
    },

    me: {
      get: () => request<Profile>("GET", "/api/v1/me"),
      update: (body: UpdateProfileRequest) => request<Profile>("PATCH", "/api/v1/me", body),
      /** Leave currentPassword empty only when the account has no password yet. */
      changePassword: (currentPassword: string | undefined, newPassword: string) =>
        request<void>("POST", "/api/v1/me/password", { currentPassword, newPassword }),
      resendVerification: () => request<void>("POST", "/api/v1/me/resend-verification"),
      /** Permanently deletes the account and all of its data. */
      deleteAccount: (password?: string) => request<void>("POST", "/api/v1/me/delete", { password }),
    },

    categories: {
      list: () => request<Category[]>("GET", "/api/v1/categories"),
      create: (body: CreateCategoryRequest) => request<Category>("POST", "/api/v1/categories", body),
      update: (id: string, body: UpdateCategoryRequest) => request<Category>("PUT", `/api/v1/categories/${id}`, body),
      merge: (id: string, targetId: string) =>
        request<Category>("POST", `/api/v1/categories/${id}/merge`, { targetId }),
    },

    rules: {
      list: () => request<CategoryRule[]>("GET", "/api/v1/category-rules"),
      create: (body: CreateRuleRequest) => request<CategoryRule>("POST", "/api/v1/category-rules", body),
      delete: (id: string) => request<void>("DELETE", `/api/v1/category-rules/${id}`),
    },

    transactions: {
      list: (query: TransactionQuery = {}) =>
        request<TransactionPage>("GET", `/api/v1/transactions${queryString(query)}`),
      get: (id: string) => request<Transaction>("GET", `/api/v1/transactions/${id}`),
      create: (body: TransactionRequest) => request<Transaction>("POST", "/api/v1/transactions", body),
      update: (id: string, body: TransactionRequest) =>
        request<Transaction>("PUT", `/api/v1/transactions/${id}`, body),
      delete: (id: string) => request<void>("DELETE", `/api/v1/transactions/${id}`),
      restore: (id: string) => request<Transaction>("POST", `/api/v1/transactions/${id}/restore`),
      applyRules: (onlyUncategorized = true) =>
        request<{ updated: number }>("POST", `/api/v1/transactions/apply-rules?onlyUncategorized=${onlyUncategorized}`),
    },

    budgets: {
      /** Progress for the period containing `date` (YYYY-MM-DD), default today. */
      overview: (date?: string) => request<BudgetOverview>("GET", `/api/v1/budgets${queryString({ date })}`),
      create: (body: CreateBudgetRequest) => request<BudgetProgress>("POST", "/api/v1/budgets", body),
      update: (id: string, body: UpdateBudgetRequest) => request<BudgetProgress>("PUT", `/api/v1/budgets/${id}`, body),
      delete: (id: string) => request<void>("DELETE", `/api/v1/budgets/${id}`),
    },

    progress: () => request<Progress>("GET", "/api/v1/progress"),

    reports: {
      /** Defaults to the current budget month. */
      summary: (from?: string, to?: string) =>
        request<ReportSummary>("GET", `/api/v1/reports/summary${queryString({ from, to })}`),
      monthly: (months = 6) => request<MonthlyReport>("GET", `/api/v1/reports/monthly?months=${months}`),
    },

    notifications: {
      list: (unreadOnly = false) =>
        request<AppNotification[]>("GET", `/api/v1/notifications${queryString({ unreadOnly: unreadOnly || undefined })}`),
      unreadCount: () => request<{ count: number }>("GET", "/api/v1/notifications/unread-count"),
      markRead: (id: string) => request<void>("POST", `/api/v1/notifications/${id}/read`),
      markAllRead: () => request<void>("POST", "/api/v1/notifications/read-all"),
    },
    imports: {
      /** `form` holds `file` (the PDF) and optionally `password`. */
      upload: (form: FormData) => request<StatementImport>("POST", "/api/v1/imports", form),
      list: () => request<StatementImport[]>("GET", "/api/v1/imports"),
      get: (id: string) => request<StatementImport>("GET", `/api/v1/imports/${id}`),
      confirm: (id: string, rows: ImportRowDecision[]) =>
        request<{ id: string; imported: number; skipped: number }>("POST", `/api/v1/imports/${id}/confirm`, { rows }),
      discard: (id: string) => request<void>("DELETE", `/api/v1/imports/${id}`),
    },
    insights: (months = 3) => request<Insights>("GET", `/api/v1/insights?months=${months}`),
  };
}

export type ApiClient = ReturnType<typeof createApiClient>;
