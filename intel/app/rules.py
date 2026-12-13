"""
Plain rules that turn a bank narration into a merchant name, a payment method and a suggested category.

Narrations look like "UPI/412345678901/SWIGGY LIMITED/swiggy@icici/Payment" or
"POS 437748XXXXXX1234 DMART AVENUE SUPE". The rules strip reference numbers and bank codes and keep the
part a person would recognise. Category suggestions only ever name a category the user actually has.
"""

import re

PAYMENT_METHODS = [
    (re.compile(r"\bupi\b|@[a-z]{2,}\b", re.I), "UPI"),
    (re.compile(r"\b(pos|ecom|card|visa|mastercard|rupay|debit\s*card|vps|vpcs)\b", re.I), "CARD"),
    (re.compile(r"\b(atm|atw|nwd|cash\s*w(ith)?d(rawal)?|cash\s*dep)\b", re.I), "CASH"),
    (re.compile(r"\b(neft|imps|rtgs|net\s*banking|netbanking|nach|ach|ecs|si\b|bill\s*pay|billpay|ib\b)", re.I),
     "NET_BANKING"),
    (re.compile(r"\b(paytm\s*wallet|amazon\s*pay\s*wallet|mobikwik|freecharge|wallet)\b", re.I), "WALLET"),
]

# Words that carry no meaning for a person reading the merchant name.
NOISE_WORDS = {
    "upi", "pos", "ecom", "neft", "imps", "rtgs", "nach", "ach", "ecs", "ib", "mb", "inb", "billpay", "bil",
    "payment", "paymen", "pay", "txn", "transfer", "trf", "to", "from", "by", "cr", "dr", "ref", "no", "via",
    "india", "pvt", "private", "ltd", "limited", "llp", "inc", "co", "the", "and", "collect", "request",
    "paid", "sent", "using", "debit", "credit", "card", "visa", "rupay", "mastercard", "purchase", "p2a", "p2m",
    "atw", "nwd", "vps", "vpcs", "online", "services", "service", "technologies", "tech", "retail",
    "bil", "onl", "com", "www", "tp", "d", "si", "mmt", "ecs", "nfs", "ach", "dr.", "cr.", "inft", "mob", "achdr", "achcr", "nachdr",
}
# Narrations that name a kind of bank entry rather than a merchant.
SPECIAL_MERCHANTS = [
    (re.compile(r"\b(atm|atw|nwd|cash\s*w(ith)?d(rawal)?)\b", re.I), "ATM withdrawal"),
    (re.compile(r"\bcash\s*dep(osit)?\b|\bcdm\b", re.I), "Cash deposit"),
    (re.compile(r"\bint(erest)?\.?\s*(pd|paid|cr|credit)\b|\binterest\b", re.I), "Interest"),
    (re.compile(r"\b(chgs|charges|sms\s*alert|annual\s*fee|amc|gst\b|penal)", re.I), "Bank charges"),
]
# Well-known merchants, matched on the narration. Several banks cut UPI names to 10 characters
# ("INDIAN RAI", "CRED WALLE"), so the patterns accept those cut-off forms too.
KNOWN_MERCHANTS = [
    (re.compile(r"\bamazon\s*(ind|india|pay|seller|retail)|\bamazon\b", re.I), "Amazon"),
    (re.compile(r"\brfnd\s*indian|\birctc\b|\bindian\s*rai", re.I), "IRCTC"),
    (re.compile(r"\bcred\s*(walle|club|\b)|\bcredpay", re.I), "CRED"),
    (re.compile(r"\bbsnl\b", re.I), "BSNL"),
    (re.compile(r"\bkmrl\b|kochi\s*metro", re.I), "Kochi Metro"),
    (re.compile(r"\bbigtree\b|\bbookmyshow\b", re.I), "BookMyShow"),
    (re.compile(r"\bdistrict\s*m\b|\bdistrict\s*movie", re.I), "District"),
    (re.compile(r"\bsun\s*tv\b", re.I), "Sun TV"),
    (re.compile(r"\bapple\s*medi|apple\s*services|apple\.com", re.I), "Apple"),
    (re.compile(r"\bearly\s*salar", re.I), "EarlySalary"),
    (re.compile(r"\byoutube\b", re.I), "YouTube"),
    (re.compile(r"\bgoogle\s*pla(y|\b)", re.I), "Google Play"),
    (re.compile(r"\bswiggy\b", re.I), "Swiggy"),
    (re.compile(r"\bzomato\b", re.I), "Zomato"),
    (re.compile(r"\bflipkart\b", re.I), "Flipkart"),
    (re.compile(r"\bphonepe\b", re.I), "PhonePe"),
    (re.compile(r"\bcc\s*billpay\b|credit\s*card\s*(bill|payment)", re.I), "Credit card bill"),
]
BANK_CODES = re.compile(r"^(?:[A-Z]{4}0[A-Z0-9]{6}|[A-Z]{4}\d{7})$")  # IFSC codes
REFERENCE = re.compile(r"^[A-Z]{0,4}\d{6,}[A-Z0-9]*$|^\d+$|^X+\d+$|^[0-9X*]{6,}$", re.I)
HANDLE = re.compile(r"@[\w.]+", re.I)

