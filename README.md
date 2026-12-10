<img src="docs/branding/dermascan-mark.svg" alt="Dekko app logo" width="112" align="right">

# Dekko: Private, On-Device Skin Check (MobileNetV3 + Grad-CAM)

[![Python 3.12–3.14](https://img.shields.io/badge/python-3.12%E2%80%933.14-blue.svg)](https://www.python.org/)
[![PyTorch](https://img.shields.io/badge/PyTorch-2.8-ee4c2c.svg)](https://pytorch.org/)
[![ONNX Runtime](https://img.shields.io/badge/ONNX_Runtime-Mobile_Ready-005ced.svg)](https://onnxruntime.ai/)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

An open-source research implementation of **lightweight deep learning (MobileNetV3)** integrated with **Explainable AI (Grad-CAM)** and **zero-backprop dual-output ONNX export** for offline, on-device dermoscopic skin cancer (melanoma) screening on Android smartphones.

> **Research & Educational Disclaimer:** This project is developed strictly for academic research and educational proof-of-concept purposes. It is **not** a certified medical device and must not be used as a substitute for professional dermatological diagnosis.

---

## Architecture & On-Device XAI Design

```mermaid
flowchart LR
    Img["Dermoscopic ROI (224x224)"] --> Backbone["MobileNetV3 / V2 Backbone (features[-1]: 7x7xC)"]
    Backbone --> GAP["GlobalAvgPool -> Dropout -> Linear(1)"] --> Prob["Sigmoid P(Malignant)"]
    Backbone -->|"Single-Pass Conv1x1(W_linear) + ReLU"| CAM["Exact Grad-CAM Map (7x7 -> 224x224)"]
    Img --> Viz["OpenCV Visual Aid (Hair Removal -> CLAHE -> Otsu -> Soft Seg)"]
```

Because the binary head uses `GlobalAveragePooling2D -> Linear(C, 1)`, computing `ReLU(Conv1x1(A, W_linear))` over the last convolutional feature map `A` inside the ONNX graph is **mathematically equivalent to backward Grad-CAM** (`cosine similarity = 1.0000`)—allowing Android devices (e.g., Realme 8 / MediaTek Helio G95) to render real-time XAI heatmaps in a **single forward pass without backpropagation**.

---

## Mobile App UI (Offline Kotlin + Jetpack Compose)

See [DESIGN.md](DESIGN.md) for the visual identity, Compose tokens, component patterns, and accessibility guidance.

<img src="docs/branding/dermascan-gecko.png" alt="Dekko’s friendly gecko mascot" width="140" align="right">

The Dekko logo and gecko mascot bring a friendly identity to the app’s onboarding and analysis experience.

> **Models are not bundled in the APK.** Install a model from **Models** (downloaded from the `models-v1` GitHub Release and verified by SHA-256), or import your own `.onnx` file from advanced research tools (shown as *Unverified*). Remove models any time. Once a model is installed, inference runs fully offline; the internet is used only for the one-time download and optional telemetry.

The Android app performs inference offline via **ONNX Runtime Mobile** with a focused analysis workspace, interactive Grad-CAM heatmaps, learning resources, and advanced research tools for model comparison and on-device benchmarking. Choose an image or a research example on Home to start analysis; return to Home to reopen the latest result during the current session:

| Welcome | Home and examples | Learn | Model result |
| :---: | :---: | :---: | :---: |
| ![Onboarding](docs/images/ui-onboarding.png) | ![Home](docs/images/ui-home.png) | ![Learn](docs/images/ui-learn.png) | ![Analysis](docs/images/ui-analysis.png) |

| Models | Advanced research | Settings |
| :---: | :---: | :---: |
| ![Models](docs/images/ui-models.png) | ![Advanced research](docs/images/ui-lab.png) | ![Settings](docs/images/ui-settings.png) |

Screenshots show the initial viewport using example data. The result and heatmap are simulated for illustration; the research screen may display the rendering environment’s device details.

### Export Android screen images without an emulator

From `android/`, run the Compose screenshot exporter on the JVM:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.farrelad.dekko.ui.ScreenExportTest" --rerun-tasks
```

The PNGs are written to `android/app/build/screen-exports/`. Robolectric renders a Pixel 7-sized viewport using example data; the result image uses a simulated model output and focus map. These images show the initial visible viewport, not the full scrollable screen. The build folder may be cleared by Gradle, so copy any images you want to keep elsewhere. The first run may need to download Gradle and dependencies.

---

## Measured Results (Held-Out HAM10000 Test Set, N = 1,170)

Trained on **NVIDIA GeForce RTX 4050 Laptop GPU** (2-stage transfer learning with BatchNorm locked in Stage 2; 2,400 balanced 7-class stratified train / 2,340 val / 1,170 test) and benchmarked with **dual-output ONNX Runtime CPU (`logit + cam_map`, Batch = 1)**:

| Architecture | Test Acc (%) | Malignant Sens (%) | Benign Spec (%) | ROC-AUC | On-Device CAM Sim | XAI Lesion Focus (%) | Deletion Drop | ONNX Size (MB) | CPU Latency (ms) | CPU FPS |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| **MobileNetV2 (Baseline)** | **76.58%** | 80.85% | **73.71%** | 0.859 | `1.0000` | 30.2% | +0.090 | 8.47 | 2.37 | 422.8 |
| **MobileNetV3-Small** | 73.85% | 81.06% | 69.00% | 0.835 | `1.0000` | 29.2% | +0.165 | **3.55** | **1.40** | **712.5** |
| **MobileNetV3-Large** | 76.41% | **84.68%** | 70.86% | **0.866** | `1.0000` | **35.0%** | **+0.218** | 11.33 | 3.05 | 328.2 |

**Key Research Findings:**
- **MobileNetV3-Large** achieves the highest **Malignant Sensitivity (`84.68%`, +3.83 pp over MobileNetV2)**, **ROC-AUC (`0.866`)**, **Lesion Focus (`35.0%`)**, and **2.4× stronger Deletion Faithfulness (`+0.218` vs `+0.090`)** while running logit + CAM in `3.05 ms` on CPU.
- **MobileNetV3-Small** runs **both classification and Grad-CAM in `1.40 ms` (`712.5 FPS`)** at only **`3.55 MB` ONNX** (`2.4×` smaller than MobileNetV2) with higher malignant sensitivity and stronger XAI faithfulness than MobileNetV2.

---

## Project Structure

```text
dermascan-mobilenetv3-xai/
├── docs/
│   ├── branding/                  # App logo and gecko mascot
│   └── images/                    # UI & architecture design references
├── shared/
│   ├── samples/                   # 4 held-out HAM10000 dermoscopic samples
│   └── models/                    # Dual-output ONNX models (`logit + cam_map`) & model_manifest.json
├── ml/                            # Python research, training, XAI & ONNX export workspace
│   ├── pyproject.toml             # uv package config (CPU PyTorch default; CUDA 12.6 documented)
│   ├── apps/streamlit_studio.py   # 4-tab Streamlit Research Studio
│   ├── src/dermascan/
│   │   ├── config.py              # Centralized repo/data/artifact/shared paths
│   │   ├── data.py                # Stratified 7-class HAM10000 preparation & lazy DataLoaders
│   │   ├── modeling/
│   │   │   ├── models.py          # MobileNetV2 / V3-Small / V3-Large + DualOutputCAMWrapper
│   │   │   ├── train.py           # 2-stage transfer learning (BN-locked Stage 2, CUDA AMP + CPU)
│   │   │   └── evaluate.py        # Clinical metrics, ROC-AUC, threshold sweep, PyTorch/ONNX inference
│   │   ├── xai/
│   │   │   ├── gradcam.py         # True Grad-CAM + quantitative XAI stability & faithfulness metrics
│   │   │   └── visualize.py       # 5-stage OpenCV dermoscopic visual aid
│   │   ├── export.py              # Android dual-output ONNX export, asset sync & unified benchmark
│   │   └── cli.py                 # `dermascan` CLI
│   └── tests/                     # Automated pytest suite
└── android/                       # Offline Kotlin + Jetpack Compose ONNX Runtime Mobile app
```

---

## Quickstart

Requires [`uv`](https://docs.astral.sh/uv/) (Python 3.12–3.14 supported; 3.14 pinned via `ml/.python-version`).

```powershell
cd ml

# 1. Install dependencies (CPU PyTorch default; edit ml/pyproject.toml to cu126 for GPU retraining)
uv sync --extra dev

# 2. Run automated tests (verifies Grad-CAM vs On-Device ONNX CAM parity > 0.999)
uv run pytest -v

# 2b. (Optional) Run multi-Python test matrix (3.12, 3.13, 3.14) & probe 3.15 readiness
uvx --with tox-uv tox
uvx --with tox-uv tox -e probe-py315

# 3. Prepare stratified 224x224 HAM10000 binary dataset (~45 MB on disk)
uv run dermascan prepare

# 4. Train MobileNetV2, MobileNetV3-Small, and MobileNetV3-Large
uv run dermascan train --arch all

# 5. Export Android dual-output ONNX bundle + run clinical, XAI, and CPU latency benchmarks
uv run dermascan benchmark --runs 20 --xai-samples 40

# 6. Export & sync ONNX models + sample images directly into android/app/src/main/assets/
uv run dermascan export-android --arch all --sync-android

# 7. Predict a dermoscopic image with Grad-CAM & On-Device CAM visualization
uv run dermascan predict ../shared/samples/malignant_1.jpg --arch mobilenet_v3_large --save-viz artifacts/sample_xai.png

# 8. Launch the 4-tab Streamlit Research Studio
uv run streamlit run apps/streamlit_studio.py
```

See [shared/models/README.md](shared/models/README.md) for the exact Android ONNX Runtime Mobile tensor contract, and [android/](android/) for the offline Kotlin + Jetpack Compose benchmark & Grad-CAM XAI app:

### Android telemetry and benchmark collection

Inference and Grad-CAM run locally without a network connection. Settings has separate opt-in switches for app-health reporting and benchmark uploads, both off by default. Health reporting sends Firebase performance traces and crash diagnostics. After disabling health reporting, restart the app: Firebase Crashlytics applies the opt-out on the next launch. Benchmark uploads contain timing samples, model and app versions, and device details; images, predictions, and heatmaps are not included. A pending upload already in flight may finish after consent is withdrawn; queued records remain on the device and resume only if upload consent is enabled again.

The benchmark uses the first bundled sample, three warm-up runs, and 20 timed ONNX session calls. Its p95 uses the nearest-rank method; estimated runs per second is the reciprocal of mean latency, not measured camera throughput. Copy JSON from the Research Lab for independent analysis. For comparable measurements use physical devices, document charging and thermal conditions, and repeat runs after cooling.

The research Firestore database accepts validated benchmark records from authenticated installations, with App Check enforcement enabled. The rules can be tested with `npx firebase-tools emulators:exec --only firestore --project demo-dermascan "python tests/firestore_rules_test.py"`. The debug App Check provider requires a separately registered debug token; never commit the token. Clearing or uninstalling the debug app generates a new token that must be registered again. Release App Check uses Play Integrity and requires the release signing certificate to be registered. Verify release attestation before distributing the app, especially for sideloaded builds.

#### Checking a signed Android release

1. Build the APK with the release keystore configured and verify its signature with the Android SDK's `apksigner verify --print-certs`. Compare the SHA-256 certificate digest with the fingerprint registered in Firebase App Check. Keep keystore credentials and debug tokens private.
2. Install the APK on a Play-certified physical phone. If Android refuses an update because the installed copy has a different signing key, preserve any data you need before replacing it. Install a model first, then turn off networking and confirm that a bundled sample can be analyzed; inference must still work offline.
3. Turn networking back on. In Settings, enable **Upload benchmark results**, then run **Run 20× Speed Test** in advanced research tools and wait for **Pending benchmark uploads** in Settings to return to zero. Confirm the corresponding record in the Firebase `research` Firestore database; a completed local benchmark alone does not prove an upload. Disable uploads after testing if desired.
4. To check health reporting, separately enable **Allow app health reporting**, run an analysis, and check the Firebase Performance dashboard for `on_device_analysis`, `model_load`, `image_preprocessing`, `onnx_inference`, and `gradcam_render`. Firebase batches and samples events, so one analysis may not immediately appear. Turn reporting off and restart the app afterward. Verify a controlled test crash in a test build and its report in Crashlytics before claiming crash reporting works; do not ship a crash trigger in the release.

Firestore App Check enforcement does not stop offline inference, but it can block uploads. [Firebase's Play Integrity guidance](https://firebase.google.com/docs/app-check/android/play-integrity-provider) describes the required project linking and distribution-specific settings. By default, `PLAY_RECOGNIZED` is required, which an app not published on Google Play cannot obtain. For exclusive distribution outside Google Play, Firebase recommends not requiring `PLAY_RECOGNIZED` or `LICENSED` and requiring device integrity instead. Review this security tradeoff before changing the App Check configuration; never disable Firestore enforcement just to make a test pass.

A Windows emulator launcher is available at `android/run-research-emulator.ps1` when the project-local SDK image and AVD have been installed under `android/.gradle`. Run it from PowerShell to open the virtual phone. These ignored emulator files are local machine state and can be removed by cache cleanup.

### Try the Android Demo (APK)

No Android Studio or build setup required—download the pre-built APK directly on your Android phone (Android 8.0+):

1. Open [**GitHub Releases (Latest)**](https://github.com/FarrelAD/dermascan-mobilenetv3-xai/releases/latest) and download `Dekko-v*-release.apk`.
2. Tap the downloaded `.apk` file and allow **"Install unknown apps"** from your browser if prompted.
3. Open **Dekko** and download a model from **Models**. Once it is installed, explore the bundled dermoscopic examples or choose your own image; analysis runs offline.

### Building & Publishing a Release APK (Maintainers)

```powershell
# 1. One-time setup: generate a release keystore & configure android/keystore.properties
cd android
keytool -genkeypair -v -keystore release.jks -alias dermascan -keyalg RSA -keysize 2048 -validity 10000
Copy-Item keystore.properties.example keystore.properties  # fill in your passwords

# 2. Build the signed release APK (slim APK: samples only; models are downloaded in-app)
.\gradlew.bat assembleRelease

# 3. Publish to GitHub Releases (using GitHub CLI)
gh release create v1.6.0 app\build\outputs\apk\release\Dekko-v1.6.0-release.apk `
  --title "Dekko v1.6.0 (Demo APK)" `
  --notes-file RELEASE_NOTES.md
```

Or use the automated [GitHub Actions release workflow](.github/workflows/release.yml) by uploading your exported `shared/models/*.onnx` files once to a `models-v1` GitHub Release, adding `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` in **Settings → Secrets and variables → Actions**, and pushing the release tag from the approved `main` commit (e.g., `git tag v1.6.0` followed by `git push origin v1.6.0`).

For local USB debugging (`adb`):

```powershell
cd android
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\Dekko-v1.0.0-debug.apk
```

---

## Citation & License

If you build on this repository for academic research, please cite:

```bibtex
@misc{dinata2026dermascan,
  author = {Farrel Augusta Dinata},
  title  = {DermaScan: Implementation and Optimization of MobileNetV3 with Grad-CAM for On-Device Skin Cancer Early Detection},
  year   = {2026},
  school = {Politeknik Negeri Malang}
}
```

Licensed under the [MIT License](LICENSE).
