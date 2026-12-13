"""
Spending patterns from a list of transactions, with plain statistics and no AI.

Recurring payments: the same merchant charged at a steady rhythm (weekly, monthly, quarterly or yearly)
for a similar amount. Spikes: days that cost far more than usual. Insights: short sentences built from
those numbers, so every claim can be traced back to the data.
"""

from collections import Counter, defaultdict
from datetime import date, timedelta
from statistics import mean, median, pstdev

from .models import (CategoryChange, CategoryTotal, Insight, MerchantTotal, PatternTransaction, PatternsRequest,
                     PatternsResult, RecurringPayment)
from .rules import merchant_name

CADENCES = [
    ("weekly", 6, 8, 7),
    ("monthly", 26, 35, 30),
    ("quarterly", 84, 98, 91),
    ("yearly", 350, 380, 365),
]
SUBSCRIPTION_HINTS = ("netflix", "spotify", "prime", "hotstar", "youtube", "google", "icloud", "apple", "sonyliv",
                      "zee5", "jiocinema", "chatgpt", "openai", "microsoft", "adobe", "canva", "notion", "linkedin",
                      "gym", "cult", "airtel", "jio", "act fibernet", "broadband")
WEEKDAYS = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"]
UNCATEGORISED = "Uncategorised"


def _merchant_key(t: PatternTransaction) -> str | None:
    name = t.merchant or (merchant_name(t.description) if t.description else None)
    return name.strip() if name else None


def _rupees(minor: int) -> str:
    rupees = minor / 100
    whole = f"{rupees:,.0f}" if rupees >= 100 else f"{rupees:,.2f}"
    return f"₹{whole}"


def _recurring(debits: list[PatternTransaction], period_to: date) -> list[RecurringPayment]:
    by_merchant: dict[str, list[PatternTransaction]] = defaultdict(list)
    display: dict[str, str] = {}
    for t in debits:
        if (name := _merchant_key(t)) and name not in ("ATM withdrawal", "Bank charges"):
            key = name.lower()
            by_merchant[key].append(t)
            display.setdefault(key, name)

    found: list[RecurringPayment] = []
    for key, items in by_merchant.items():
        # One charge per day at most: several purchases at one shop on one day are not a rhythm.
        per_day: dict[date, int] = {}
        for t in items:
            per_day[t.occurred_on] = per_day.get(t.occurred_on, 0) + t.amount_minor
        days = sorted(per_day)
        if len(days) < 2:
            continue
        gaps = [(b - a).days for a, b in zip(days, days[1:])]
        typical_gap = median(gaps)
        amounts = [per_day[d] for d in days]
        typical_amount = int(median(amounts))
        steady_amount = typical_amount > 0 and pstdev(amounts) / mean(amounts) <= 0.25
        for cadence, low, high, period in CADENCES:
            regular = sum(1 for g in gaps if low <= g <= high)
            # Weekly needs four hits to be believable; monthly or slower needs two or more charges.
            enough = len(days) >= (4 if cadence == "weekly" else 2)
            if low <= typical_gap <= high and enough and regular >= max(1, len(gaps) - 1) and steady_amount:
                monthly = int(round(typical_amount * 30 / period))
                last = days[-1]
                name = display[key]
                found.append(RecurringPayment(
                    merchant=name,
                    cadence=cadence,
                    typical_amount_minor=typical_amount,
                    occurrences=len(days),
                    last_date=last,
                    next_expected=last + timedelta(days=period),
                    monthly_cost_minor=monthly,
                    likely_subscription=any(h in key for h in SUBSCRIPTION_HINTS) or (
                        cadence in ("monthly", "yearly") and pstdev(amounts) == 0 and typical_amount < 500_000),
                ))
                break
    # A recurring payment whose next charge is long overdue has probably stopped.
    active = [r for r in found if r.next_expected >= period_to - timedelta(days=15)]
    return sorted(active, key=lambda r: r.monthly_cost_minor, reverse=True)


def _category_changes(debits: list[PatternTransaction], period_to: date) -> list[CategoryChange]:
    """Last 30 days against the 30 days before, per category."""
    current_start = period_to - timedelta(days=29)
    previous_start = current_start - timedelta(days=30)
    current: Counter[str] = Counter()
    previous: Counter[str] = Counter()
    for t in debits:
        category = t.category or UNCATEGORISED
        if t.occurred_on >= current_start:
            current[category] += t.amount_minor
        elif t.occurred_on >= previous_start:
            previous[category] += t.amount_minor
    if not previous:
        return []
    changes = []
    for category in set(current) | set(previous):
        before, now = previous[category], current[category]
        pct = round((now - before) / before * 100, 1) if before else None
        changes.append(CategoryChange(category=category, previous_minor=before, current_minor=now, change_pct=pct))
    return sorted(changes, key=lambda c: abs(c.current_minor - c.previous_minor), reverse=True)[:8]


