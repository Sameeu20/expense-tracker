"""Turns a PDF into positioned text lines. Nothing here guesses: it only reads what the PDF contains."""

import io
from dataclasses import dataclass

import pdfplumber
from pypdf import PdfReader
from pypdf.errors import FileNotDecryptedError, PdfReadError


class StatementError(Exception):
    """A problem the user can act on. `code` is stable for the API; `message` is shown to people."""

    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code
        self.message = message


@dataclass(frozen=True)
class Word:
    text: str
    x0: float
    x1: float

    @property
    def center(self) -> float:
        return (self.x0 + self.x1) / 2


@dataclass(frozen=True)
class Line:
    page: int
    top: float
    words: tuple[Word, ...]

    @property
    def text(self) -> str:
        return " ".join(w.text for w in self.words)


@dataclass(frozen=True)
class Table:
    """A ruled table as the PDF draws it: cells split by its own lines, so wrapped text stays in its cell."""
    page: int
    rows: tuple[tuple[str | None, ...], ...]


@dataclass(frozen=True)
class Document:
    lines: list[Line]
    tables: list[Table]


def _check_password(data: bytes, password: str | None) -> None:
    try:
        reader = PdfReader(io.BytesIO(data))
    except PdfReadError as e:
        raise StatementError("NOT_A_PDF", "This file isn't a readable PDF.") from e
    if not reader.is_encrypted:
        return
    if not password:
        raise StatementError("PASSWORD_REQUIRED", "This statement is password-protected. Enter its password.")
    try:
        if reader.decrypt(password) == 0:
            raise StatementError("WRONG_PASSWORD", "That password didn't open the statement.")
    except FileNotDecryptedError as e:
        raise StatementError("WRONG_PASSWORD", "That password didn't open the statement.") from e


def _group_lines(page_number: int, words: list[dict], tolerance: float = 3.0) -> list[Line]:
    """Words whose tops are within `tolerance` points sit on the same printed line."""
    rows: list[list[dict]] = []
    for w in sorted(words, key=lambda w: (round(w["top"]), w["x0"])):
        if rows and abs(rows[-1][0]["top"] - w["top"]) <= tolerance:
            rows[-1].append(w)
        else:
            rows.append([w])
    lines = []
    for row in rows:
        row.sort(key=lambda w: w["x0"])
        lines.append(Line(page_number, row[0]["top"],
                          tuple(Word(w["text"], float(w["x0"]), float(w["x1"])) for w in row)))
    return lines


def _page_tables(number: int, page, columns: list[float] | None, out: list[Table]) -> list[float] | None:
    """Adds the page's ruled tables to `out` and returns the column edges to use on the next page.

    Some banks (ICICI, for one) draw column lines only around the header and separate rows with horizontal
    lines alone. Then the header's column edges, carried down the page and onto later pages, split the rows."""
    found = page.find_tables()
    for table in found:
        cells = [c for c in table.cells if c]
        xs = sorted({round(c[0], 1) for c in cells} | {round(c[2], 1) for c in cells})
        if len(xs) >= 5:
            columns = xs
    candidates = [tuple(tuple(row) for row in t.extract()) for t in found]
    if columns:
        explicit = page.find_tables({"vertical_strategy": "explicit", "explicit_vertical_lines": columns,
                                     "horizontal_strategy": "lines"})
        rebuilt = [tuple(tuple(row) for row in t.extract()) for t in explicit]
        if sum(len(r) for r in rebuilt) > sum(len(r) for r in candidates):
            candidates = rebuilt
    for rows in candidates:
        if len(rows) >= 2 and max(len(r) for r in rows) >= 4:
            out.append(Table(number, rows))
    return columns


def read_lines(data: bytes, password: str | None, max_pages: int) -> list[Line]:
    return read_document(data, password, max_pages).lines


def read_document(data: bytes, password: str | None, max_pages: int) -> Document:
    """All text lines, page by page and top to bottom, with each word's horizontal position, plus any ruled
    tables."""
    _check_password(data, password)
    try:
        pdf = pdfplumber.open(io.BytesIO(data), password=password or "")
    except Exception as e:  # pdfminer raises several unrelated types for broken files
        raise StatementError("NOT_A_PDF", "This file isn't a readable PDF.") from e
    with pdf:
        if len(pdf.pages) > max_pages:
            raise StatementError("TOO_MANY_PAGES", f"Statements of up to {max_pages} pages are supported.")
        lines: list[Line] = []
        tables: list[Table] = []
        columns: list[float] | None = None
        chars = 0
        for number, page in enumerate(pdf.pages, start=1):
            # x_tolerance keeps "12,345.00" in one word while splitting columns apart.
            words = page.extract_words(x_tolerance=1.5, y_tolerance=2, keep_blank_chars=False, use_text_flow=False)
            chars += sum(len(w["text"]) for w in words)
            lines.extend(_group_lines(number, words))
            columns = _page_tables(number, page, columns, tables)
    if chars < 40 * max(1, len({line.page for line in lines}) or 1):
        raise StatementError(
            "SCANNED_PDF",
            "This looks like a scanned statement (pictures of pages), which isn't supported yet. "
            "Download the statement from net banking as a PDF instead.")
    return Document(lines, tables)
