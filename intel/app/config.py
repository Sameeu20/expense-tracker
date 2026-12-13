"""Settings from environment variables, read once at startup."""

import os
from dataclasses import dataclass


@dataclass(frozen=True)
class Settings:
    # Shared secret the core API sends in X-Internal-Token; empty disables the check (local development only).
    internal_token: str = os.getenv("INTEL_INTERNAL_TOKEN", "")
    max_pdf_bytes: int = int(os.getenv("MAX_PDF_BYTES", str(15 * 1024 * 1024)))
    max_pages: int = int(os.getenv("MAX_PAGES", "60"))


settings = Settings()
