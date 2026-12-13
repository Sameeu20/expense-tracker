"""
Reads transactions out of a text-based bank statement without any AI.

Indian bank statements share one shape: a table whose rows start with a date, then a narration, then
withdrawal, deposit and balance columns. The parser finds the table's header to learn where each column
sits on the page, then reads every row that starts with a date. When a column is ambiguous, the running
balance settles it: if the balance went down by the amount, it was a withdrawal.
"""

import re
from dataclasses import dataclass, field
from datetime import date

from .pdf_text import Line, StatementError, Table, Word

MONTHS = {m: i for i, m in enumerate(
    ["jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"], start=1)}
MONTHS["sept"] = 9

NUMERIC_DATE = re.compile(r"^(\d{1,2})[/\-.](\d{1,2})[/\-.](\d{2}|\d{4})$")
NAMED_DATE = re.compile(r"^(\d{1,2})[/\-. ]?([A-Za-z]{3,4})[/\-. ]?(\d{2}|\d{4})$")
DAY = re.compile(r"^\d{1,2}$")
YEAR = re.compile(r"^(\d{2}|\d{4})$")
AMOUNT = re.compile(r"^(?:₹|INR|Rs\.?)?(-)?((?:\d{1,3}(?:,\d{2,3})+|\d+)\.\d{2})(?:\(?(Cr|Dr|CR|DR|cr|dr)\)?)?$")
DR_CR = re.compile(r"^\(?(Cr|Dr|CR|DR|cr|dr)\.?\)?$")

DEBIT_HEADERS = ("withdrawal", "withdrawals", "debit", "debits", "dr", "paid", "out")
CREDIT_HEADERS = ("deposit", "deposits", "credit", "credits", "cr", "received", "in")
BALANCE_HEADERS = ("balance", "bal")
AMOUNT_HEADERS = ("amount", "amt")

OPENING = re.compile(r"opening\s*balance|balance\s*b/?f|brought\s*forward|balance\s*forward", re.I)
CLOSING = re.compile(r"closing\s*balance|balance\s*c/?f|carried\s*forward", re.I)
NOISE = re.compile(
    r"^(page\s*\d|statement\s*summary|total|grand\s*total|generated|this\s*is\s*a\s*computer|"
    r"registered\s*office|abbreviation|\*|note|please|for\s*any|call\s*us|end\s*of\s*statement)", re.I)
CREDIT_HINTS = re.compile(
    r"\b(salary|sal\b|refund|reversal|rev\b|cashback|interest\s*(paid|credit)|int\.?\s*pd|dividend|"
    r"deposit|neft\s*cr|imps\s*cr|by\s*transfer|credit)\b", re.I)

BANKS = [
    (re.compile(r"\bhdfc\s*bank\b", re.I), "HDFC Bank"),
    (re.compile(r"state\s*bank\s*of\s*india|\bsbi\b", re.I), "State Bank of India"),
    (re.compile(r"\bicici\s*bank\b", re.I), "ICICI Bank"),
    (re.compile(r"\baxis\s*bank\b", re.I), "Axis Bank"),
    (re.compile(r"\bkotak\b", re.I), "Kotak Mahindra Bank"),
    (re.compile(r"\byes\s*bank\b", re.I), "Yes Bank"),
    (re.compile(r"\bidfc\s*first\b", re.I), "IDFC FIRST Bank"),
    (re.compile(r"\bbank\s*of\s*baroda\b", re.I), "Bank of Baroda"),
    (re.compile(r"\bpunjab\s*national\s*bank\b|\bpnb\b", re.I), "Punjab National Bank"),
    (re.compile(r"\bcanara\s*bank\b", re.I), "Canara Bank"),
    (re.compile(r"\bunion\s*bank\b", re.I), "Union Bank of India"),
    (re.compile(r"\bindusind\b", re.I), "IndusInd Bank"),
    (re.compile(r"\bfederal\s*bank\b", re.I), "Federal Bank"),
]
ACCOUNT = re.compile(r"(?:a/?c|account)\s*(?:no\.?|number|#)?\s*[:\-]?\s*([Xx*\d][Xx*\d \-]{5,24}\d)", re.I)
LONG_DATE = re.compile(r"^([A-Za-z]{3,9})\.?\s+(\d{1,2}),?\s+(\d{4})$")
PERIOD_LONG = re.compile(
    r"([A-Za-z]{3,9}\.?\s+\d{1,2},?\s+\d{4})\s*(?:-|to|till)\s*([A-Za-z]{3,9}\.?\s+\d{1,2},?\s+\d{4})", re.I)
