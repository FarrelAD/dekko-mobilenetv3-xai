# Dekko 1.8.0

- Switched image preprocessing to center-crop `224x224` and added downsampled (`1024px` max-edge) URI decoding to prevent OOM errors on high-resolution photos.
- Optimized on-device ONNX Runtime inference by reusing pre-allocated direct `FloatBuffer` and `OnnxTensor` instances on a dedicated single-thread execution dispatcher, with `interOpNumThreads(1)` and optional XNNPACK acceleration.
- Modernized image selection with the Android Photo Picker (`PickVisualMedia`) and lifecycle-aware Compose state collection (`collectAsStateWithLifecycle`).
- Enabled R8 code minification, resource shrinking, and per-ABI (`arm64-v8a`, `x86_64`) plus `universal` release APKs, along with Gradle wrapper checksum verification and JDK 17 toolchain pinning.

Dekko is an educational research prototype, not a medical device or a diagnosis. Its models were trained on dermoscopic images, and ordinary photos may not be suitable. A result cannot rule out cancer; consult a qualified clinician about any concern.

Models are downloaded separately. Once a model is installed, image analysis runs on the device.
