"""HTTP API for the core service. Not exposed to browsers: only the core API calls it."""

import hmac
import json
from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI, File, Form, Header, HTTPException, UploadFile
from fastapi.concurrency import run_in_threadpool
from fastapi.responses import JSONResponse

from .config import check_secrets, settings
from .models import PatternsRequest, PatternsResult, StatementResult
from .patterns import find_patterns
from .pdf_text import StatementError
from .statements import read_statement


@asynccontextmanager
async def lifespan(_: FastAPI):
    check_secrets(settings)
    yield


app = FastAPI(lifespan=lifespan, title="Expense Tracker intel", version="0.1.0",
              description="Reads bank statement PDFs and finds spending patterns. No AI: plain rules and statistics.")


def internal_only(x_internal_token: str | None = Header(default=None)) -> None:
    if settings.internal_token and not hmac.compare_digest(x_internal_token or "", settings.internal_token):
        raise HTTPException(status_code=401, detail={"code": "UNAUTHORIZED", "message": "Missing or wrong token."})


@app.exception_handler(StatementError)
async def statement_error(_, error: StatementError) -> JSONResponse:
    return JSONResponse(status_code=422, content={"code": error.code, "message": error.message})


@app.get("/health")
def health() -> dict:
    return {"status": "ok"}


@app.post("/v1/statements/parse", response_model=StatementResult, dependencies=[Depends(internal_only)])
async def parse(
    file: UploadFile = File(...),
    password: str | None = Form(default=None),
    categories: str | None = Form(default=None, description="JSON array of the user's category names"),
) -> StatementResult:
    data = await file.read(settings.max_pdf_bytes + 1)
    names: list[str] = []
    if categories:
        try:
            parsed = json.loads(categories)
            names = [str(n) for n in parsed if isinstance(n, str)][:500] if isinstance(parsed, list) else []
        except json.JSONDecodeError as e:
            raise StatementError("BAD_CATEGORIES", "categories must be a JSON array of names.") from e
    # The PDF is only held in memory for this request; it is never written to disk.
    return await run_in_threadpool(read_statement, data, password or None, names)


@app.post("/v1/patterns", response_model=PatternsResult, dependencies=[Depends(internal_only)])
def patterns(request: PatternsRequest) -> PatternsResult:
    return find_patterns(request)