PERIOD = re.compile(r"(?:from|period|statement\s*(?:for|period))\s*:?\s*(.{6,12}?)\s*(?:to|till|-)\s*:?\s*(.{6,12}?)(?:\s|$)",
                    re.I)


def _year(text: str) -> int:
    y = int(text)
    return y + 2000 if y < 100 else y


def parse_date_text(text: str) -> date | None:
    text = text.strip().rstrip(",")
    try:
        if m := NUMERIC_DATE.match(text):
            return date(_year(m.group(3)), int(m.group(2)), int(m.group(1)))
        if (m := NAMED_DATE.match(text)) and m.group(2).lower() in MONTHS:
            return date(_year(m.group(3)), MONTHS[m.group(2).lower()], int(m.group(1)))
        if (m := LONG_DATE.match(text)) and m.group(1).lower()[:3] in MONTHS:
            month = MONTHS.get(m.group(1).lower()[:4]) or MONTHS[m.group(1).lower()[:3]]
            return date(int(m.group(3)), month, int(m.group(2)))
    except ValueError:
        return None
    return None


def date_at(words: tuple[Word, ...], i: int) -> tuple[date, int] | None:
    """A date starting at words[i], and how many words it used ("05 Nov 2026" is three)."""
    if i >= len(words):
        return None
    if d := parse_date_text(words[i].text):
        return d, 1
    if (i + 2 < len(words) and DAY.match(words[i].text) and words[i + 1].text.lower().rstrip(".,") in MONTHS
            and YEAR.match(words[i + 2].text.rstrip(","))):
        try:
            return date(_year(words[i + 2].text.rstrip(",")), MONTHS[words[i + 1].text.lower().rstrip(".,")],
                        int(words[i].text)), 3
        except ValueError:
            return None
    return None


def to_minor(text: str) -> int:
    return int(round(float(text.replace(",", "")) * 100))


@dataclass
class Amount:
    minor: int
    center: float
    marker: str | None  # "CR" or "DR" when printed next to the number


@dataclass
class Columns:
    debit: float | None = None
    credit: float | None = None
    balance: float | None = None
    amount: float | None = None
    description_x: float | None = None
    # Where the narration column ends: the reference or value-date column that follows it, if any.
    description_end: float | None = None

    def in_description(self, w: Word) -> bool:
        return self.description_end is None or w.x0 < self.description_end - 2

    @property
    def known(self) -> bool:
        return self.balance is not None or self.debit is not None or self.amount is not None

    def nearest(self, x: float) -> str | None:
        options = {k: v for k, v in (("debit", self.debit), ("credit", self.credit),
                                      ("balance", self.balance), ("amount", self.amount)) if v is not None}
        if not options:
            return None
        return min(options, key=lambda k: abs(options[k] - x))


@dataclass
class RawRow:
    occurred_on: date
    description_words: list[str]
    amounts: list[Amount]
    page: int
    extra_lines: int = 0
    # Filled in by resolve():
    amount_minor: int | None = None
    direction: str | None = None
    balance_minor: int | None = None
    confidence: float = 1.0
    issues: list[str] = field(default_factory=list)
    cols: "Columns | None" = None

    @property
    def description(self) -> str:
        return re.sub(r"\s+", " ", " ".join(self.description_words)).strip()


@dataclass
class ParsedStatement:
    rows: list[RawRow]
    bank: str | None
    account_masked: str | None
    period_from: date | None
    period_to: date | None
    opening_minor: int | None
    closing_minor: int | None
    warnings: list[str]


