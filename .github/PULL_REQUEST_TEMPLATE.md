## Summary
<!-- Briefly describe what this PR changes and why. -->

## Affected Areas
- [ ] `ml/` (Python training, XAI, ONNX export, Streamlit)
- [ ] `android/` (Kotlin / Jetpack Compose / ONNX Runtime)
- [ ] `shared/` (ONNX models, manifest, or sample images)
- [ ] `docs/` / CI / Repo config

## Related Issue
<!-- e.g., Closes #12 -->

## Verification
- [ ] `cd ml && uv run pytest -v` (if `ml/` or `shared/` changed)
- [ ] `cd android && ./gradlew testDebugUnitTest` (if `android/` or `shared/` changed)
- [ ] ONNX tensor contract (`shared/models/README.md`) remains compatible or is updated
