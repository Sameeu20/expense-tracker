from datetime import date

import pytest

from app.pdf_text import StatementError
from app.statements import read_statement
from tests import pdf_factory

CATEGORIES = ["Food delivery", "Groceries", "Subscriptions", "Rent", "Salary", "Refunds & cashback", "Cab & auto",
              "Interest & dividends", "Insurance", "Cafes & snacks", "Transfers"]


def test_hdfc_style_with_password_reconciles():
    result = read_statement(pdf_factory.hdfc_style("s3cret"), "s3cret", CATEGORIES)

    assert result.bank == "HDFC Bank"
    assert result.account_masked == "XXXX6789"
    assert (result.period_from, result.period_to) == (date(2026, 11, 1), date(2026, 11, 30))
    assert result.opening_balance_minor == 25_000_00
    assert result.closing_balance_minor == 81_999_50
    assert result.total_debits_minor == 29_299_50
    assert result.total_credits_minor == 86_299_00
    assert result.checks.reconciled is True
    assert result.checks.rows_needing_review == 0
    assert result.warnings == []

    rows = [(t.occurred_on.day, t.direction, t.amount_minor, t.merchant, t.suggested_category)
            for t in result.transactions]
    assert rows == [
        (1, "CREDIT", 85_000_00, "Acme Corp", "Salary"),
        (2, "DEBIT", 450_00, "Swiggy", "Food delivery"),
        (5, "DEBIT", 1_200_50, "Dmart Avenue Supe", "Groceries"),
        (7, "DEBIT", 2_000_00, "ATM withdrawal", None),
        (10, "DEBIT", 649_00, "Netflix", "Subscriptions"),
        (15, "DEBIT", 25_000_00, "Rahul Sharma", "Rent"),
        (28, "CREDIT", 1_299_00, "Amazon", "Refunds & cashback"),
    ]
    # Wrapped narration lines are joined; the reference and value-date columns are left out.
    assert result.transactions[0].description == "NEFT CR-HDFC0000123-ACME CORP PVT LTD-SALARY NOV"
    assert [t.payment_method for t in result.transactions[:4]] == ["NET_BANKING", "UPI", "CARD", "CASH"]


def test_password_errors():
    pdf = pdf_factory.hdfc_style("s3cret")
    with pytest.raises(StatementError) as missing:
        read_statement(pdf, None, CATEGORIES)
    assert missing.value.code == "PASSWORD_REQUIRED"
    with pytest.raises(StatementError) as wrong:
        read_statement(pdf, "nope", CATEGORIES)
    assert wrong.value.code == "WRONG_PASSWORD"


def test_sbi_style_named_dates_across_two_pages():
    result = read_statement(pdf_factory.sbi_style(), None, CATEGORIES)

    assert result.bank == "State Bank of India"
    assert result.opening_balance_minor == 5_000_00
    assert result.closing_balance_minor == 3_820_00
    assert result.checks.reconciled is True
    assert [(t.occurred_on, t.direction, t.amount_minor) for t in result.transactions] == [
        (date(2026, 11, 3), "DEBIT", 180_00),
        (date(2026, 11, 4), "CREDIT", 1_500_00),
        (date(2026, 11, 6), "DEBIT", 2_500_00),
    ]
    assert result.transactions[0].suggested_category == "Cafes & snacks"
    assert result.transactions[2].suggested_category == "Insurance"


def test_single_amount_column_with_dr_cr_markers():
    result = read_statement(pdf_factory.single_amount_column(), None, CATEGORIES)

    assert result.bank == "Kotak Mahindra Bank"
    assert result.opening_balance_minor == 10_000_00
    assert result.closing_balance_minor == 9_360_00
    assert result.checks.reconciled is True
    assert [(t.direction, t.amount_minor, t.merchant) for t in result.transactions] == [
        ("DEBIT", 350_00, "Uber"), ("DEBIT", 410_00, "Uber"), ("CREDIT", 120_00, "Interest")]
    assert result.transactions[2].suggested_category == "Interest & dividends"


def test_no_header_uses_running_balance_for_direction():
    result = read_statement(pdf_factory.no_header(), None, CATEGORIES)

    assert [(t.direction, t.amount_minor) for t in result.transactions] == [
        ("DEBIT", 300_00), ("CREDIT", 1_000_00), ("DEBIT", 200_00)]
    assert result.checks.reconciled is True


def test_only_suggests_categories_the_user_has():
    result = read_statement(pdf_factory.hdfc_style(), None, ["Groceries"])
    assert {t.suggested_category for t in result.transactions} == {"Groceries", None}


def test_scanned_pdf_is_rejected_clearly():
    with pytest.raises(StatementError) as error:
        read_statement(pdf_factory.scanned(), None, CATEGORIES)
    assert error.value.code == "SCANNED_PDF"


def test_not_a_pdf():
    with pytest.raises(StatementError) as error:
        read_statement(b"hello, not a pdf", None, CATEGORIES)
    assert error.value.code == "NOT_A_PDF"


def test_icici_style_ruled_table_with_rows_split_by_lines_only():
    categories = CATEGORIES + ["Flights & trains", "EMI & loans", "Credit card bill", "Between my accounts",
                               "Mobile recharge"]
    result = read_statement(pdf_factory.icici_style(), None, categories)

    assert result.bank == "ICICI Bank"  # not HDFC or SBI, which only appear in narrations
    assert result.account_masked == "XXXX4567"
    assert (result.period_from, result.period_to) == (date(2026, 11, 15), date(2026, 12, 14))
    assert result.opening_balance_minor == 39_865_41  # worked out from the first row
    assert result.closing_balance_minor == 32_083_41
    assert result.checks.reconciled is True
    assert [(t.occurred_on.day, t.direction, t.amount_minor, t.merchant, t.suggested_category)
            for t in result.transactions] == [
        (15, "DEBIT", 722_00, "Swiggy", "Food delivery"),
        (16, "DEBIT", 1_240_00, "IRCTC", "Flights & trains"),
        (18, "DEBIT", 2_000_00, "EarlySalary", "EMI & loans"),  # not "Mobile recharge" from AIRTEL PAY
        (20, "CREDIT", 1_180_00, "IRCTC", "Refunds & cashback"),
        (25, "DEBIT", 5_000_00, "Credit card bill", "Credit card bill"),
    ]
    # The remarks' first line sits above the date line in the PDF; it still belongs to this row.
    assert result.transactions[0].description.startswith("SWIGGY INS UPI/SWIGGY INS/")
