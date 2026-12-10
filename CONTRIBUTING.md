# Contributing to DermaScan

Thank you for your interest in contributing to **DermaScan**!

> **Medical Disclaimer:** DermaScan is an academic research and educational proof-of-concept project. It is **not** a certified medical device.

---

## Repository Layout

- `ml/` — Python research, training, XAI (`Grad-CAM`), ONNX export, Streamlit studio, and `pytest` suite.
- `shared/` — Single source of truth for exported ONNX models (`shared/models/`) and sample dermoscopic images (`shared/samples/`).
- `android/` — Offline Kotlin + Jetpack Compose + ONNX Runtime Mobile app.
- `docs/` — Architecture notes and design references.

---

## Branching & Pull Request Workflow

1. **`main`** is the integration and release branch. Do not commit directly to `main`; merge work through pull requests.
2. Ongoing work is organized into two long-lived lanes: **`development/android`** for Android work and **`development/ml`** for ML work.
3. Work on the lane for the main subproject being changed. Use `main` for changes that span Android and ML or primarily affect shared infrastructure, documentation, or repository configuration. Avoid creating short-lived branches for routine work.
4. Merge completed lane work into `main` through a pull request. When a lane needs newer integration changes, merge `main` into that lane. Coordinate cross-subproject work on `main` so both lanes can pick it up.
5. Pull requests trigger [.github/workflows/ci.yml](.github/workflows/ci.yml), which automatically detects changed paths:
   - Changes under `ml/` or `shared/` run **ML pytest** (Python 3.12–3.14).
   - Changes under `android/` or `shared/` run **Android Unit Tests** (`./gradlew testDebugUnitTest`).
   - Docs-only changes skip heavy test suites while still reporting `CI Gate`.

---

## Local Development Setup

### Python / ML (`ml/`)
Requires [`uv`](https://docs.astral.sh/uv/) and Python 3.12–3.14:

```powershell
cd ml
uv sync --extra dev
uv run ruff check .
uv run ruff format --check .
uv run mypy
uv run pytest -v
```

To export dual-output ONNX models and sync them into `android/app/src/main/assets/`:

```powershell
cd ml
uv run dermascan export-android --arch all --sync-android
```

### Android (`android/`)
Requires JDK 17 and Android SDK (compileSdk 35):

```powershell
cd android
.\gradlew.bat ktlintCheck detekt lintDebug testDebugUnitTest
.\gradlew.bat assembleDebug
```

To auto-format Kotlin files with ktlint:

```powershell
cd android
.\gradlew.bat ktlintFormat
```

### Pre-commit Hooks (Optional)
To run formatting, linting, and type checks automatically before every commit:

```powershell
uv tool install pre-commit
pre-commit install
```

Gradle syncs `shared/samples/` into `android/app/src/main/assets/` during `preBuild`. ONNX models are **not** bundled: publish them to the `models-v1` GitHub Release and update the SHA-256 values in `android/.../ml/ModelConfig.kt` when a model changes. The release repository must be public for in-app download to work.

---

## Pull Request Checklist

- Run `uv run ruff check .`, `uv run ruff format --check .`, `uv run mypy`, and `uv run pytest -v` (if `ml/` or `shared/` changed).
- Run `.\gradlew.bat ktlintCheck detekt lintDebug testDebugUnitTest` (if `android/` or `shared/` changed).
- If you modify the ONNX input/output tensor contract, update `shared/models/README.md` and `android/app/src/main/java/com/dermascan/app/ml/`.
- Use clear, descriptive commit messages (e.g., `feat(ml): ...`, `fix(android): ...`, `docs: ...`).
