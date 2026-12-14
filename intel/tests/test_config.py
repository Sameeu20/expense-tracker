import pytest

from app.config import Settings, check_secrets


def test_refuses_to_start_without_a_token():
    with pytest.raises(RuntimeError, match="INTEL_INTERNAL_TOKEN"):
        check_secrets(Settings(internal_token="", dev_mode=False))


def test_refuses_the_placeholder_token():
    with pytest.raises(RuntimeError):
        check_secrets(Settings(internal_token="local-intel-token-change-me", dev_mode=False))


def test_accepts_a_real_token():
    check_secrets(Settings(internal_token="3f9c1a7e5b2d8f40", dev_mode=False))


def test_dev_mode_allows_the_placeholder():
    check_secrets(Settings(internal_token="", dev_mode=True))
