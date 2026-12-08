"""DermaScan: Interactive Streamlit Studio for MobileNetV3 + Grad-CAM Skin Cancer XAI."""

from __future__ import annotations

import json
from pathlib import Path

import matplotlib.pyplot as plt
import numpy as np
import streamlit as st
from PIL import Image

from dermascan.config import CHECKPOINTS_DIR, SHARED_MODELS_DIR, SHARED_SAMPLES_DIR
from dermascan.modeling.evaluate import create_onnx_session, predict_onnx_xai
from dermascan.modeling.models import (
    ARCH_DISPLAY_NAMES,
    SUPPORTED_ARCHS,
    ModelArch,
    load_checkpoint,
)
from dermascan.xai.gradcam import (
    compare_cam_maps,
    compute_pytorch_gradcam,
    overlay_gradcam,
    render_xai_comparison_panel,
)
from dermascan.xai.visualize import (
    render_visualization_strip,
    run_visualization_pipeline,
    to_rgb_array,
)

ANDROID_EXPORT_DIR = SHARED_MODELS_DIR
SAMPLES_DIR = SHARED_SAMPLES_DIR


@st.cache_resource(show_spinner="Loading PyTorch checkpoint...")
def cached_pytorch_model(ckpt_path_str: str):
    model, _ = load_checkpoint(ckpt_path_str, device="cpu")
    return model


@st.cache_resource(show_spinner="Loading On-Device ONNX XAI session...")
def cached_onnx_session(onnx_path_str: str):
    return create_onnx_session(onnx_path_str)


def list_sample_images() -> dict[str, Path]:
    if not SAMPLES_DIR.exists():
        return {}
    exts = {".jpg", ".jpeg", ".png", ".webp"}
    return {
        p.stem.replace("_", " ").title(): p
        for p in sorted(SAMPLES_DIR.iterdir())
        if p.suffix.lower() in exts
    }


def available_archs() -> list[ModelArch]:
    return [a for a in SUPPORTED_ARCHS if (CHECKPOINTS_DIR / f"{a}_best.pt").exists()]