def _header_columns(line: Line) -> Columns | None:
    """Recognises a table header such as 'Date Narration Chq./Ref.No. Withdrawal Amt. Deposit Amt. Closing Balance'."""
    cols = Columns()
    for w in line.words:
        t = w.text.lower().strip(".():")
        if t in BALANCE_HEADERS:
            cols.balance = w.center
        elif t in ("withdrawal", "withdrawals", "debit", "debits"):
            cols.debit = w.center
        elif t in ("deposit", "deposits", "credit", "credits"):
            cols.credit = w.center
        elif t in AMOUNT_HEADERS and cols.amount is None:
            cols.amount = w.center
        elif t in ("narration", "description", "particulars", "details", "remarks", "transaction"):
            cols.description_x = cols.description_x or w.x0
        elif t.startswith(("chq", "cheque", "ref", "value")) and cols.description_x is not None:
            cols.description_end = cols.description_end or w.x0
    has_date = any(w.text.lower().startswith(("date", "txn", "tran", "value")) for w in line.words)
    if not has_date or cols.balance is None and cols.debit is None:
        return None
    # "Withdrawal Amt." puts "Amt" under the debit column; that's not a separate amount column.
    if cols.debit is not None or cols.credit is not None:
        cols.amount = None
    return cols


def _trailing_amounts(words: tuple[Word, ...], start: int) -> tuple[list[Amount], int]:
    """Amount tokens at the end of a row, right to left, and the index where the narration stops."""
    amounts: list[Amount] = []
    end = len(words)
    pending_marker: str | None = None
    i = len(words) - 1
    while i >= start:
        text = words[i].text
        if DR_CR.match(text):
            pending_marker = text.strip("().").upper()
            i -= 1
            continue
        m = AMOUNT.match(text)
        if not m:
            break
        minor = to_minor(m.group(2)) * (-1 if m.group(1) else 1)
        marker = (m.group(3) or pending_marker or "").upper() or None
        amounts.append(Amount(minor, words[i].center, marker))
        pending_marker = None
        end = i
        i -= 1
    amounts.reverse()
    return amounts, end


def _signed_balance(a: Amount) -> int:
    return -abs(a.minor) if a.marker == "DR" or a.minor < 0 else abs(a.minor)


def _assign(row: RawRow, cols: Columns | None) -> tuple[int | None, str | None, int | None]:
    """(amount, direction, balance) from where each number sits, before checking the running balance."""
    amounts = row.amounts
    debit = credit = amount = balance = None
    direction = None
    if cols and cols.known:
        for a in amounts:
            slot = cols.nearest(a.center)
            if slot == "balance" and balance is None:
                balance = a
            elif slot == "debit":
                debit = a
            elif slot == "credit":
                credit = a
            elif slot == "amount":
                amount = a
    else:
        if len(amounts) >= 2:
            balance = amounts[-1]
            rest = [a for a in amounts[:-1] if a.minor != 0]
            amount = rest[-1] if rest else None
        elif amounts:
            amount = amounts[0]
    if debit is not None and debit.minor != 0 and (credit is None or credit.minor == 0):
        amount, direction = debit, "DEBIT"
    elif credit is not None and credit.minor != 0 and (debit is None or debit.minor == 0):
        amount, direction = credit, "CREDIT"
    if amount is not None and direction is None and amount.marker in ("CR", "DR"):
        direction = "CREDIT" if amount.marker == "CR" else "DEBIT"
    if amount is not None and direction is None and amount.minor < 0:
        direction = "DEBIT"
    return (abs(amount.minor) if amount is not None else None, direction,
            _signed_balance(balance) if balance is not None else None)