# Merchant or narration keywords to a default category name. The first match that the user has wins.
CATEGORY_RULES: list[tuple[re.Pattern, list[str]]] = [
    (re.compile(r"swiggy|zomato|eatsure|box8|faasos|dominos|domino's|pizza\s*hut|mcdonald|kfc|burger\s*king", re.I),
     ["Food delivery", "Food & dining"]),
    (re.compile(r"starbucks|blue\s*tokai|third\s*wave|chaayos|chai|cafe|coffee|barista|bakery|haldiram", re.I),
     ["Cafes & snacks", "Food & dining"]),
    (re.compile(r"restaurant|dhaba|biryani|\bbiry\b|kitchen|bar\s*&|brewery|hotel\s+\w+\s+restaurant", re.I),
     ["Restaurants", "Food & dining"]),
    (re.compile(r"dmart|d\s*mart|avenue\s*super|bigbasket|big\s*basket|blinkit|zepto|instamart|jiomart|"
                r"more\s*retail|reliance\s*fresh|spencer|nature'?s\s*basket|ratnadeep|grocer|kirana|supermarket",
                re.I), ["Groceries", "Food & dining"]),
    (re.compile(r"\buber\b|\bola\b|olacabs|rapido|blusmart|namma\s*yatri|auto\s*rickshaw|meru", re.I),
     ["Cab & auto", "Transport"]),
    (re.compile(r"metro|kmrl|bmtc|best\s*bus|dtc|ksrtc|msrtc|tsrtc|apsrtc|redbus", re.I), ["Metro & bus", "Transport"]),
    (re.compile(r"fastag|toll|parking|nhai", re.I), ["Parking & tolls", "Transport"]),
    (re.compile(r"petrol|diesel|fuel|indian\s*oil|iocl|bharat\s*petroleum|bpcl|hpcl|hindustan\s*petroleum|"
                r"shell\s*india|nayara", re.I), ["Fuel", "Transport"]),
    (re.compile(r"irctc|indian\s*rai|indigo|air\s*india|vistara|akasa|spicejet|makemytrip|goibibo|cleartrip|ixigo|easemytrip",
                re.I), ["Flights & trains", "Travel"]),
    (re.compile(r"oyo|airbnb|booking\.com|agoda|taj\s*hotels|marriott|treebo|fabhotel", re.I),
     ["Hotels & stays", "Travel"]),
    (re.compile(r"netflix|spotify|prime\s*video|amazon\s*prime|hotstar|jiocinema|jio\s*cinema|sonyliv|zee5|"
                r"youtube|apple\s*medi|google\s*play|google\s*one|icloud|apple\.com|apple\s*services|chatgpt|openai|"
                r"microsoft\s*365|adobe|canva|notion|linkedin\s*premium", re.I), ["Subscriptions", "Entertainment"]),
    (re.compile(r"bookmyshow|bigtree|pvr|inox|cinepolis|district|paytm\s*insider|steam|playstation|xbox", re.I),
     ["Movies & events", "Entertainment"]),
    (re.compile(r"act\s*fibernet|hathway|excitel|broadband|airtel\s*xstream|jiofiber|you\s*broadband", re.I),
     ["Broadband", "Mobile & internet"]),
    (re.compile(r"airtel|jio\b|reliance\s*jio|vodafone|\bvi\b|vodafone\s*idea|bsnl", re.I),
     ["Mobile recharge", "Mobile & internet"]),
    (re.compile(r"tata\s*play|dish\s*tv|sun\s*tv|sun\s*direct|d2h|dth", re.I), ["DTH / cable", "Mobile & internet"]),
    (re.compile(r"electricity|bescom|tneb|tangedco|msedcl|mahadiscom|adani\s*electricity|tata\s*power|bses|"
                r"cesc|tsspdcl|apspdcl|kseb|uppcl|pspcl", re.I), ["Electricity", "Utilities"]),
    (re.compile(r"water\s*(board|bill|supply)|bwssb|jal\s*board|hmwssb", re.I), ["Water", "Utilities"]),
    (re.compile(r"indane|bharatgas|bharat\s*gas|hp\s*gas|lpg|mahanagar\s*gas|igl\b|gas\s*bill", re.I),
     ["Gas / LPG", "Utilities"]),
    (re.compile(r"\brent\b|nobroker|nestaway|landlord|house\s*rent", re.I), ["Rent", "Rent & housing"]),
    (re.compile(r"maintenance|society|mygate|apartment|nobrokerhood", re.I), ["Maintenance", "Rent & housing"]),
    (re.compile(r"myntra|ajio|h&m|zara|uniqlo|westside|pantaloons|max\s*fashion|lifestyle|trends|nykaa\s*fashion|"
                r"bewakoof|snitch|decathlon", re.I), ["Clothing", "Shopping"]),
    (re.compile(r"croma|reliance\s*digital|vijay\s*sales|apple\s*store|samsung|oneplus|mi\s*store|xiaomi", re.I),
     ["Electronics", "Shopping"]),
    (re.compile(r"ikea|pepperfry|urban\s*ladder|home\s*centre|hometown|wakefit|sleepyhead", re.I),
     ["Home & kitchen", "Shopping"]),
    (re.compile(r"amazon|flipkart|meesho|snapdeal|tata\s*cliq|nykaa|purplle|firstcry", re.I), ["Shopping"]),
    (re.compile(r"apollo\s*pharm|pharmeasy|netmeds|1mg|tata\s*1mg|medplus|wellness\s*forever|chemist|pharmacy|"
                r"medical", re.I), ["Medicines", "Health"]),
    (re.compile(r"hospital|clinic|diagnostic|lab|thyrocare|lal\s*path|metropolis|practo|doctor|dental", re.I),
     ["Doctor & tests", "Health"]),
    (re.compile(r"insurance|lic\b|life\s*insurance|hdfc\s*ergo|icici\s*lombard|star\s*health|policybazaar|"
                r"acko|digit\s*insurance|max\s*life|sbi\s*life|tata\s*aig|bajaj\s*allianz", re.I), ["Insurance"]),
    (re.compile(r"school|college|university|tuition|coaching|fees|byju|unacademy|udemy|coursera|vedantu", re.I),
     ["Fees", "Education"]),
    (re.compile(r"salon|spa|parlour|parlor|urban\s*company|barber|grooming", re.I), ["Personal care"]),
    (re.compile(r"\bemi\b|loan|early\s*salar|bajaj\s*fin|home\s*credit|lendingkart|nach.*(fin|loan)", re.I), ["EMI & loans"]),
    (re.compile(r"credit\s*card\s*(bill|payment)|cc\s*payment|card\s*bill|billdesk.*card|cred\b|cred\s*walle|credpay|cc\s*billpay|autopay.*card",
                re.I), ["Credit card bill", "Transfers"]),
    (re.compile(r"zerodha|groww|upstox|kuvera|coin|mutual\s*fund|\bsip\b|ppf|nps|recurring\s*deposit|\brd\b|"
                r"fixed\s*deposit|\bfd\b|indmoney|smallcase", re.I), ["Investments & savings", "Transfers"]),
    (re.compile(r"donation|charity|temple|church|mosque|gurudwara|ketto|giveindia|milaap", re.I),
     ["Gifts & donations"]),
]
CREDIT_RULES: list[tuple[re.Pattern, list[str]]] = [
    (re.compile(r"salary|sal\b|payroll|\bsal\s", re.I), ["Salary", "Income"]),
    (re.compile(r"interest|int\.?\s*pd|int\s*cr|dividend|\bdiv\b", re.I), ["Interest & dividends", "Income"]),
    (re.compile(r"refund|rfnd|reversal|cashback|cash\s*back|\brev\b|chargeback", re.I), ["Refunds & cashback", "Income"]),
]
CARD_BILL = re.compile(r"cc\s*billpay|credit\s*card\s*(bill|payment)|card\s*bill", re.I)
SELF_TRANSFER = re.compile(r"\bself\b|own\s*account|sweep|to\s*fd|fd\s*booking", re.I)


