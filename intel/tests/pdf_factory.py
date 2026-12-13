"""Builds small bank-statement PDFs in the layouts real Indian banks use, for tests. All data is made up."""

import io

from pypdf import PdfReader, PdfWriter
from reportlab.lib.pagesizes import A4
from reportlab.pdfgen import canvas

WIDTH, HEIGHT = A4


def _encrypt(data: bytes, password: str) -> bytes:
    writer = PdfWriter(clone_from=PdfReader(io.BytesIO(data)))
    writer.encrypt(user_password=password, owner_password=password + "-owner", algorithm="AES-256")
    out = io.BytesIO()
    writer.write(out)
    return out.getvalue()


def _new() -> tuple[canvas.Canvas, io.BytesIO]:
    buf = io.BytesIO()
    return canvas.Canvas(buf, pagesize=A4), buf


def hdfc_style(password: str | None = None) -> bytes:
    """Columns: Date | Narration | Chq./Ref.No. | Value Dt | Withdrawal Amt. | Deposit Amt. | Closing Balance.
    Narrations wrap onto a second line; the summary with opening and closing balances is at the end."""
    c, buf = _new()
    c.setFont("Helvetica", 7)
    y = HEIGHT - 40
    c.drawString(40, y, "HDFC BANK Ltd.   Account Statement")
    y -= 12
    c.drawString(40, y, "Account No : 50100123456789   Statement From : 01/11/2026 To : 30/11/2026")
    y -= 20
    cols = {"date": 40, "narr": 80, "ref": 250, "vdt": 320, "wd": 400, "dep": 460, "bal": 520}
    header = [("date", "Date"), ("narr", "Narration"), ("ref", "Chq./Ref.No."), ("vdt", "Value Dt"),
              ("wd", "Withdrawal Amt."), ("dep", "Deposit Amt."), ("bal", "Closing Balance")]
    for key, text in header:
        c.drawString(cols[key], y, text)
    rows = [
        ("01/11/26", ["NEFT CR-HDFC0000123-ACME CORP PVT", "LTD-SALARY NOV"], "N305123", "01/11/26", "", "85,000.00",
         "1,10,000.00"),
        ("02/11/26", ["UPI-SWIGGY-swiggy@icici-ICIC0DC0099-", "412345678901-PAYMENT"], "0000412345678901", "02/11/26",
         "450.00", "", "1,09,550.00"),
        ("05/11/26", ["POS 437748XXXXXX1234 DMART AVENUE", "SUPE"], "0000000000123", "05/11/26", "1,200.50", "",
         "1,08,349.50"),
        ("07/11/26", ["ATW-512345XXXXXX6789-S1ANMU08-MUMBAI"], "0000000000456", "07/11/26", "2,000.00", "",
         "1,06,349.50"),
        ("10/11/26", ["BIL/ONL/000123/NETFLIX COM/NETFLIX"], "0000000000789", "10/11/26", "649.00", "",
         "1,05,700.50"),
        ("15/11/26", ["IMPS-412312341234-RAHUL SHARMA-HDFC-", "RENT NOV"], "0000412312341234", "15/11/26",
         "25,000.00", "", "80,700.50"),
        ("28/11/26", ["UPI-AMAZON-amazon@apl-UTIB0000100-", "412398765432-REFUND"], "0000412398765432", "28/11/26",
         "", "1,299.00", "81,999.50"),
    ]
    y -= 14
    for d, narr, ref, vdt, wd, dep, bal in rows:
        c.drawString(cols["date"], y, d)
        c.drawString(cols["narr"], y, narr[0])
        c.drawString(cols["ref"], y, ref)
        c.drawString(cols["vdt"], y, vdt)
        if wd:
            c.drawRightString(cols["wd"] + 50, y, wd)
        if dep:
            c.drawRightString(cols["dep"] + 50, y, dep)
        c.drawRightString(cols["bal"] + 55, y, bal)
        for extra in narr[1:]:
            y -= 10
            c.drawString(cols["narr"], y, extra)
        y -= 14
    y -= 20
    c.drawString(40, y, "STATEMENT SUMMARY :-")
    y -= 12
    c.drawString(40, y, "Opening Balance   Dr Count   Cr Count   Debits   Credits   Closing Bal")
    y -= 12
    c.drawString(40, y, "25,000.00   5   2   29,299.50   86,299.00   81,999.50")
    c.drawString(40, 30, "Page 1 of 1   This is a computer generated statement")
    c.save()
    data = buf.getvalue()
    return _encrypt(data, password) if password else data