def resolve(rows: list[RawRow], cols_by_row: list[Columns | None], opening: int | None) -> None:
    """Fills amount, direction and balance on every row, using the running balance to settle doubts."""
    previous = opening
    for row, cols in zip(rows, cols_by_row):
        amount, direction, balance = _assign(row, cols)
        if previous is not None and balance is not None:
            delta = balance - previous
            if amount is None and delta != 0:
                amount = abs(delta)
            if amount is not None and abs(delta) == amount and delta != 0:
                implied = "CREDIT" if delta > 0 else "DEBIT"
                if direction is not None and direction != implied:
                    row.issues.append("Column and running balance disagree; used the balance.")
                    row.confidence = min(row.confidence, 0.8)
                direction = implied
            elif amount is not None:
                row.issues.append("Running balance doesn't add up for this row.")
                row.confidence = min(row.confidence, 0.6)
        if direction is None and amount is not None:
            direction = "CREDIT" if CREDIT_HINTS.search(row.description) else "DEBIT"
            row.issues.append("Couldn't tell if money came in or went out; guessed from the description.")
            row.confidence = min(row.confidence, 0.5)
        row.amount_minor, row.direction, row.balance_minor = amount, direction, balance
        if balance is not None:
            previous = balance
        elif previous is not None and amount is not None and direction is not None:
            previous = previous + amount if direction == "CREDIT" else previous - amount


def _first_amount(words: tuple[Word, ...]) -> Amount | None:
    for i, w in enumerate(words):
        if m := AMOUNT.match(w.text):
            marker = m.group(3)
            if not marker and i + 1 < len(words) and DR_CR.match(words[i + 1].text):
                marker = words[i + 1].text.strip("().")
            return Amount(to_minor(m.group(2)) * (-1 if m.group(1) else 1), w.center,
                          marker.upper() if marker else None)
    return None


def _all_amounts(words: tuple[Word, ...]) -> list[Amount]:
    return [Amount(to_minor(m.group(2)), w.center, (m.group(3) or "").upper() or None)
            for w in words if (m := AMOUNT.match(w.text))]


def _after_keyword(words: tuple[Word, ...], pattern: re.Pattern) -> tuple[Word, ...]:
    for j in range(len(words)):
        if pattern.search(" ".join(w.text for w in words[:j + 1])):
            return words[j + 1:]
    return ()


def _summary_balances(lines: list[Line]) -> tuple[int | None, int | None]:
    """Opening and closing balances printed outside the transaction table."""
    opening = closing = None
    for i, line in enumerate(lines):
        if date_at(line.words, 0):
            continue
        text = line.text
        if OPENING.search(text) and opening is None:
            if (a := _first_amount(_after_keyword(line.words, OPENING))) is not None:
                opening = _signed_balance(a)
            elif i + 1 < len(lines):
                # Summary tables: "Opening Balance  Dr Count  Cr Count  Debits  Credits  Closing Bal", then values.
                values = _all_amounts(lines[i + 1].words)
                if len(values) >= 3:
                    opening = _signed_balance(values[0])
                    if "closing" in text.lower():
                        closing = _signed_balance(values[-1])
        if CLOSING.search(text):
            if (a := _first_amount(_after_keyword(line.words, CLOSING))) is not None:
                closing = _signed_balance(a)
    return opening, closing


def _metadata(lines: list[Line]) -> tuple[str | None, str | None, date | None, date | None]:
    head = "\n".join(line.text for line in lines[:60])
    # The bank's own name is printed above the transactions; narrations below name other banks.
    first_row = next((i for i, line in enumerate(lines[:60]) if date_at(line.words, 0) or
                      (len(line.words) > 1 and line.words[0].text.isdigit() and date_at(line.words, 1))), 60)
    top = "\n".join(line.text for line in lines[:first_row])
    bank = next((name for pattern, name in BANKS if pattern.search(top)), None) or \
        next((name for pattern, name in BANKS if pattern.search(head)), None)
    account = None
    if m := ACCOUNT.search(head):
        digits = re.sub(r"[^0-9Xx*]", "", m.group(1))
        if len(digits) >= 6:
            account = "XXXX" + digits[-4:]
    period_from = period_to = None
    for line in lines[:60]:
        if m := PERIOD_LONG.search(line.text):
            a, b = parse_date_text(m.group(1)), parse_date_text(m.group(2))
            if a and b and a <= b:
                period_from, period_to = a, b
                break
        if m := PERIOD.search(line.text):
            a, b = parse_date_text(m.group(1).replace(" ", "-")), parse_date_text(m.group(2).replace(" ", "-"))
            if a and b and a <= b:
                period_from, period_to = a, b
                break
    return bank, account, period_from, period_to