def _insights(result: PatternsResult, days: int) -> list[Insight]:
    insights: list[Insight] = []
    subscriptions = [r for r in result.recurring if r.likely_subscription]
    if subscriptions:
        total = sum(r.monthly_cost_minor for r in subscriptions)
        names = ", ".join(r.merchant for r in subscriptions[:3])
        insights.append(Insight(kind="saving_tip", title=f"{len(subscriptions)} subscriptions found",
                                detail=f"About {_rupees(total)} a month goes to {names}"
                                       f"{' and more' if len(subscriptions) > 3 else ''}. Cancel any you don't use."))
    rising = [c for c in result.category_changes if c.change_pct is not None and c.change_pct >= 25
              and c.current_minor - c.previous_minor >= 100_000]
    if rising:
        c = rising[0]
        insights.append(Insight(kind="warning", title=f"{c.category} is up {c.change_pct:.0f}%",
                                detail=f"{_rupees(c.current_minor)} in the last 30 days, against "
                                       f"{_rupees(c.previous_minor)} the 30 days before."))
    falling = [c for c in result.category_changes if c.change_pct is not None and c.change_pct <= -25
               and c.previous_minor - c.current_minor >= 100_000]
    if falling:
        c = falling[0]
        insights.append(Insight(kind="positive", title=f"{c.category} is down {abs(c.change_pct):.0f}%",
                                detail=f"You spent {_rupees(c.previous_minor - c.current_minor)} less than the "
                                       f"30 days before. Nice."))
    if result.weekend_share is not None and days >= 14 and result.weekend_share >= 0.45:
        insights.append(Insight(kind="habit", title="Weekends cost the most",
                                detail=f"{result.weekend_share:.0%} of your spending happens on Saturdays and "
                                       f"Sundays, which are only 2 of 7 days."))
    # The top merchant habit is about discretionary spending, so fixed payments like rent are skipped.
    regular = {r.merchant.lower() for r in result.recurring if not r.likely_subscription and r.cadence != "weekly"}
    habits = [m for m in result.top_merchants if m.merchant.lower() not in regular]
    fixed = sum(m.total_minor for m in result.top_merchants if m.merchant.lower() in regular)
    flexible = result.total_spent_minor - fixed
    if habits and flexible > 0:
        top = habits[0]
        share = top.total_minor / flexible
        if share >= 0.15 and top.count >= 3:
            insights.append(Insight(kind="habit", title=f"{top.merchant} is your top merchant",
                                    detail=f"{top.count} payments, {_rupees(top.total_minor)} in total, which is "
                                           f"{share:.0%} of your spending outside fixed bills like rent."))
    if result.spike_days:
        insights.append(Insight(kind="warning", title=f"{len(result.spike_days)} unusually expensive "
                                                      f"day{'s' if len(result.spike_days) != 1 else ''}",
                                detail="Days that cost far more than your usual day, such as "
                                       f"{result.spike_days[0].day} {result.spike_days[0]:%b}. Check they were planned."))
    if result.total_received_minor and result.total_spent_minor < result.total_received_minor:
        saved = result.total_received_minor - result.total_spent_minor
        insights.append(Insight(kind="positive", title="You spent less than you earned",
                                detail=f"{_rupees(saved)} more came in than went out in this period."))
    return insights[:6]


def find_patterns(request: PatternsRequest) -> PatternsResult:
    txns = sorted(request.transactions, key=lambda t: t.occurred_on)
    debits = [t for t in txns if t.direction == "DEBIT"]
    credits = [t for t in txns if t.direction == "CREDIT"]
    if not txns:
        return PatternsResult(currency=request.currency, period_from=None, period_to=None, total_spent_minor=0,
                              total_received_minor=0, average_daily_spend_minor=0, weekend_share=None,
                              busiest_weekday=None, recurring=[], top_merchants=[], categories=[],
                              category_changes=[], largest_expenses=[], spike_days=[], insights=[])

    period_from, period_to = txns[0].occurred_on, txns[-1].occurred_on
    days = (period_to - period_from).days + 1
    spent = sum(t.amount_minor for t in debits)
    received = sum(t.amount_minor for t in credits)

    by_weekday: Counter[int] = Counter()
    by_day: Counter[date] = Counter()
    merchants: dict[str, list[int]] = defaultdict(list)
    categories: Counter[str] = Counter()
    for t in debits:
        by_weekday[t.occurred_on.weekday()] += t.amount_minor
        by_day[t.occurred_on] += t.amount_minor
        if name := _merchant_key(t):
            merchants[name].append(t.amount_minor)
        categories[t.category or UNCATEGORISED] += t.amount_minor

    # A spike is a day above the usual day by three typical deviations, and at least ₹2,000. Known recurring
    # payments such as rent are expected, so they don't count towards a spike.
    recurring = _recurring(debits, period_to)
    expected = {r.merchant.lower() for r in recurring}
    unplanned: Counter[date] = Counter()
    for t in debits:
        if (name := _merchant_key(t)) is None or name.lower() not in expected:
            unplanned[t.occurred_on] += t.amount_minor
    by_day = unplanned
    daily = [by_day.get(period_from + timedelta(days=i), 0) for i in range(days)]
    spikes: list[date] = []
    if days >= 14 and spent:
        mid = median(daily)
        deviation = median(abs(v - mid) for v in daily) or mean(daily) / 2
        spikes = sorted(d for d, v in by_day.items() if v >= mid + 3 * deviation and v >= 200_000)

    result = PatternsResult(
        currency=request.currency,
        period_from=period_from,
        period_to=period_to,
        total_spent_minor=spent,
        total_received_minor=received,
        average_daily_spend_minor=int(spent / days),
        weekend_share=round((by_weekday[5] + by_weekday[6]) / spent, 3) if spent else None,
        busiest_weekday=WEEKDAYS[max(by_weekday, key=by_weekday.get)] if by_weekday else None,
        recurring=recurring,
        top_merchants=sorted((MerchantTotal(merchant=m, total_minor=sum(v), count=len(v))
                              for m, v in merchants.items()), key=lambda m: m.total_minor, reverse=True)[:10],
        categories=[CategoryTotal(category=c, total_minor=v, share=round(v / spent, 3))
                    for c, v in categories.most_common()] if spent else [],
        category_changes=_category_changes(debits, period_to),
        largest_expenses=sorted(debits, key=lambda t: t.amount_minor, reverse=True)[:5],
        spike_days=spikes[:10],
        insights=[],
    )
    result.insights = _insights(result, days)
    return result