def sbi_style() -> bytes:
    """Columns: Txn Date | Value Date | Description | Ref No./Cheque No. | Debit | Credit | Balance,
    with dates like '3 Nov 2026', across two pages, and the opening balance printed above the table."""
    c, buf = _new()
    c.setFont("Helvetica", 7)
    y = HEIGHT - 40
    c.drawString(40, y, "State Bank of India")
    y -= 12
    c.drawString(40, y, "Account Number : 00000031234567890")
    y -= 12
    c.drawString(40, y, "Opening Balance : 5,000.00")
    y -= 20
    cols = [40, 95, 150, 330, 400, 460, 520]
    for x, text in zip(cols, ["Txn Date", "Value Date", "Description", "Ref No./Cheque No.", "Debit", "Credit",
                              "Balance"]):
        c.drawString(x, y, text)
    rows = [
        ("3 Nov 2026", "TO TRANSFER-UPI/DR/412345678/BLUE TOKAI/YESB", "TRANSFER TO", "180.00", "", "4,820.00"),
        ("4 Nov 2026", "BY TRANSFER-UPI/CR/412345111/PRIYA/SBIN", "TRANSFER FROM", "", "1,500.00",
         "6,320.00"),
        ("6 Nov 2026", "DEBIT-ACHDr ICICI PRU LIFE INSURANCE", "ACH", "2,500.00", "", "3,820.00"),
    ]
    y -= 14
    for i, (d, desc, ref, dr, cr, bal) in enumerate(rows):
        if i == 2:
            c.drawString(40, 30, "Page 1 of 2")
            c.showPage()
            c.setFont("Helvetica", 7)
            y = HEIGHT - 40
            for x, text in zip(cols, ["Txn Date", "Value Date", "Description", "Ref No./Cheque No.", "Debit",
                                      "Credit", "Balance"]):
                c.drawString(x, y, text)
            y -= 14
        c.drawString(cols[0], y, d)
        c.drawString(cols[1], y, d)
        c.drawString(cols[2], y, desc[:42])
        c.drawString(cols[3], y, ref)
        if dr:
            c.drawRightString(cols[4] + 40, y, dr)
        if cr:
            c.drawRightString(cols[5] + 40, y, cr)
        c.drawRightString(cols[6] + 45, y, bal)
        y -= 14
    c.drawString(40, 30, "Page 2 of 2")
    c.save()
    return buf.getvalue()


def single_amount_column() -> bytes:
    """Kotak-style: one Amount column with Dr/Cr next to it, and balances marked Cr."""
    c, buf = _new()
    c.setFont("Helvetica", 7)
    y = HEIGHT - 40
    c.drawString(40, y, "Kotak Mahindra Bank   Period: 01-11-2026 to 30-11-2026")
    y -= 20
    for x, text in [(40, "Date"), (100, "Narration"), (300, "Chq/Ref No"), (400, "Amount"), (480, "Balance")]:
        c.drawString(x, y, text)
    y -= 14
    rows = [
        ("01-11-2026", "OPENING BALANCE", "", "", "10,000.00(Cr)"),
        ("02-11-2026", "UPI/UBER INDIA/412300001111/Ride", "UPI-4123", "350.00(Dr)", "9,650.00(Cr)"),
        ("09-11-2026", "UPI/UBER INDIA/412300002222/Ride", "UPI-4124", "410.00(Dr)", "9,240.00(Cr)"),
        ("20-11-2026", "Int.Pd:1234567890:01-08-2026 to 31-10-2026", "", "120.00(Cr)", "9,360.00(Cr)"),
    ]
    for d, narr, ref, amt, bal in rows:
        c.drawString(40, y, d)
        c.drawString(100, y, narr)
        c.drawString(300, y, ref)
        if amt:
            c.drawRightString(450, y, amt)
        c.drawRightString(540, y, bal)
        y -= 14
    c.drawString(40, y - 10, "Closing Balance 9,360.00")
    c.save()
    return buf.getvalue()