def payment_method(narration: str) -> str:
    for pattern, method in PAYMENT_METHODS:
        if pattern.search(narration):
            return method
    return "OTHER"


def _clean_token(token: str) -> str:
    return token.strip(" .,:;-_*#()[]{}'\"")


def merchant_name(narration: str) -> str | None:
    """The part of the narration a person would recognise, e.g. 'UPI/4123/SWIGGY LIMITED/swiggy@icici' -> 'Swiggy'."""
    for pattern, name in SPECIAL_MERCHANTS + KNOWN_MERCHANTS:
        if pattern.search(narration):
            return name
    text = HANDLE.sub(" ", narration)
    parts = [p for p in re.split(r"[/|\\:]+|-", text) if p.strip()]
    best: str | None = None
    for part in parts:
        words = [_clean_token(w) for w in part.split()]
        kept = [w for w in words
                if w and w.lower() not in NOISE_WORDS and not REFERENCE.match(w) and not BANK_CODES.match(w)
                and any(c.isalpha() for c in w) and (len(w) > 1 or w.isalpha())]
        # "M S HUMANO" is "M/s Humano" (Messrs); the initials say nothing.
        if len(kept) > 2 and [w.lower() for w in kept[:2]] == ["m", "s"]:
            kept = kept[2:]
        if not kept or all(len(w) == 1 for w in kept):
            continue
        candidate = " ".join(kept[:4])
        # Prefer the first part with a real word in it; bank prefixes like "UPI" were already dropped.
        if best is None or (len(best) < 3 <= len(candidate)):
            best = candidate
        if len(best) >= 3:
            break
    if not best:
        return None
    return " ".join(w.upper() if len(w) == 1 else w.capitalize() for w in best.split())[:80]


def suggest_category(narration: str, merchant: str | None, direction: str, available: list[str]) -> str | None:
    """A category the user has, picked by keyword rules; None when nothing fits."""
    if not available:
        return None
    lookup = {name.lower(): name for name in available}
    haystack = f"{merchant or ''} {narration}"

    def first_available(names: list[str]) -> str | None:
        for name in names:
            if name.lower() in lookup:
                return lookup[name.lower()]
        return None

    rules = CREDIT_RULES if direction == "CREDIT" else CATEGORY_RULES
    # The merchant name decides first: narrations also name payment apps and banks ("AIRTEL PAY", "YesBank")
    # that would otherwise pull in the wrong category.
    for text in (merchant or "", haystack):
        if text is haystack and SELF_TRANSFER.search(haystack) and not CARD_BILL.search(haystack):
            if found := first_available(["Between my accounts", "Transfers"]):
                return found
        for pattern, names in rules:
            if text and pattern.search(text) and (found := first_available(names)):
                return found
    return None
