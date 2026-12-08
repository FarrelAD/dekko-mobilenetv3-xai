"""Centralized repository and artifact paths for DermaScan."""

from __future__ import annotations

import os
from pathlib import Path

PACKAGE_DIR: Path = Path(__file__).resolve().parent
ML_ROOT: Path = PACKAGE_DIR.parent.parent
REPO_ROOT: Path = ML_ROOT.parent

DATA_DIR: Path = Path(os.environ.get("DERMASCAN_DATA_DIR", ML_ROOT / "data"))
DEFAULT_DATASET_DIR: Path = DATA_DIR / "ham10000_binary"
ARTIFACTS_DIR: Path = Path(os.environ.get("DERMASCAN_ARTIFACTS_DIR", ML_ROOT / "artifacts"))
CHECKPOINTS_DIR: Path = Path(
    os.environ.get("DERMASCAN_CHECKPOINTS_DIR", ARTIFACTS_DIR / "checkpoints")
)

SHARED_DIR: Path = REPO_ROOT / "shared"
SHARED_MODELS_DIR: Path = Path(os.environ.get("DERMASCAN_EXPORT_DIR", SHARED_DIR / "models"))
SHARED_SAMPLES_DIR: Path = Path(os.environ.get("DERMASCAN_SAMPLES_DIR", SHARED_DIR / "samples"))

ANDROID_ASSETS_DIR: Path = REPO_ROOT / "android" / "app" / "src" / "main" / "assets"