def crop_center_roi(image: Image.Image, fraction: float) -> Image.Image:
    if fraction >= 0.99:
        return image
    w, h = image.size
    side = int(min(w, h) * fraction)
    left = max(0, (w - side) // 2)
    top = max(0, (h - side) // 2)
    return image.crop((left, top, left + side, top + side))


def render_prob_chart(benign_prob: float, malignant_prob: float, threshold: float) -> plt.Figure:
    fig, ax = plt.subplots(figsize=(5.5, 2.2))
    labels = ["Malignant", "Benign"]
    values = [malignant_prob * 100.0, benign_prob * 100.0]
    colors = ["#DC2626" if malignant_prob >= threshold else "#F97316", "#10B981"]

    bars = ax.barh(labels, values, color=colors, height=0.55)
    ax.axvline(
        threshold * 100.0,
        color="#1E293B",
        linestyle="--",
        linewidth=1.2,
        label=f"Threshold ({threshold * 100:.0f}%)",
    )
    ax.set_xlim(0, 108)
    ax.set_xlabel("Probability (%)")
    ax.spines["top"].set_visible(False)
    ax.spines["right"].set_visible(False)
    ax.legend(loc="lower right", fontsize=8)
    for bar, val in zip(bars, values, strict=False):
        ax.text(
            min(val + 1.8, 100),
            bar.get_y() + bar.get_height() / 2,
            f"{val:.1f}%",
            va="center",
            fontsize=9,
        )
    fig.tight_layout()
    return fig


def render_confusion_matrix(tn: int, fp: int, fn: int, tp: int, title: str) -> plt.Figure:
    cm = np.array([[tn, fp], [fn, tp]], dtype=np.int64)
    fig, ax = plt.subplots(figsize=(4.4, 3.8))
    im = ax.imshow(cm, cmap="Blues")
    fig.colorbar(im, ax=ax, fraction=0.046, pad=0.04)
    ax.set_xticks([0, 1], labels=["Benign", "Malignant"])
    ax.set_yticks([0, 1], labels=["Benign", "Malignant"])
    ax.set_xlabel("Predicted Label")
    ax.set_ylabel("True Label")
    ax.set_title(title, fontsize=10)
    thresh = cm.max() / 2.0
    for i in range(2):
        for j in range(2):
            color = "white" if cm[i, j] > thresh else "#0F172A"
            tag = ["TN", "FP", "FN", "TP"][i * 2 + j]
            ax.text(
                j,
                i,
                f"{cm[i, j]}\n({tag})",
                ha="center",
                va="center",
                color=color,
                fontsize=10,
                fontweight="bold",
            )
    fig.tight_layout()
    return fig


def render_threshold_curve(sweep: list[dict]) -> plt.Figure:
    thrs = [p["threshold"] for p in sweep]
    sens = [p["sensitivity"] * 100.0 for p in sweep]
    spec = [p["specificity"] * 100.0 for p in sweep]
    f1s = [p["malignant_f1"] * 100.0 for p in sweep]

    fig, ax = plt.subplots(figsize=(5.4, 3.6))
    ax.plot(thrs, sens, marker="o", label="Malignant Sensitivity (Recall)", color="#DC2626")
    ax.plot(thrs, spec, marker="s", label="Benign Specificity", color="#2563EB")
    ax.plot(thrs, f1s, marker="^", linestyle="--", label="Malignant F1", color="#059669")
    ax.set_xlabel("Decision Threshold (P_malignant)")
    ax.set_ylabel("Score (%)")
    ax.set_title("Threshold Trade-Off: Controlling False Negatives")
    ax.legend(fontsize=8)
    ax.spines["top"].set_visible(False)
    ax.spines["right"].set_visible(False)
    fig.tight_layout()
    return fig


def render_learning_curves(history: list[dict], title: str) -> plt.Figure:
    epochs = list(range(1, len(history) + 1))
    tr_loss = [h["train_loss"] for h in history]
    va_loss = [h["val_loss"] for h in history]
    tr_acc = [h["train_acc"] * 100.0 for h in history]
    va_acc = [h["val_acc"] * 100.0 for h in history]
    s2 = next((i + 1 for i, h in enumerate(history) if h["stage"] == 2), None)

    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(9.5, 3.3))
    ax1.plot(epochs, tr_loss, marker="o", markersize=4, label="Train Loss")
    ax1.plot(epochs, va_loss, marker="s", markersize=4, label="Val Loss")
    ax1.set_title(f"{title} — BCE Loss")
    ax1.set_xlabel("Epoch")
    ax1.set_ylabel("Loss")

    ax2.plot(epochs, tr_acc, marker="o", markersize=4, label="Train Acc")
    ax2.plot(epochs, va_acc, marker="s", markersize=4, label="Val Acc")
    ax2.set_title(f"{title} — Accuracy (%)")
    ax2.set_xlabel("Epoch")
    ax2.set_ylabel("Accuracy (%)")

    for ax in (ax1, ax2):
        if s2 is not None:
            ax.axvline(
                s2 - 0.5, color="#64748B", linestyle="--", linewidth=1, label="Stage 2 Fine-Tune"
            )
        ax.legend(fontsize=8)
        ax.spines["top"].set_visible(False)
        ax.spines["right"].set_visible(False)
    fig.tight_layout()
    return fig


def render_benchmark_charts(rows: list[dict]) -> plt.Figure:
    names = [r["display_name"].replace(" (Baseline)", "\n(Baseline)") for r in rows]
    acc = [r["test_accuracy"] * 100.0 for r in rows]
    sens = [r["malignant_sensitivity"] * 100.0 for r in rows]
    lesion_pct = [r["xai_lesion_energy_ratio"] * 100.0 for r in rows]
    lat = [r["onnx_cpu_ms"] for r in rows]
    size = [r["onnx_size_mb"] for r in rows]

    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(11.0, 4.0))
    x = np.arange(len(names))
    w = 0.25
    ax1.bar(x - w, acc, width=w, label="Test Acc (%)", color="#2563EB")
    ax1.bar(x, sens, width=w, label="Malignant Sens (%)", color="#DC2626")
    ax1.bar(x + w, lesion_pct, width=w, label="XAI Lesion Focus (%)", color="#10B981")
    ax1.set_xticks(x, names, fontsize=8)
    ax1.set_ylim(0, 105)
    ax1.set_ylabel("Score (%)")
    ax1.set_title("Clinical Performance & XAI Lesion Focus")
    ax1.legend(fontsize=8)

    ax2_t = ax2.twinx()
    b1 = ax2.bar(x - 0.18, lat, width=0.34, label="Dual-Output ONNX CPU (ms)", color="#7C3AED")
    b2 = ax2_t.bar(x + 0.18, size, width=0.34, label="ONNX Size (MB)", color="#F59E0B")
    ax2.set_xticks(x, names, fontsize=8)
    ax2.set_ylabel("Latency (ms) — lower is better", color="#7C3AED")
    ax2_t.set_ylabel("Model Size (MB) — lower is better", color="#B45309")
    ax2.set_title("On-Device Efficiency (Logit + CAM Single Pass)")
    ax2.legend(handles=[b1, b2], loc="upper right", fontsize=8)

    ax1.spines["top"].set_visible(False)
    ax1.spines["right"].set_visible(False)
    ax2.spines["top"].set_visible(False)
    fig.tight_layout()
    return fig


