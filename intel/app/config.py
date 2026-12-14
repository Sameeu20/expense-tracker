"""Settings from environment variables, read once at startup."""

import os
from dataclasses import dataclass


@dataclass(frozen=True)
class Settings:
    # Shared secret the core API sends in X-Internal-Token. Empty disables the check, allowed only in dev mode.
    internal_token: str = os.getenv("INTEL_INTERNAL_TOKEN", "")
    # Local development only: allows an empty or placeholder ("change-me") token.
    dev_mode: bool = os.getenv("INTEL_DEV_MODE", "").lower() == "true"
    max_pdf_bytes: int = int(os.getenv("MAX_PDF_BYTES", str(15 * 1024 * 1024)))
    max_pages: int = int(os.getenv("MAX_PAGES", "60"))


settings = Settings()


def check_secrets(current: Settings) -> None:
    """Refuses to start outside dev mode without a real token: the placeholder in the repo is public."""
    if current.dev_mode:
        return
    if not current.internal_token or "change-me" in current.internal_token:
        raise RuntimeError("INTEL_INTERNAL_TOKEN is missing or still the development placeholder. "
                           "Set a random token shared with the core API, or INTEL_DEV_MODE=true for local runs only.")
