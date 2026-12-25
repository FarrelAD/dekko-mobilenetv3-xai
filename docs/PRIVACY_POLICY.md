# Privacy Policy

**Effective Date:** December 25, 2026
**Project:** Dekko (`com.farrelad.dekko`)
**Repository:** [FarrelAD/dekko-mobilenetv3-xai](https://github.com/FarrelAD/dekko-mobilenetv3-xai)

Dekko is an open-source Android educational and research application for on-device skin lesion classification and Grad-CAM explainability using MobileNetV2 and MobileNetV3 via ONNX Runtime Mobile.

## 1. Information We Process

### Camera and Photos (On-Device Only)
- **Permissions & Access:** Dekko requests access to your device camera (`CAMERA` permission) when you choose to take a photo, and uses the Android Photo Picker (`PickVisualMedia`) when you select an image from your gallery.
- **Local Processing:** All image preprocessing, ONNX Runtime inference, and Grad-CAM heatmap generation happen strictly on your device. Dekko does **not** upload, transmit, or store your photos, predictions, or heatmaps on any external server.

### Model Downloads (`INTERNET` Permission)
- Dekko connects to the internet when you download official ONNX models from the configured model release repository (by default, GitHub Releases at `https://github.com/FarrelAD/dekko-mobilenetv3-xai/releases`).
- Standard network metadata (such as your IP address and HTTP headers) is handled by the hosting provider (GitHub) in accordance with their privacy policy.

### User-Initiated Exports and Imports
- When you import a custom `.onnx` model (`OpenDocument`) or export benchmark results as JSON or PNG (`CreateDocument`), Dekko uses Android's Storage Access Framework so you retain full control over where files are read or saved.

### Opt-In Diagnostics and Benchmark Uploads
Both telemetry features are **disabled by default** and can be toggled at any time in **Settings**:
- **App Health Reporting (`health_enabled`):** When enabled (and built with `google-services.json`), Dekko uses **Firebase Crashlytics** and **Firebase Performance Monitoring** to collect crash stack traces, device/OS metadata, and stage timing traces (`model_load`, `image_preprocessing`, `onnx_inference`, `gradcam_render`). No photos, predictions, or heatmaps are included.
- **Benchmark Result Uploads (`benchmark_upload_enabled`):** When enabled, Dekko uses anonymous **Firebase Authentication** and **Cloud Firestore** to upload on-device latency statistics (`mean_inference_ms`, `p95_inference_ms`, `fps`, device model, ABI, SoC, RAM, and app version) from a fixed bundled sample image. No user photos or predictions are sent.
- **Unconfigured Builds:** When `google-services.json` is not present at build time, Firebase telemetry gracefully no-ops.

## 2. Accounts and Personal Data
- Dekko does **not** require user registration or login, and does **not** collect names, email addresses, contacts, or precise location data.

## 3. Data Retention and Children's Privacy
- Dekko does not maintain personal user profiles.
- Dekko is an educational research tool and is not directed at children under 13.

## 4. Changes to This Policy
Updates to this Privacy Policy will be published in this repository alongside app releases.

## 5. Contact
For questions or privacy concerns, please open an issue on GitHub:
https://github.com/FarrelAD/dekko-mobilenetv3-xai/issues
