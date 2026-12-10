"""Dekko: Interactive Streamlit Studio entrypoint using st.navigation."""

from __future__ import annotations

import streamlit as st

st.set_page_config(
    page_icon=":material/biotech:",
    layout="wide",
)

st.title("Dekko: MobileNetV3 + Grad-CAM on-device XAI studio", icon=":material/biotech:")
st.caption(
    "On-device early skin cancer (melanoma) detection using MobileNetV3, true Grad-CAM, "
    "zero-backprop dual-output Android ONNX CAM, and quantitative XAI evaluation."
)
st.warning(
    "Experimental deep learning predictions and Grad-CAM visualizations are **not** a substitute "
    "for professional dermatological diagnosis.",
    title="Research & educational proof-of-concept only",
    icon=":material/warning:",
)

page = st.navigation(
    [
        st.Page(
            "app_pages/lesion_analysis.py",
            title="Lesion analysis & Grad-CAM",
            icon=":material/biotech:",
            default=True,
        ),
        st.Page(
            "app_pages/clinical_evaluation.py",
            title="Clinical evaluation & thresholds",
            icon=":material/analytics:",
        ),
        st.Page(
            "app_pages/benchmark.py",
            title="XAI faithfulness & V2 vs. V3 benchmark",
            icon=":material/compare:",
        ),
        st.Page(
            "app_pages/android_bundle.py",
            title="Android on-device ONNX bundle",
            icon=":material/smartphone:",
        ),
    ]
)

page.run()
