"""Unified benchmark & XAI faithfulness comparison page."""

from __future__ import annotations

import pandas as pd
import streamlit as st

from dekko.config import CHECKPOINTS_DIR
from studio_utils import load_json_report, render_benchmark_charts

comp_p = CHECKPOINTS_DIR / "comparison_report.json"

if not comp_p.exists():
    st.info(
        "Run `uv run dekko benchmark` to populate the clinical + XAI + latency comparison.",
        icon=":material/info:",
    )
else:
    rows = load_json_report(str(comp_p))
    st.subheader("MobileNetV2 vs. MobileNetV3: clinical, XAI faithfulness & on-device efficiency")
    bench_df = pd.DataFrame(
        [
            {
                "Architecture": r["display_name"],
                "Acc (%)": r["test_accuracy"] * 100.0,
                "Sens (%)": r["malignant_sensitivity"] * 100.0,
                "Spec (%)": r["benign_specificity"] * 100.0,
                "ROC-AUC": r["roc_auc"],
                "CAM Cosine": r["xai_cam_cosine_sim"],
                "Lesion Focus (%)": r["xai_lesion_energy_ratio"] * 100.0,
                "Deletion Drop": r["xai_deletion_drop"],
                "ONNX (MB)": r["onnx_size_mb"],
                "CPU (ms)": r["onnx_cpu_ms"],
                "FPS": r["onnx_cpu_fps"],
            }
            for r in rows
        ]
    )
    st.dataframe(
        bench_df,
        hide_index=True,
        column_config={
            "Acc (%)": st.column_config.NumberColumn(format="%.2f%%"),
            "Sens (%)": st.column_config.NumberColumn(format="%.2f%%"),
            "Spec (%)": st.column_config.NumberColumn(format="%.2f%%"),
            "ROC-AUC": st.column_config.NumberColumn(format="%.4f"),
            "CAM Cosine": st.column_config.NumberColumn(format="%.4f"),
            "Lesion Focus (%)": st.column_config.ProgressColumn(
                min_value=0, max_value=100, format="%.1f%%"
            ),
            "Deletion Drop": st.column_config.NumberColumn(format="%.4f"),
            "ONNX (MB)": st.column_config.NumberColumn(format="%.2f MB"),
            "CPU (ms)": st.column_config.NumberColumn(format="%.2f ms"),
            "FPS": st.column_config.NumberColumn(format="%.1f"),
        },
        alt="Benchmark comparison of MobileNetV2 and MobileNetV3 architectures across clinical accuracy, XAI faithfulness, and ONNX CPU latency",
    )
    render_benchmark_charts(rows)
