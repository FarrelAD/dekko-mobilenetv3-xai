# Android On-Device ONNX Bundle (`shared/models/`)

This directory holds the exported **dual-output FP32 ONNX models** (`<arch>_xai.onnx`) and `model_manifest.json` designed for **offline, on-device Android inference** using **ONNX Runtime Mobile** (e.g., on mid-range devices such as Realme 8 / MediaTek Helio G95).

## Generate the Bundle

```powershell
cd ml
uv run dermascan export-android --arch all --sync-android
```

This generates (locally, `.gitignore`d due to binary size):
- `mobilenet_v3_small_xai.onnx` (~3.55 MB, fastest on mid-range Android CPUs)
- `mobilenet_v3_large_xai.onnx` (~11.33 MB, highest malignant sensitivity & ROC-AUC)
- `mobilenet_v2_xai.onnx` (~8.46 MB, paper baseline)
- `model_manifest.json` (tensor contract, preprocessing constants, and verified parity metrics)

## Dual-Output Tensor Contract (Zero-Backprop On-Device Grad-CAM)

Because the classifier head uses `GlobalAveragePooling2D -> Linear(C, 1)`, computing `ReLU(Conv1x1(A, W_linear))` over the last convolutional feature map `A` (`7×7×C`) inside the ONNX graph produces a heatmap **mathematically equivalent to backward Grad-CAM** (`cosine similarity > 0.999`) in a **single forward pass**:

| Tensor | Name | Shape | Dtype | Description |
| :--- | :--- | :--- | :--- | :--- |
| Input | `input` | `[1, 3, 224, 224]` | `float32` | RGB image resized to `224×224`, scaled to `[0, 1]`, normalized with ImageNet `mean=[0.485, 0.456, 0.406]`, `std=[0.229, 0.224, 0.225]` (NCHW) |
| Output 0 | `logit` | `[1, 1]` | `float32` | Malignancy logit -> `p_malignant = 1 / (1 + exp(-logit))` |
| Output 1 | `cam_map` | `[1, 1, 7, 7]` | `float32` | Exact positive Grad-CAM activation map -> divide by `max(cam_map)`, bilinear upsample to `224×224`, apply JET colormap, alpha-blend onto original ROI |

## Android Integration Steps (Kotlin / Flutter)
1. Copy `mobilenet_v3_small_xai.onnx` (or `mobilenet_v3_large_xai.onnx`) and `model_manifest.json` into your Android app's `assets/` folder.
2. Add `com.microsoft.onnxruntime:onnxruntime-android` (Kotlin) or `onnxruntime` (Flutter) to your mobile project.
3. Run a single `OrtSession.run()` call on the normalized `float32[1, 3, 224, 224]` tensor to receive both the malignancy score and the `7×7` XAI heatmap simultaneously—completely offline with zero cloud transmission.
