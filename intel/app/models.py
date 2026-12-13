"""API shapes. Money is always whole paise (minor units) as integers, like the core API."""

from datetime import date
from typing import Literal

from pydantic import BaseModel, Field

Direction = Literal["DEBIT", "CREDIT"]
PaymentMethod = Literal["UPI", "CARD", "CASH", "NET_BANKING", "WALLET", "OTHER"]


class ParsedTransaction(BaseModel):
    occurred_on: date
    description: str = Field(description="Narration as printed on the statement")
    merchant: str | None = Field(default=None, description="Cleaned-up payee or payer name")
    amount_minor: int = Field(gt=0)
    direction: Direction
    balance_minor: int | None = None
    payment_method: PaymentMethod = "OTHER"
    suggested_category: str | None = None
    # Lower when the amount or direction had to be guessed, or the running balance does not add up.
    confidence: float = Field(default=1.0, ge=0, le=1)
    issues: list[str] = Field(default_factory=list)


class StatementChecks(BaseModel):
    reconciled: bool | None = Field(
        default=None, description="opening + credits - debits == closing; null when a balance is missing")
    difference_minor: int | None = None
    running_balance_breaks: int = 0
    rows_needing_review: int = 0


class StatementResult(BaseModel):
    bank: str | None = None
    account_masked: str | None = None
    currency: str = "INR"
    period_from: date | None = None
    period_to: date | None = None
    opening_balance_minor: int | None = None
    closing_balance_minor: int | None = None
    total_debits_minor: int = 0
    total_credits_minor: int = 0
    transactions: list[ParsedTransaction]
    checks: StatementChecks
    warnings: list[str] = Field(default_factory=list)


class PatternTransaction(BaseModel):
    occurred_on: date
    merchant: str | None = None
    description: str | None = None
    amount_minor: int = Field(gt=0)
    direction: Direction
    category: str | None = None


class PatternsRequest(BaseModel):
    currency: str = "INR"
    transactions: list[PatternTransaction] = Field(max_length=20000)


class RecurringPayment(BaseModel):
    merchant: str
    cadence: Literal["weekly", "monthly", "quarterly", "yearly"]
    typical_amount_minor: int
    occurrences: int
    last_date: date
    next_expected: date
    monthly_cost_minor: int
    likely_subscription: bool


class MerchantTotal(BaseModel):
    merchant: str
    total_minor: int
    count: int


class CategoryTotal(BaseModel):
    category: str
    total_minor: int
    share: float


class CategoryChange(BaseModel):
    category: str
    previous_minor: int
    current_minor: int
    change_pct: float | None


class Insight(BaseModel):
    kind: Literal["warning", "saving_tip", "habit", "positive"]
    title: str
    detail: str


class PatternsResult(BaseModel):
    currency: str
    period_from: date | None
    period_to: date | None
    total_spent_minor: int
    total_received_minor: int
    average_daily_spend_minor: int
    weekend_share: float | None = Field(description="Share of spending on Saturdays and Sundays")
    busiest_weekday: str | None
    recurring: list[RecurringPayment]
    top_merchants: list[MerchantTotal]
    categories: list[CategoryTotal]
    category_changes: list[CategoryChange]
    largest_expenses: list[PatternTransaction]
    spike_days: list[date]
    insights: list[Insight]