# Ruled tables -----------------------------------------------------------------------------------------------
# Synthetic column positions: a table cell already tells us which column a number is in.
TABLE_COLUMNS = Columns(debit=100.0, credit=200.0, balance=300.0)
TABLE_AMOUNT_COLUMNS = Columns(amount=150.0, balance=300.0)


@dataclass
class _TableLayout:
    width: int
    date: int
    description: int | None
    debit: int | None = None
    credit: int | None = None
    amount: int | None = None
    balance: int | None = None
    marker: int | None = None  # a separate "Dr/Cr" column next to a single amount column


def _cell(row: tuple[str | None, ...], i: int | None) -> str:
    if i is None or i >= len(row) or row[i] is None:
        return ""
    return row[i].strip()


def _flat(text: str) -> str:
    return re.sub(r"\s+", " ", text.replace("\n", " ")).strip().lower()


def _table_layout(row: tuple[str | None, ...]) -> _TableLayout | None:
    """Recognises a header row such as 'S No. | Transaction Date | Cheque Number | Remarks | Withdrawal | Deposit |
    Balance' and remembers which column holds what."""
    heads = [_flat(c or "") for c in row]
    date = value_date = description = debit = credit = amount = balance = marker = None
    for i, h in enumerate(heads):
        if not h:
            continue
        if "date" in h:
            if "value" in h:
                value_date = i if value_date is None else value_date
            elif date is None:
                date = i
        elif any(k in h for k in ("narration", "description", "particulars", "remarks", "details")):
            description = description if description is not None else i
        elif "balance" in h:
            balance = i
        elif any(k in h for k in ("withdrawal", "debit")) or h in ("dr", "paid out"):
            debit = i
        elif any(k in h for k in ("deposit", "credit")) or h in ("cr", "paid in"):
            credit = i
        elif "amount" in h or h == "amt":
            amount = i
        elif h in ("dr/cr", "cr/dr", "type", "dr / cr"):
            marker = i
    date = date if date is not None else value_date
    if date is None or (balance is None and debit is None and amount is None):
        return None
    return _TableLayout(len(row), date, description, debit, credit, amount, balance, marker)


def _cell_amount(text: str, center: float, marker: str | None = None) -> Amount | None:
    """The number in an amount cell. Text from a long narration can spill into the cell on another line, so each
    line is tried on its own."""
    for line in [text.replace(" ", "")] + text.split("\n"):
        line = line.replace("\n", "").replace(" ", "")
        if line and (m := AMOUNT.match(line)):
            found = (m.group(3) or marker or "").upper() or None
            return Amount(to_minor(m.group(2)) * (-1 if m.group(1) else 1), center, found)
    return None


def _cell_date(text: str) -> date | None:
    first = text.split("\n")[0].strip()
    if d := parse_date_text(first):
        return d
    words = tuple(Word(t, 0, 0) for t in first.replace(",", " ").split())
    found = date_at(words, 0)
    return found[0] if found else None


def parse_tables(tables: list[Table]) -> tuple[list[RawRow], int | None]:
    """Rows from ruled tables, and an opening balance if the table has an opening row. Tables after the first
    often repeat the header on each page; when they don't, the last header seen is reused."""
    rows: list[RawRow] = []
    opening: int | None = None
    layout: _TableLayout | None = None
    for table in tables:
        for raw in table.rows:
            if (found := _table_layout(raw)) is not None:
                layout = found
                continue
            if layout is None or len(raw) != layout.width:
                continue
            when = _cell_date(_cell(raw, layout.date))
            description = _cell(raw, layout.description)
            flat = " ".join(description.split())
            if when is None:
                if OPENING.search(" ".join(c or "" for c in raw)) and layout.balance is not None:
                    if (a := _cell_amount(_cell(raw, layout.balance), 300.0)) is not None and opening is None:
                        opening = _signed_balance(a)
                continue
            marker = _cell(raw, layout.marker).upper().strip(".") or None
            amounts = [a for a in (
                _cell_amount(_cell(raw, layout.debit), 100.0),
                _cell_amount(_cell(raw, layout.credit), 200.0),
                _cell_amount(_cell(raw, layout.amount), 150.0, marker if marker in ("CR", "DR") else None),
                _cell_amount(_cell(raw, layout.balance), 300.0),
            ) if a is not None]
            if OPENING.search(flat):
                if amounts and opening is None:
                    opening = _signed_balance(amounts[-1])
                continue
            if CLOSING.search(flat) or not any(a.center != 300.0 for a in amounts):
                continue
            # A narration wrapped inside its cell: join the pieces with spaces.
            rows.append(RawRow(when, flat.split(" ") if flat else [], amounts, table.page))
            rows[-1].cols = TABLE_AMOUNT_COLUMNS if layout.amount is not None and layout.debit is None \
                else TABLE_COLUMNS
    return rows, opening


