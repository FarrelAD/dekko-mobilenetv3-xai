"""Clinical evaluation, confusion matrix, threshold sweep, and learning curves page."""

from __future__ import annotations

import streamlit as st

from dekko.config import CHECKPOINTS_DIR
from dekko.modeling.models import ARCH_DISPLAY_NAMES, SUPPORTED_ARCHS
from studio_utils import (
    load_json_report,
    render_confusion_matrix,
    render_learning_curves,
    render_threshold_curve,
)

eval_files = {
    a: CHECKPOINTS_DIR / f"{a}_eval.json"
    for a in SUPPORTED_ARCHS
    if (CHECKPOINTS_DIR / f"{a}_eval.json").exists()
}

if not eval_files:
    st.info("Run `uv run dekko benchmark` to generate evaluation reports.", icon=":material/info:")
else:
    ev_arch = st.selectbox(
        "Evaluated architecture",
        list(eval_files.keys()),
        format_func=lambda a: ARCH_DISPLAY_NAMES[a],
        key="ev_sel",
    )
    rep = load_json_report(str(eval_files[ev_arch]))
    m = rep["metrics"]

    with st.grid(5):
        st.metric("Test accuracy", f"{m['accuracy'] * 100:.2f}%", border=True, height="stretch")
        st.metric(
            "Malignant sensitivity",
            f"{m['malignant_sensitivity'] * 100:.2f}%",
            border=True,
            height="stretch",
        )
        st.metric(
            "Benign specificity",
            f"{m['benign_specificity'] * 100:.2f}%",
            border=True,
            height="stretch",
        )
        st.metric("ROC-AUC", f"{m['roc_auc']:.4f}", border=True, height="stretch")
        st.metric("Error rate", f"{m['error_rate_pct']:.2f}%", border=True, height="stretch")

    c1, c2 = st.columns(2, gap="large")
    with c1:
        render_confusion_matrix(
            m["tn"],
            m["fp"],
            m["fn"],
            m["tp"],
            f"Confusion matrix — {ARCH_DISPLAY_NAMES[ev_arch]}",
        )
    with c2:
        render_threshold_curve(rep["threshold_sweep"])

    hist_p = CHECKPOINTS_DIR / f"{ev_arch}_history.json"
    if hist_p.exists():
        render_learning_curves(load_json_report(str(hist_p)), ARCH_DISPLAY_NAMES[ev_arch])
