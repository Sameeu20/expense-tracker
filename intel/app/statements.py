"""PDF bytes in, checked and labelled transactions out."""

from .config import settings
from .models import ParsedTransaction, StatementChecks, StatementResult
from .pdf_text import StatementError, read_document
from .rules import merchant_name, payment_method, suggest_category
from .statement_parser import parse_statement


def read_statement(data: bytes, password: str | None, categories: list[str]) -> StatementResult:
    if len(data) > settings.max_pdf_bytes:
        raise StatementError("FILE_TOO_LARGE", "Statements up to 15 MB are supported.")
    document = read_document(data, password, settings.max_pages)
    parsed = parse_statement(document.lines, document.tables)

    transactions: list[ParsedTransaction] = []
    for row in parsed.rows:
        description = row.description or "No description"
        merchant = merchant_name(description)
        transactions.append(ParsedTransaction(
            occurred_on=row.occurred_on,
            description=description[:500],
            merchant=merchant,
            amount_minor=row.amount_minor,
            direction=row.direction,
            balance_minor=row.balance_minor,
            payment_method=payment_method(description),
            suggested_category=suggest_category(description, merchant, row.direction, categories),
            confidence=row.confidence,
            issues=row.issues,
        ))

    debits = sum(t.amount_minor for t in transactions if t.direction == "DEBIT")
    credits = sum(t.amount_minor for t in transactions if t.direction == "CREDIT")
    checks = StatementChecks(
        running_balance_breaks=sum(1 for t in transactions if any("Running balance" in i for i in t.issues)),
        rows_needing_review=sum(1 for t in transactions if t.confidence < 0.9),
    )
    if parsed.opening_minor is not None and parsed.closing_minor is not None:
        checks.difference_minor = parsed.opening_minor + credits - debits - parsed.closing_minor
        checks.reconciled = checks.difference_minor == 0

    warnings = list(parsed.warnings)
    if checks.reconciled is False:
        warnings.append("The totals don't add up to the closing balance, so some rows may be missing or misread.")
    return StatementResult(
        bank=parsed.bank,
        account_masked=parsed.account_masked,
        period_from=parsed.period_from,
        period_to=parsed.period_to,
        opening_balance_minor=parsed.opening_minor,
        closing_balance_minor=parsed.closing_minor,
        total_debits_minor=debits,
        total_credits_minor=credits,
        transactions=transactions,
        checks=checks,
        warnings=warnings,
    )
