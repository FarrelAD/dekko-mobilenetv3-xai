"""Headless AppTest suite for the Dekko multipage Streamlit Studio."""

from __future__ import annotations

from pathlib import Path

from streamlit.testing.v1 import AppTest

APP_PATH = str(Path(__file__).resolve().parents[1] / "apps" / "streamlit_studio.py")


def test_studio_navigation_and_pages() -> None:
    """All four navigation pages load cleanly without uncaught exceptions."""
    at = AppTest.from_file(APP_PATH, default_timeout=60).run()
    assert not at.exception
    assert len(at.title) == 1
    assert "Dekko" in at.title[0].value
    assert len(at.warning) == 1

    if "xai_threshold" in at.session_state:
        at.slider(key="xai_threshold").set_value(0.35).run()
        assert not at.exception
        assert at.session_state["xai_threshold"] == 0.35

    for page_path in (
        "app_pages/clinical_evaluation.py",
        "app_pages/benchmark.py",
        "app_pages/android_bundle.py",
    ):
        at.switch_page(page_path).run()
        assert not at.exception
