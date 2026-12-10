"""Shared cached loaders, XAI inference helpers, and ECharts builders for Dekko Studio."""

from __future__ import annotations

import io
import json
from pathlib import Path
from typing import Any

import pandas as pd
import streamlit as st
from PIL import Image

from dekko.config import CHECKPOINTS_DIR, SHARED_MODELS_DIR, SHARED_SAMPLES_DIR
from dekko.modeling.evaluate import create_onnx_session, predict_onnx_xai
from dekko.modeling.models import (
    SUPPORTED_ARCHS,
    ModelArch,
    load_checkpoint,
)
from dekko.xai.gradcam import (
    compare_cam_maps,
    compute_pytorch_gradcam,
    overlay_gradcam,
)
from dekko.xai.visualize import (
    run_visualization_pipeline,
    to_rgb_array,
)

ANDROID_EXPORT_DIR = SHARED_MODELS_DIR
SAMPLES_DIR = SHARED_SAMPLES_DIR


@st.cache_resource(max_entries=3, show_spinner="Loading PyTorch checkpoint...")
def cached_pytorch_model(ckpt_path_str: str):
    model, _ = load_checkpoint(ckpt_path_str, device="cpu")
    return model


@st.cache_resource(max_entries=3, show_spinner="Loading on-device ONNX XAI session...")
def cached_onnx_session(onnx_path_str: str):
    return create_onnx_session(onnx_path_str)


@st.cache_data(ttl="5m", max_entries=16)
def list_sample_images() -> dict[str, str]:
    if not SAMPLES_DIR.exists():
        return {}
    exts = {".jpg", ".jpeg", ".png", ".webp"}
    return {
        p.stem.replace("_", " ").title(): str(p)
        for p in sorted(SAMPLES_DIR.iterdir())
        if p.suffix.lower() in exts
    }


@st.cache_data(ttl="5m", max_entries=4)
def available_archs() -> list[ModelArch]:
    return [a for a in SUPPORTED_ARCHS if (CHECKPOINTS_DIR / f"{a}_best.pt").exists()]


@st.cache_data(ttl="5m", max_entries=16)
def load_json_report(path_str: str) -> Any:
    return json.loads(Path(path_str).read_text(encoding="utf-8"))


@st.cache_data(max_entries=16, show_spinner=False)
def run_cached_xai_analysis(arch: ModelArch, roi_png_bytes: bytes) -> dict[str, Any]:
    """Run PyTorch Grad-CAM, optional ONNX XAI inference, and OpenCV visualization."""
    roi_img = Image.open(io.BytesIO(roi_png_bytes)).convert("RGB")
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
            threshold=0.5,
        )
        assert ox_res.cam_map is not None
        cos_sim, _ = compare_cam_maps(pt_gcam.cam_map, ox_res.cam_map)
        onnx_overlay = overlay_gradcam(rgb_224, ox_res.cam_map)
        mal_prob = ox_res.malignant_prob
        ben_prob = ox_res.benign_prob
        lat_ms = ox_res.latency_ms
    else:
        mal_prob = pt_gcam.malignant_prob
        ben_prob = 1.0 - mal_prob
        lat_ms = 0.0
        cos_sim = 1.0
        onnx_overlay = pt_gcam.overlay_rgb

    viz = run_visualization_pipeline(rgb_224, resize_to=224)
    return {
        "rgb_224": rgb_224,
        "pt_overlay": pt_gcam.overlay_rgb,
        "onnx_overlay": onnx_overlay,
        "mal_prob": float(mal_prob),
        "ben_prob": float(ben_prob),
        "lat_ms": float(lat_ms),
        "cos_sim": float(cos_sim),
        "viz": viz,
    }


