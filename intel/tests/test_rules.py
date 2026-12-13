import pytest

from app.rules import merchant_name, payment_method, suggest_category

ALL = ["Food delivery", "Groceries", "Cab & auto", "Fuel", "Broadband", "Mobile recharge", "Salary",
       "Credit card bill", "Between my accounts", "Subscriptions", "Electricity"]


@pytest.mark.parametrize("narration, merchant", [
    ("UPI-SWIGGY-swiggy@icici-ICIC0DC0099-412345678901-PAYMENT", "Swiggy"),
    ("POS 437748XXXXXX1234 DMART AVENUE SUPE", "Dmart Avenue Supe"),
    ("ATW-512345XXXXXX6789-S1ANMU08-MUMBAI", "ATM withdrawal"),
    ("BIL/ONL/000123/NETFLIX COM/NETFLIX", "Netflix"),
    ("UPI/UBER INDIA/412300001111/Ride", "Uber"),
])
def test_merchant_name(narration, merchant):
    assert merchant_name(narration) == merchant


@pytest.mark.parametrize("narration, method", [
    ("UPI-ZOMATO-zomato@hdfc", "UPI"),
    ("POS 437748XXXXXX1234 RELIANCE FRESH", "CARD"),
    ("ATW-512345XXXXXX6789-MUMBAI", "CASH"),
    ("NEFT CR-HDFC0000123-ACME", "NET_BANKING"),
])
def test_payment_method(narration, method):
    assert payment_method(narration) == method


@pytest.mark.parametrize("narration, direction, category", [
    ("UPI-ZOMATO-zomato@hdfc", "DEBIT", "Food delivery"),
    ("UPI-BLINKIT-blinkit@axis", "DEBIT", "Groceries"),
    ("UPI-OLA CABS-ola@icici", "DEBIT", "Cab & auto"),
    ("POS INDIAN OIL PETROL PUMP", "DEBIT", "Fuel"),
    ("BIL/ACT FIBERNET BROADBAND", "DEBIT", "Broadband"),
    ("NEFT CR-ACME CORP-SALARY NOV", "CREDIT", "Salary"),
    ("UPI-ZOMATO-zomato@hdfc", "CREDIT", None),  # money in from a food app isn't food spending
])
def test_suggest_category(narration, direction, category):
    assert suggest_category(narration, merchant_name(narration), direction, ALL) == category