def main() -> None:
    st.set_page_config(
        page_title="DermaScan — MobileNetV3 + Grad-CAM XAI Studio",
        page_icon="🔬",
        layout="wide",
    )

    st.title("🔬 DermaScan: MobileNetV3 + Grad-CAM On-Device XAI Studio")
    st.caption(
        "On-device early skin cancer (melanoma) detection using MobileNetV3, true Grad-CAM, "
        "zero-backprop dual-output Android ONNX CAM, and quantitative XAI evaluation."
    )
    st.warning(
        "**Research & Educational Proof-of-Concept Only:** Experimental deep learning predictions and "
        "Grad-CAM visualizations are **not** a substitute for professional dermatological diagnosis."
    )

    tab_xai, tab_eval, tab_bench, tab_android = st.tabs(
        [
            "🔬 Lesion Analysis & Grad-CAM",
            "📊 Clinical Evaluation & Thresholds",
            "🧠 XAI Faithfulness & V2 vs. V3 Benchmark",
            "📱 Android On-Device ONNX Bundle",
        ]
    )

    archs = available_archs()

    # --- Tab 1: Dual-Pathway Analysis + Grad-CAM ---
    with tab_xai:
        if not archs:
            st.info(
                f"No checkpoints found in `{CHECKPOINTS_DIR}`. Run `uv run dermascan train --arch all`."
            )
        else:
            c_left, c_right = st.columns([1, 1.45], gap="large")
            with c_left:
                arch = st.selectbox(
                    "Model Architecture", options=archs, format_func=lambda a: ARCH_DISPLAY_NAMES[a]
                )
                threshold = st.slider(
                    "Malignancy Threshold (lower = fewer False Negatives)", 0.20, 0.80, 0.50, 0.05
                )

                samples = list_sample_images()
                src_opts = (
                    ["Held-Out Sample", "Upload Image", "Webcam Capture (ROI)"]
                    if samples
                    else ["Upload Image", "Webcam Capture (ROI)"]
                )
                src = st.radio("Input Source", options=src_opts, horizontal=True)

                raw_img: Image.Image | None = None
                if src == "Held-Out Sample" and samples:
                    pick = st.selectbox("Sample Dermoscopic Lesion", list(samples.keys()))
                    raw_img = Image.open(samples[pick]).convert("RGB")
                elif src == "Upload Image":
                    up = st.file_uploader(
                        "Upload JPG/PNG skin lesion", type=["jpg", "jpeg", "png", "webp"]
                    )
                    if up is not None:
                        raw_img = Image.open(up).convert("RGB")
                else:
                    cam = st.camera_input("Capture Skin Lesion ROI")
                    if cam is not None:
                        raw_img = Image.open(cam).convert("RGB")

                roi_img: Image.Image | None = None
                if raw_img is not None:
                    roi_frac = st.slider("Center ROI Crop", 0.40, 1.00, 1.00, 0.05)
                    roi_img = crop_center_roi(raw_img, roi_frac)
                    st.image(roi_img, caption="Input Dermoscopic ROI", width="stretch")

            with c_right:
                if roi_img is None:
                    st.info(
                        "Select a held-out sample, upload an image, or capture an ROI to run Grad-CAM XAI."
                    )
                else:
                    ckpt_path = CHECKPOINTS_DIR / f"{arch}_best.pt"
                    onnx_path = ANDROID_EXPORT_DIR / f"{arch}_xai.onnx"
                    model = cached_pytorch_model(str(ckpt_path))
                    rgb_224 = to_rgb_array(roi_img, resize_to=224)
                    pt_gcam = compute_pytorch_gradcam(model, roi_img)

                    if onnx_path.exists():
                        ox_res = predict_onnx_xai(
                            roi_img,
                            cached_onnx_session(str(onnx_path)),
                            arch=arch,
                            threshold=threshold,
                        )
                        assert ox_res.cam_map is not None
                        cos_sim, _ = compare_cam_maps(pt_gcam.cam_map, ox_res.cam_map)
                        onnx_overlay = overlay_gradcam(rgb_224, ox_res.cam_map)
                        mal_prob, ben_prob, pred_lbl, lat_ms = (
                            ox_res.malignant_prob,
                            ox_res.benign_prob,
                            ox_res.predicted_label,
                            ox_res.latency_ms,
                        )
                    else:
                        mal_prob = pt_gcam.malignant_prob
                        ben_prob = 1.0 - mal_prob
                        pred_lbl = "Malignant" if mal_prob >= threshold else "Benign"
                        lat_ms = 0.0
                        cos_sim = 1.0
                        onnx_overlay = pt_gcam.overlay_rgb

                    m1, m2, m3, m4 = st.columns(4)
                    m1.metric("Prediction", pred_lbl)
                    m2.metric("P(Malignant)", f"{mal_prob * 100:.2f}%")
                    m3.metric("ONNX CPU Latency", f"{lat_ms:.2f} ms" if lat_ms > 0 else "PyTorch")
                    m4.metric("On-Device CAM Parity", f"{cos_sim:.4f}")

                    fig_p = render_prob_chart(ben_prob, mal_prob, threshold)
                    st.pyplot(fig_p)
                    plt.close(fig_p)

                    viz = run_visualization_pipeline(rgb_224, resize_to=224)
                    st.subheader("Explainable AI: PyTorch Grad-CAM vs. On-Device ONNX CAM")
                    fig_xai = render_xai_comparison_panel(
                        rgb_224,
                        pt_gcam.overlay_rgb,
                        onnx_overlay,
                        viz.soft_segmented,
                        title=f"{ARCH_DISPLAY_NAMES[arch]} — Grad-CAM vs Zero-Backprop ONNX CAM (Cos={cos_sim:.4f})",
                    )
                    st.pyplot(fig_xai)
                    plt.close(fig_xai)

                    with st.expander(
                        "View 5-Stage OpenCV Visual Aid Pipeline (Hair Removal -> Soft Segmentation)"
                    ):
                        fig_v = render_visualization_strip(viz)
                        st.pyplot(fig_v)
                        plt.close(fig_v)

    # --- Tab 2: Clinical Evaluation ---
    with tab_eval:
        eval_files = {
            a: CHECKPOINTS_DIR / f"{a}_eval.json"
            for a in SUPPORTED_ARCHS
            if (CHECKPOINTS_DIR / f"{a}_eval.json").exists()
        }
        if not eval_files:
            st.info("Run `uv run dermascan benchmark` to generate evaluation reports.")
        else:
            ev_arch = st.selectbox(
                "Evaluated Architecture",
                list(eval_files.keys()),
                format_func=lambda a: ARCH_DISPLAY_NAMES[a],
                key="ev_sel",
            )
            rep = json.loads(eval_files[ev_arch].read_text(encoding="utf-8"))
            m = rep["metrics"]

            k1, k2, k3, k4, k5 = st.columns(5)
            k1.metric("Test Accuracy", f"{m['accuracy'] * 100:.2f}%")
            k2.metric("Malignant Sensitivity", f"{m['malignant_sensitivity'] * 100:.2f}%")
            k3.metric("Benign Specificity", f"{m['benign_specificity'] * 100:.2f}%")
            k4.metric("ROC-AUC", f"{m['roc_auc']:.4f}")
            k5.metric("Error Rate", f"{m['error_rate_pct']:.2f}%")

            c1, c2 = st.columns(2, gap="large")
            with c1:
                fig_cm = render_confusion_matrix(
                    m["tn"],
                    m["fp"],
                    m["fn"],
                    m["tp"],
                    f"Confusion Matrix — {ARCH_DISPLAY_NAMES[ev_arch]}",
                )
                st.pyplot(fig_cm)
                plt.close(fig_cm)
            with c2:
                fig_t = render_threshold_curve(rep["threshold_sweep"])
                st.pyplot(fig_t)
                plt.close(fig_t)

            hist_p = CHECKPOINTS_DIR / f"{ev_arch}_history.json"
            if hist_p.exists():
                fig_lc = render_learning_curves(
                    json.loads(hist_p.read_text(encoding="utf-8")), ARCH_DISPLAY_NAMES[ev_arch]
                )
                st.pyplot(fig_lc)
                plt.close(fig_lc)

    # --- Tab 3: Unified Benchmark & XAI Faithfulness ---
    with tab_bench:
        comp_p = CHECKPOINTS_DIR / "comparison_report.json"
        if not comp_p.exists():
            st.info(
                "Run `uv run dermascan benchmark` to populate the clinical + XAI + latency comparison."
            )
        else:
            rows = json.loads(comp_p.read_text(encoding="utf-8"))
            st.subheader(
                "MobileNetV2 vs. MobileNetV3: Clinical, XAI Faithfulness & On-Device Efficiency"
            )
            st.dataframe(
                [
                    {
                        "Architecture": r["display_name"],
                        "Acc (%)": round(r["test_accuracy"] * 100, 2),
                        "Sens (%)": round(r["malignant_sensitivity"] * 100, 2),
                        "Spec (%)": round(r["benign_specificity"] * 100, 2),
                        "ROC-AUC": round(r["roc_auc"], 4),
                        "CAM Cosine": round(r["xai_cam_cosine_sim"], 4),
                        "Lesion Focus (%)": round(r["xai_lesion_energy_ratio"] * 100, 1),
                        "Deletion Drop": round(r["xai_deletion_drop"], 4),
                        "ONNX (MB)": round(r["onnx_size_mb"], 2),
                        "CPU (ms)": round(r["onnx_cpu_ms"], 2),
                        "FPS": round(r["onnx_cpu_fps"], 1),
                    }
                    for r in rows
                ],
                width="stretch",
            )
            fig_b = render_benchmark_charts(rows)
            st.pyplot(fig_b)
            plt.close(fig_b)

    # --- Tab 4: Android On-Device Bundle ---
    with tab_android:
        manifest_p = ANDROID_EXPORT_DIR / "model_manifest.json"
        st.subheader("Android On-Device ONNX Runtime Mobile Bundle (`logit + cam_map`)")
        st.markdown(
            "Each exported `.onnx` model wraps the MobileNet backbone and linear head into a **single-pass "
            "dual-output graph** emitting both `logit` (`[1, 1]`) and `cam_map` (`[1, 1, 7, 7]`), enabling "
            "real-time Grad-CAM heatmaps on mid-range Android devices (e.g., Realme 8 / MediaTek Helio G95) "
            "with **zero backpropagation on device**."
        )
        if manifest_p.exists():
            st.json(json.loads(manifest_p.read_text(encoding="utf-8")))
        else:
            st.info(
                "Run `uv run dermascan export-android --arch all` to generate the Android bundle manifest."
            )


if __name__ == "__main__":
    main()
