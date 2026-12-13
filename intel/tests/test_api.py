import dataclasses
import json

import pytest
from fastapi.testclient import TestClient

from app import main
from app.main import app
from tests import pdf_factory

client = TestClient(app)
TOKEN = "test-token"


@pytest.fixture(autouse=True)
def internal_token(monkeypatch):
    monkeypatch.setattr(main, "settings", dataclasses.replace(main.settings, internal_token=TOKEN))


def upload(pdf: bytes, **form):
    return client.post("/v1/statements/parse", headers={"X-Internal-Token": TOKEN},
                       files={"file": ("statement.pdf", pdf, "application/pdf")}, data=form)


def test_health_needs_no_token():
    assert client.get("/health").json() == {"status": "ok"}


def test_rejects_calls_without_the_internal_token():
    response = client.post("/v1/statements/parse", files={"file": ("s.pdf", b"%PDF", "application/pdf")})
    assert response.status_code == 401


def test_parses_an_encrypted_statement():
    response = upload(pdf_factory.hdfc_style("pw"), password="pw", categories=json.dumps(["Groceries", "Salary"]))
    assert response.status_code == 200
    body = response.json()
    assert body["checks"]["reconciled"] is True
    assert len(body["transactions"]) == 7
    assert body["transactions"][0]["suggested_category"] == "Salary"


def test_errors_come_back_with_a_code():
    response = upload(pdf_factory.hdfc_style("pw"))
    assert response.status_code == 422
    assert response.json()["code"] == "PASSWORD_REQUIRED"
    assert upload(pdf_factory.scanned()).json()["code"] == "SCANNED_PDF"
    assert upload(pdf_factory.sbi_style(), categories="not json").json()["code"] == "BAD_CATEGORIES"


def test_patterns_endpoint():
    response = client.post("/v1/patterns", headers={"X-Internal-Token": TOKEN}, json={"transactions": [
        {"occurred_on": "2026-11-01", "merchant": "Swiggy", "amount_minor": 45000, "direction": "DEBIT"}]})
    assert response.status_code == 200
    assert response.json()["total_spent_minor"] == 45000