def parse_statement(lines: list[Line], tables: list[Table] | None = None) -> ParsedStatement:
    if not lines:
        raise StatementError("NO_TRANSACTIONS", "We couldn't find any text in this PDF.")
    bank, account, period_from, period_to = _metadata(lines)
    opening, closing = _summary_balances(lines)

    rows: list[RawRow] = []
    cols_by_row: list[Columns | None] = []
    table_rows, table_opening = parse_tables(tables or [])
    if table_rows:
        rows = table_rows
        cols_by_row = [r.cols for r in table_rows]
        opening = opening if opening is not None else table_opening
        lines = []  # the table already has every row; don't read them twice from the text
    cols: Columns | None = None
    current: RawRow | None = None
    for line in lines:
        header = _header_columns(line)
        if header:
            cols, current = header, None
            continue
        words = line.words
        found = date_at(words, 0)
        if found:
            when, used = found
            i = used
            # A second date right after the first is the value date; skip it.
            if (second := date_at(words, i)) is not None:
                i += second[1]
            amounts, end = _trailing_amounts(words, i)
            description = [w.text for w in words[i:end] if cols is None or cols.in_description(w)]
            text = " ".join(description)
            if OPENING.search(text):
                if amounts and opening is None:
                    opening = _signed_balance(amounts[-1])
                current = None
                continue
            if CLOSING.search(text):
                if amounts:
                    closing = _signed_balance(amounts[-1])
                current = None
                continue
            if not amounts:
                current = None
                continue
            current = RawRow(when, description, amounts, line.page)
            rows.append(current)
            cols_by_row.append(cols)
            continue
        # Narrations often wrap onto the next lines. Keep those words, but stop at footers and summaries.
        if current is None or line.page != current.page or NOISE.match(line.text) or current.extra_lines >= 3:
            current = None
            continue
        if _trailing_amounts(words, 0)[0] or OPENING.search(line.text) or CLOSING.search(line.text):
            current = None
            continue
        if cols and cols.description_x is not None and words[0].x0 + 2 < cols.description_x - 40:
            current = None
            continue
        current.description_words.extend(w.text for w in words if cols is None or cols.in_description(w))
        current.extra_lines += 1

    if not rows:
        raise StatementError(
            "NO_TRANSACTIONS",
            "We couldn't find a transaction table in this statement. It may use a layout we don't read yet.")

    warnings: list[str] = []
    if opening is None:
        # Work back from the first row: its balance before the transaction is the opening balance.
        first_amount, first_direction, first_balance = _assign(rows[0], cols_by_row[0])
        if first_amount is not None and first_direction is not None and first_balance is not None:
            opening = first_balance - first_amount if first_direction == "CREDIT" else first_balance + first_amount
            warnings.append("No opening balance printed; worked it out from the first transaction.")
    resolve(rows, cols_by_row, opening)
    if closing is None and rows[-1].balance_minor is not None:
        closing = rows[-1].balance_minor
    if period_from is None:
        period_from = min(r.occurred_on for r in rows)
        period_to = max(r.occurred_on for r in rows)
    rows = [r for r in rows if r.amount_minor]
    return ParsedStatement(rows, bank, account, period_from, period_to, opening, closing, warnings)