def crop_center_roi(image: Image.Image, fraction: float) -> Image.Image:
    if fraction >= 0.99:
        return image
    w, h = image.size
    side = int(min(w, h) * fraction)
    left = max(0, (w - side) // 2)
    top = max(0, (h - side) // 2)
    return image.crop((left, top, left + side, top + side))


def image_to_png_bytes(image: Image.Image) -> bytes:
    buf = io.BytesIO()
    image.save(buf, format="PNG")
    return buf.getvalue()


def render_prob_chart(benign_prob: float, malignant_prob: float, threshold: float) -> None:
    df = pd.DataFrame(
        {
            "Class": ["Benign", "Malignant"],
            "Probability": [benign_prob, malignant_prob],
        }
    )
    mal_color = "#DC2626" if malignant_prob >= threshold else "#F97316"
    st.echarts_chart(
        {
            "tooltip": {
                "trigger": "axis",
                "axisPointer": {"type": "shadow"},
                "valueFormatter": "percent",
            },
            "dataset": {"source": df},
            "grid": {"left": 80, "right": 48, "top": 24, "bottom": 32},
            "xAxis": {
                "type": "value",
                "min": 0,
                "max": 1,
                "axisLabel": {"formatter": "percent"},
            },
            "yAxis": {"type": "category"},
            "series": [
                {
                    "type": "bar",
                    "encode": {"x": "Probability", "y": "Class"},
                    "barWidth": "48%",
                    "label": {"show": True, "position": "right", "formatter": "percent"},
                    "data": [
                        {"value": [benign_prob, "Benign"], "itemStyle": {"color": "#10B981"}},
                        {"value": [malignant_prob, "Malignant"], "itemStyle": {"color": mal_color}},
                    ],
                    "markLine": {
                        "symbol": "none",
                        "lineStyle": {"type": "dashed", "width": 2},
                        "label": {
                            "formatter": f"Threshold ({threshold:.0%})",
                            "position": "insideEndTop",
                        },
                        "data": [{"xAxis": threshold}],
                    },
                }
            ],
        },
        height=200,
        key="prob_chart",
        alt=(
            f"Predicted class probabilities: Malignant {malignant_prob:.1%} and "
            f"Benign {benign_prob:.1%} against a {threshold:.0%} decision threshold"
        ),
    )


def render_confusion_matrix(tn: int, fp: int, fn: int, tp: int, title: str) -> None:
    df = pd.DataFrame(
        [
            {"Predicted": "Benign", "Actual": "Malignant", "Count": fn, "Tag": "FN"},
            {"Predicted": "Malignant", "Actual": "Malignant", "Count": tp, "Tag": "TP"},
            {"Predicted": "Benign", "Actual": "Benign", "Count": tn, "Tag": "TN"},
            {"Predicted": "Malignant", "Actual": "Benign", "Count": fp, "Tag": "FP"},
        ]
    )
    max_val = max(tn, fp, fn, tp, 1)
    st.markdown(f"**{title}**")
    st.echarts_chart(
        {
            "tooltip": {"position": "top"},
            "dataset": {"source": df},
            "grid": {"left": 80, "right": 24, "top": 16, "bottom": 48},
            "xAxis": {
                "type": "category",
                "data": ["Benign", "Malignant"],
                "name": "Predicted",
                "nameLocation": "middle",
                "nameGap": 28,
            },
            "yAxis": {"type": "category", "data": ["Malignant", "Benign"], "name": "Actual"},
            "visualMap": {
                "min": 0,
                "max": max_val,
                "show": False,
                "inRange": {"color": ["#DBEAFE", "#1D4ED8"]},
            },
            "series": [
                {
                    "type": "heatmap",
                    "encode": {
                        "x": "Predicted",
                        "y": "Actual",
                        "value": "Count",
                        "tooltip": ["Actual", "Predicted", "Count", "Tag"],
                    },
                    "label": {"show": True, "formatter": "{@Count} ({@Tag})", "fontWeight": "bold"},
                }
            ],
        },
        height=300,
        key="confusion_matrix_chart",
        alt=f"{title}: TN={tn}, FP={fp}, FN={fn}, TP={tp}",
    )


def render_threshold_curve(sweep: list[dict[str, Any]]) -> None:
    df = pd.DataFrame(
        [
            {
                "Threshold": f"{p['threshold']:.2f}",
                "Malignant sensitivity": p["sensitivity"],
                "Benign specificity": p["specificity"],
                "Malignant F1": p["malignant_f1"],
            }
            for p in sweep
        ]
    )
    st.markdown("**Threshold trade-off: controlling false negatives**")
    st.echarts_chart(
        {
            "legend": {"top": 0},
            "tooltip": {"trigger": "axis", "valueFormatter": "percent"},
            "dataset": {"source": df},
            "grid": {"left": 56, "right": 20, "top": 40, "bottom": 40},
            "xAxis": {
                "type": "category",
                "name": "Threshold",
                "nameLocation": "middle",
                "nameGap": 24,
            },
            "yAxis": {"type": "value", "min": 0, "max": 1, "axisLabel": {"formatter": "percent"}},
            "series": [
                {
                    "type": "line",
                    "name": "Malignant sensitivity",
                    "encode": {"x": "Threshold", "y": "Malignant sensitivity"},
                },
                {
                    "type": "line",
                    "name": "Benign specificity",
                    "encode": {"x": "Threshold", "y": "Benign specificity"},
                },
                {
                    "type": "line",
                    "name": "Malignant F1",
                    "lineStyle": {"type": "dashed"},
                    "encode": {"x": "Threshold", "y": "Malignant F1"},
                },
            ],
        },
        height=300,
        key="threshold_curve_chart",
        alt="Malignant sensitivity, benign specificity, and malignant F1 across decision thresholds",
    )


def render_learning_curves(history: list[dict[str, Any]], title: str) -> None:
    df = pd.DataFrame(
        [
            {
                "Epoch": str(i + 1),
                "Train loss": h["train_loss"],
                "Val loss": h["val_loss"],
                "Train acc": h["train_acc"],
                "Val acc": h["val_acc"],
            }
            for i, h in enumerate(history)
        ]
    )
    s2_epoch = next((str(i + 1) for i, h in enumerate(history) if h["stage"] == 2), None)
    mark_line = (
        {
            "symbol": "none",
            "lineStyle": {"type": "dashed"},
            "label": {"formatter": "Stage 2 fine-tune"},
            "data": [{"xAxis": s2_epoch}],
        }
        if s2_epoch is not None
        else None
    )

    c_loss, c_acc = st.columns(2, gap="large")
    with c_loss:
        st.markdown(f"**{title} — BCE loss**")
        loss_series: list[dict[str, Any]] = [
            {"type": "line", "name": "Train loss", "encode": {"x": "Epoch", "y": "Train loss"}},
            {"type": "line", "name": "Val loss", "encode": {"x": "Epoch", "y": "Val loss"}},
        ]
        if mark_line is not None:
            loss_series[0]["markLine"] = mark_line
        st.echarts_chart(
            {
                "legend": {"top": 0},
                "tooltip": {"trigger": "axis"},
                "dataset": {"source": df},
                "grid": {"left": 48, "right": 20, "top": 36, "bottom": 36},
                "xAxis": {"type": "category", "name": "Epoch"},
                "yAxis": {"type": "value"},
                "series": loss_series,
            },
            height=280,
            key="learning_loss_chart",
            alt=f"{title} training and validation BCE loss across {len(history)} epochs",
        )

    with c_acc:
        st.markdown(f"**{title} — accuracy**")
        acc_series: list[dict[str, Any]] = [
            {"type": "line", "name": "Train acc", "encode": {"x": "Epoch", "y": "Train acc"}},
            {"type": "line", "name": "Val acc", "encode": {"x": "Epoch", "y": "Val acc"}},
        ]
        if mark_line is not None:
            acc_series[0]["markLine"] = mark_line
        st.echarts_chart(
            {
                "legend": {"top": 0},
                "tooltip": {"trigger": "axis", "valueFormatter": "percent"},
                "dataset": {"source": df},
                "grid": {"left": 56, "right": 20, "top": 36, "bottom": 36},
                "xAxis": {"type": "category", "name": "Epoch"},
                "yAxis": {
                    "type": "value",
                    "min": 0,
                    "max": 1,
                    "axisLabel": {"formatter": "percent"},
                },
                "series": acc_series,
            },
            height=280,
            key="learning_acc_chart",
            alt=f"{title} training and validation accuracy across {len(history)} epochs",
        )


def render_benchmark_charts(rows: list[dict[str, Any]]) -> None:
    df = pd.DataFrame(
        [
            {
                "Architecture": r["display_name"],
                "Test acc": r["test_accuracy"],
                "Malignant sens": r["malignant_sensitivity"],
                "XAI lesion focus": r["xai_lesion_energy_ratio"],
                "ONNX CPU (ms)": r["onnx_cpu_ms"],
                "ONNX size (MB)": r["onnx_size_mb"],
            }
            for r in rows
        ]
    )

    c_clin, c_eff = st.columns(2, gap="large")
    with c_clin:
        st.markdown("**Clinical performance & XAI lesion focus**")
        st.echarts_chart(
            {
                "legend": {"top": 0},
                "tooltip": {
                    "trigger": "axis",
                    "axisPointer": {"type": "shadow"},
                    "valueFormatter": "percent",
                },
                "dataset": {"source": df},
                "grid": {"left": 56, "right": 20, "top": 40, "bottom": 40},
                "xAxis": {"type": "category"},
                "yAxis": {
                    "type": "value",
                    "min": 0,
                    "max": 1,
                    "axisLabel": {"formatter": "percent"},
                },
                "series": [
                    {
                        "type": "bar",
                        "name": "Test acc",
                        "encode": {"x": "Architecture", "y": "Test acc"},
                    },
                    {
                        "type": "bar",
                        "name": "Malignant sens",
                        "encode": {"x": "Architecture", "y": "Malignant sens"},
                    },
                    {
                        "type": "bar",
                        "name": "XAI lesion focus",
                        "encode": {"x": "Architecture", "y": "XAI lesion focus"},
                    },
                ],
            },
            height=320,
            key="benchmark_clinical_chart",
            alt="Test accuracy, malignant sensitivity, and XAI lesion focus compared across MobileNet architectures",
        )

    with c_eff:
        st.markdown("**On-device efficiency (logit + CAM single pass)**")
        st.echarts_chart(
            {
                "legend": {"top": 0},
                "tooltip": {"trigger": "axis", "axisPointer": {"type": "shadow"}},
                "dataset": {"source": df},
                "grid": {"left": 56, "right": 56, "top": 40, "bottom": 40},
                "xAxis": {"type": "category"},
                "yAxis": [
                    {"type": "value", "name": "Latency (ms)"},
                    {"type": "value", "name": "Size (MB)"},
                ],
                "series": [
                    {
                        "type": "bar",
                        "name": "ONNX CPU (ms)",
                        "yAxisIndex": 0,
                        "encode": {"x": "Architecture", "y": "ONNX CPU (ms)"},
                    },
                    {
                        "type": "bar",
                        "name": "ONNX size (MB)",
                        "yAxisIndex": 1,
                        "encode": {"x": "Architecture", "y": "ONNX size (MB)"},
                    },
                ],
            },
            height=320,
            key="benchmark_efficiency_chart",
            alt="Dual-output ONNX CPU latency in milliseconds and model size in megabytes across architectures",
        )
