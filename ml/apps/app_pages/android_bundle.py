"""Android on-device ONNX Runtime Mobile bundle manifest page."""

from __future__ import annotations

import streamlit as st

from studio_utils import ANDROID_EXPORT_DIR, load_json_report

manifest_p = ANDROID_EXPORT_DIR / "model_manifest.json"
st.subheader("Android on-device ONNX Runtime Mobile bundle (`logit + cam_map`)")
st.markdown(
    "Each exported `.onnx` model wraps the MobileNet backbone and linear head into a **single-pass "
    "dual-output graph** emitting both `logit` (`[1, 1]`) and `cam_map` (`[1, 1, 7, 7]`), enabling "
    "real-time Grad-CAM heatmaps on mid-range Android devices (e.g., Realme 8 / MediaTek Helio G95) "
    "with **zero backpropagation on device**."
)
if manifest_p.exists():
    st.json(load_json_report(str(manifest_p)))
else:
    st.info(
        "Run `uv run dekko export-android --arch all` to generate the Android bundle manifest.",
        icon=":material/info:",
    )
