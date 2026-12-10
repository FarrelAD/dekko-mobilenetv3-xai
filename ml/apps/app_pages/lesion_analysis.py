"""Lesion analysis & dual-pathway Grad-CAM page."""

from __future__ import annotations

import matplotlib.pyplot as plt
import streamlit as st
from PIL import Image

from dekko.config import CHECKPOINTS_DIR
from dekko.modeling.models import ARCH_DISPLAY_NAMES
from dekko.xai.gradcam import render_xai_comparison_panel
from dekko.xai.visualize import render_visualization_strip
from studio_utils import (
    available_archs,
    crop_center_roi,
    image_to_png_bytes,
    list_sample_images,
    render_prob_chart,
    run_cached_xai_analysis,
)

archs = available_archs()

if not archs:
    st.info(
        f"No checkpoints found in `{CHECKPOINTS_DIR}`. Run `uv run dekko train --arch all`.",
        icon=":material/info:",
    )
else:
    c_left, c_right = st.columns([1, 1.45], gap="large")
    with c_left:
        arch = st.selectbox(
            "Model architecture",
            options=archs,
            format_func=lambda a: ARCH_DISPLAY_NAMES[a],
            key="xai_arch",
        )
        threshold = st.slider(
            "Malignancy threshold (lower = fewer false negatives)",
            0.20,
            0.80,
            0.50,
            0.05,
            key="xai_threshold",
        )

        samples = list_sample_images()
        src_opts = (
            ["Held-out sample", "Upload image", "Webcam capture"]
            if samples
            else ["Upload image", "Webcam capture"]
        )
        src = st.segmented_control(
            "Input source",
            options=src_opts,
            default=src_opts[0],
            key="xai_input_source",
        )
        if src is None:
            src = src_opts[0]

        raw_img: Image.Image | None = None
        if src == "Held-out sample" and samples:
            pick = st.selectbox(
                "Sample dermoscopic lesion",
                list(samples.keys()),
                key="xai_sample_pick",
            )
            raw_img = Image.open(samples[pick]).convert("RGB")
        elif src == "Upload image":
            up = st.file_uploader(
                "Upload JPG/PNG skin lesion",
                type=["jpg", "jpeg", "png", "webp"],
                key="xai_upload",
            )
            if up is not None:
                raw_img = Image.open(up).convert("RGB")
        else:
            cam = st.camera_input("Capture skin lesion ROI", key="xai_camera")
            if cam is not None:
                raw_img = Image.open(cam).convert("RGB")

        roi_img: Image.Image | None = None
        if raw_img is not None:
            roi_frac = st.slider("Center ROI crop", 0.40, 1.00, 1.00, 0.05, key="xai_roi")
            roi_img = crop_center_roi(raw_img, roi_frac)
            st.image(
                roi_img,
                caption="Input dermoscopic ROI",
                width="stretch",
                alt="Cropped dermoscopic skin lesion region of interest selected for analysis",
            )

    with c_right:
        if roi_img is None:
            st.info(
                "Select a held-out sample, upload an image, or capture an ROI to run Grad-CAM XAI.",
                icon=":material/info:",
            )
        else:
            with st.skeleton(height=360):
                analysis = run_cached_xai_analysis(arch, image_to_png_bytes(roi_img))
                mal_prob = analysis["mal_prob"]
                ben_prob = analysis["ben_prob"]
                lat_ms = analysis["lat_ms"]
                cos_sim = analysis["cos_sim"]
                pred_lbl = "Malignant" if mal_prob >= threshold else "Benign"

                with st.grid(4):
                    st.metric("Prediction", pred_lbl, border=True, height="stretch")
                    st.metric(
                        "P(Malignant)", f"{mal_prob * 100:.2f}%", border=True, height="stretch"
                    )
                    st.metric(
                        "ONNX CPU latency",
                        f"{lat_ms:.2f} ms" if lat_ms > 0 else "PyTorch",
                        border=True,
                        height="stretch",
                    )
                    st.metric(
                        "On-device CAM parity", f"{cos_sim:.4f}", border=True, height="stretch"
                    )

                render_prob_chart(ben_prob, mal_prob, threshold)

                st.subheader("Explainable AI: PyTorch Grad-CAM vs. on-device ONNX CAM")
                fig_xai = render_xai_comparison_panel(
                    analysis["rgb_224"],
                    analysis["pt_overlay"],
                    analysis["onnx_overlay"],
                    analysis["viz"].soft_segmented,
                    title=(
                        f"{ARCH_DISPLAY_NAMES[arch]} — Grad-CAM vs Zero-Backprop "
                        f"ONNX CAM (Cos={cos_sim:.4f})"
                    ),
                )
                st.pyplot(
                    fig_xai,
                    alt=(
                        f"Side-by-side comparison of input lesion, PyTorch Grad-CAM, "
                        f"on-device ONNX CAM (cosine similarity {cos_sim:.4f}), and soft segmentation"
                    ),
                )
                plt.close(fig_xai)

                viz_exp = st.expander(
                    "View 5-stage OpenCV visual aid pipeline (hair removal -> soft segmentation)",
                    icon=":material/layers:",
                    on_change="rerun",
                )
                if viz_exp.open:
                    with viz_exp:
                        fig_v = render_visualization_strip(analysis["viz"])
                        st.pyplot(
                            fig_v,
                            alt="Five-stage OpenCV preprocessing strip from hair removal to soft lesion segmentation",
                        )
                        plt.close(fig_v)
