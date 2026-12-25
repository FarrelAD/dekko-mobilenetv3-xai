# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.9.0] - 2026-12-25

### Added
- **Layered Android DI & Telemetry**: Added `AppContainer`, `ModelRepository`, `TelemetryTracker`, and `FirebaseTelemetry` (preserving opt-in `health_enabled` checks) alongside `BuildConfig.MODEL_BASE_URL` configuration.
- **SAF Benchmark Export**: Added `BenchmarkExporter` and `BenchmarkCardRenderer` in `ResearchLabScreen` to export structured JSON reports and shareable PNG summary cards, plus `soc_model`, `total_ram_mb`, and `is_emulator` metadata in `BenchmarkSummary`.
- **Debug & Release Tooling**: Added `LeakCanary` (`debugImplementation`), `Turbine` for `StateFlow` tests, `ModelStore` external `adb push` fallback + throttled progress updates, and `android/scripts/verify_r8_mappings.ps1` for R8 verification.

### Changed
- **Split Android ViewModels**: Replaced monolithic `DermaScanViewModel` with focused `ModelsViewModel`, `ScanViewModel`, and `ResearchLabViewModel` backed by shared `DermaScanState`.
- **Firebase Config Handling**: Untracked `android/app/google-services.json`, made Firebase Gradle plugins conditional for local/PR CI builds, and configured `release.yml` to inject `GOOGLE_SERVICES_JSON_BASE64` from GitHub Secrets.
- **Release Notes**: Consolidated release notes into `CHANGELOG.md` and updated `release.yml` to extract matching version sections automatically.

## [1.8.0] - 2026-12-22

### Added
- **R8 & Multi-ABI Release Builds**: Enabled R8 code minification, resource shrinking, per-ABI (`arm64-v8a`, `x86_64`) and `universal` release APKs, Gradle wrapper checksum verification, and JDK 17 toolchain pinning.
- **Photo Picker & Synced Samples**: Modernized image selection with Android Photo Picker (`PickVisualMedia`) and added `SyncSamplesTask` for shared sample assets.

### Changed
- **Optimized ONNX Inference**: Switched image preprocessing to center-crop `224×224` with downsampled (`1024px` max-edge) URI decoding, and reused pre-allocated direct `FloatBuffer` and `OnnxTensor` instances on a dedicated single-thread execution dispatcher with `interOpNumThreads(1)` and optional XNNPACK acceleration.
- **Lifecycle-Aware Compose State**: Adopted `collectAsStateWithLifecycle` across UI screens.

## [1.7.0] - 2026-12-11

### Added
- **UI/UX Polish**: Refined color tokens, rounded icons, bottom navigation bar, and model cards across the Android app.

## [1.6.1] - 2026-12-11

### Fixed
- **Navigation Polish**: Improved Android navigation transitions and state handling.

## [1.6.0] - 2026-12-11

### Added
- **Learning, Models & Settings Screens**: Added dedicated Learn, Models, and Settings screens with simplified navigation and wordmark.
- **ML Toolchain**: Updated `ml/` to require Python 3.14 and modernized ONNX export.

### Changed
- **Streamlit Studio**: Refactored `ml/` Streamlit Studio with `st.navigation`, ECharts, and dual theme support.

## [1.5.0] - 2026-12-10

### Changed
- **Runtime Model Downloads**: Switched Android from bundled `.onnx` assets to on-demand runtime downloads and custom model imports via `ModelStore` with SHA-256 verification.

## [1.4.2] - 2026-12-10

### Fixed
- **Language Switching**: Restored `Activity` `LocalContext` in `MainActivity` after locale configuration changes.

## [1.4.1] - 2026-12-10

### Fixed
- **Locale Switch Flash**: Eliminated black screen flash when switching languages.

## [1.4.0] - 2026-12-10

### Added
- **Bilingual Localization**: Added English (`en`) and Bahasa Indonesia (`in`) localization across Android strings and learning content.

## [1.3.0] - 2026-12-10

### Changed
- **Project Rebrand**: Rebranded Android app, ML package, documentation, and release workflow from DermaScan to **Dekko**.

## [1.2.0] - 2026-12-10

### Changed
- **Compose UI Organization**: Organized Compose UI components, styled dialogs/feedback, improved the analysis journey, and documented the design system.

## [1.1.1] - 2026-12-10

### Changed
- **Brand Mark Refresh**: Updated the Android launcher icon and brand mark.

## [1.1.0] - 2026-12-09

### Changed
- **UI Redesign**: Redesigned the Android app experience for research participants.

## [1.0.3] - 2026-12-09

### Fixed
- **Launcher Icon**: Improved Android launcher icon spacing.

## [1.0.2] - 2026-12-09

### Added
- **Opt-In Observability**: Added opt-in Firebase Performance/Crashlytics health reporting and Firestore benchmark uploads.

## [1.0.1] - 2026-12-08

### Added
- **Branding Assets**: Added initial branding assets and launcher icons.

## [1.0.0] - 2026-12-08

### Added
- **Initial Release**: Released the initial Android application, ML training/export pipeline (`ml/`), and `models-v1` ONNX model release.