def no_header() -> bytes:
    """No recognisable header: rows are date, narration, amount, balance. Direction comes from the balance."""
    c, buf = _new()
    c.setFont("Helvetica", 8)
    y = HEIGHT - 60
    rows = [("05/11/2026", "UPI ZOMATO ORDER", "300.00", "700.00"),
            ("06/11/2026", "SALARY CREDIT ACME", "1,000.00", "1,700.00"),
            ("07/11/2026", "UPI BLINKIT GROCERY", "200.00", "1,500.00")]
    c.drawString(40, y + 20, "Opening Balance 1,000.00")
    for d, narr, amt, bal in rows:
        c.drawString(40, y, d)
        c.drawString(110, y, narr)
        c.drawRightString(420, y, amt)
        c.drawRightString(520, y, bal)
        y -= 14
    c.save()
    return buf.getvalue()


def scanned() -> bytes:
    """A page with only a drawing on it, like a scan: no text layer."""
    c, buf = _new()
    c.rect(50, 50, 300, 300, fill=1)
    c.save()
    return buf.getvalue()


def icici_style() -> bytes:
    """ICICI net-banking layout: column lines only around the header, rows split by horizontal lines alone,
    a serial number before the date (15.11.2026), remarks wrapped over several lines with the first line printed
    above the date, no opening balance, a 'November 15, 2026 - December 14, 2026' period, and narrations that
    name other banks."""
    c, buf = _new()
    c.setFont("Helvetica", 7)
    c.drawString(60, HEIGHT - 50, "Statement of Transactions in Account no. 000101234567 in INR for the period "
                                  "November 15, 2026 - December 14, 2026")
    c.drawString(400, HEIGHT - 62, "Your Base Branch: ICICI BANK LIMITED, MG ROAD")
    xs = [19, 49, 119, 189, 390, 456, 522, 574]
    top = HEIGHT - 210
    c.setLineWidth(0.5)
    c.line(xs[0], top, xs[-1], top)
    c.line(xs[0], top - 30, xs[-1], top - 30)
    for x in xs:
        c.line(x, top, x, top - 30)
    heads = [("S No.",), ("Transaction", "Date"), ("Cheque Number",), ("Transaction Remarks",),
             ("Withdrawal", "Amount (INR)"), ("Deposit", "Amount (INR)"), ("Balance", "(INR)")]
    for x, lines in zip(xs, heads):
        for i, text in enumerate(lines):
            c.drawString(x + 3, top - 12 - 9 * i, text)
    rows = [
        ("1", "15.11.2026", ["SWIGGY INS", "UPI/SWIGGY INS/XXecom@icici/Paid via S/ICICI", "Bank/631990000001/SMY1"],
         "722.00", "", "39,143.41"),
        ("2", "16.11.2026", ["INDIAN RAI", "UPI/Indian Rai/XX2.ir@sbi/Pay/State Bank/670950000002"],
         "1,240.00", "", "37,903.41"),
        ("3", "18.11.2026", ["EarlySalar", "UPI/EarlySalar/XX.rzp@rxairte/AIRTEL PAY/669203"],
         "2,000.00", "", "35,903.41"),
        ("4", "20.11.2026", ["RFNDIndian", "UPI/RFNDIndian/XX2.ir@sbi/Pay/State Bank/670990000004"],
         "", "1,180.00", "37,083.41"),
        ("5", "25.11.2026", ["Self", "BIL/INFT/FKO7300005/CC BillPay-0004/Self"], "5,000.00", "", "32,083.41"),
    ]
    y = top - 30
    for sno, day, remarks, wd, dep, bal in rows:
        height = 10 * (len(remarks) + 1)
        mid = y - height / 2
        c.drawString(xs[0] + 11, mid, sno)
        c.drawString(xs[1] + 12, mid, day)
        for i, text in enumerate(remarks):
            c.drawString(xs[3] + 3, mid + 5 - 10 * i, text)
        if wd:
            c.drawRightString(xs[5] - 4, mid, wd)
        if dep:
            c.drawRightString(xs[6] - 4, mid, dep)
        c.drawRightString(xs[7] - 4, mid, bal)
        y -= height
        c.line(xs[0], y, xs[-1], y)
    c.save()
    return buf.getvalue()
