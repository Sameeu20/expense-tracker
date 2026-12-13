from datetime import date, timedelta

from app.models import PatternsRequest, PatternTransaction
from app.patterns import find_patterns

START = date(2026, 9, 1)
END = date(2026, 11, 29)


def debit(day: date, merchant: str, rupees: float, category: str | None = None) -> PatternTransaction:
    return PatternTransaction(occurred_on=day, merchant=merchant, amount_minor=round(rupees * 100),
                              direction="DEBIT", category=category)


def sample() -> list[PatternTransaction]:
    txns = []
    day = START
    while day <= END:
        txns.append(debit(day, "Blue Tokai", 180, "Cafes & snacks"))  # coffee every day
        if day.weekday() == 6:
            txns.append(debit(day, "Milkbasket", 120, "Groceries"))  # every Sunday
        if day.day == 3:
            txns.append(debit(day, "Rahul Sharma", 25_000, "Rent"))  # rent: big, but expected
        if day.day == 5:
            txns.append(debit(day, "Netflix", 649, "Subscriptions"))
            txns.append(debit(day, "Spotify", 119, "Subscriptions"))
        day += timedelta(days=1)
    txns.append(debit(date(2026, 11, 14), "Croma", 15_000, "Electronics"))
    txns.append(PatternTransaction(occurred_on=date(2026, 11, 1), merchant="Acme Corp", amount_minor=85_000_00,
                                   direction="CREDIT", category="Salary"))
    return txns


def test_finds_monthly_subscriptions_and_weekly_payments():
    result = find_patterns(PatternsRequest(transactions=sample()))
    recurring = {r.merchant: r for r in result.recurring}

    netflix = recurring["Netflix"]
    assert (netflix.cadence, netflix.typical_amount_minor, netflix.occurrences) == ("monthly", 649_00, 3)
    assert netflix.next_expected == date(2026, 12, 5)
    assert netflix.likely_subscription
    assert recurring["Spotify"].likely_subscription
    assert recurring["Milkbasket"].cadence == "weekly"
    assert not recurring["Milkbasket"].likely_subscription
    assert "Croma" not in recurring  # a one-off is not a rhythm


def test_totals_spikes_and_insights():
    result = find_patterns(PatternsRequest(transactions=sample()))

    assert (result.period_from, result.period_to) == (START, END)
    assert result.total_received_minor == 85_000_00
    assert result.top_merchants[0].merchant == "Rahul Sharma"
    assert result.categories[0].category == "Rent"
    assert result.spike_days == [date(2026, 11, 14)]
    titles = [i.title for i in result.insights]
    assert "2 subscriptions found" in titles
    assert "Blue Tokai is your top merchant" in titles  # rent is bigger, but it's a fixed payment
    assert recurring_names(result) >= {"Rahul Sharma", "Netflix"}
    assert "1 unusually expensive day" in titles
    assert "You spent less than you earned" not in titles  # three rents against one salary


def test_overdue_payments_are_not_reported_as_recurring():
    txns = [debit(date(2026, m, 5), "Hotstar", 299) for m in (5, 6, 7)]
    txns.append(debit(date(2026, 11, 20), "Blue Tokai", 180))
    assert find_patterns(PatternsRequest(transactions=txns)).recurring == []


def test_empty_input():
    result = find_patterns(PatternsRequest(transactions=[]))
    assert result.total_spent_minor == 0 and result.insights == []


def recurring_names(result):
    return {r.merchant for r in result.recurring}
