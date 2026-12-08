"""Explainable AI (Grad-CAM), On-Device CAM parity, and quantitative XAI evaluation.

Implements Selvaraju et al. (2017) Grad-CAM on the final MobileNet convolutional
layer (`features[-1]`) and evaluates:
1. On-Device XAI Stability: Cosine similarity & Pearson correlation between PyTorch
   backward Grad-CAM and single-pass ONNX Runtime CAM (`DualOutputCAMWrapper`).
2. Lesion Focus Energy Ratio & Hotspot IoU: Alignment between Grad-CAM activation
   and the Otsu dermoscopic lesion mask.
3. Deletion Faithfulness: Malignancy confidence drop when masking the top-20%
   highest-activated Grad-CAM pixels.
"""

from __future__ import annotations

import json
from dataclasses import asdict, dataclass
from pathlib import Path

import cv2
import matplotlib.pyplot as plt
import numpy as np
import onnxruntime as ort
import torch
from PIL import Image

from dermascan.config import CHECKPOINTS_DIR, DEFAULT_DATASET_DIR
from dermascan.data import get_eval_transforms, load_rgb_image
from dermascan.modeling.evaluate import create_onnx_session, predict_onnx_xai
from dermascan.modeling.models import (
    ARCH_DISPLAY_NAMES,
    MelanomaClassifier,
    ModelArch,
    load_checkpoint,
)
from dermascan.xai.visualize import run_visualization_pipeline, to_rgb_array


@dataclass(frozen=True)
class GradCAMResult:
    """Single-image Grad-CAM output and heatmap overlay."""

    cam_map: np.ndarray  # float32 (224, 224) in [0, 1]
    overlay_rgb: np.ndarray  # uint8 (224, 224, 3)
    malignant_prob: float


@dataclass(frozen=True)
class XAISampleMetrics:
    """Quantitative XAI evaluation metrics for one dermoscopic image."""

    cam_cosine_similarity: float
    cam_pearson_corr: float
    lesion_energy_ratio: float
    hotspot_lesion_iou: float
    deletion_prob_drop: float


@dataclass(frozen=True)
class XAIDatasetReport:
    """Aggregated quantitative XAI evaluation across held-out test lesions."""

    arch: ModelArch
    display_name: str
    num_samples: int
    mean_cam_cosine_sim: float
    mean_cam_pearson_corr: float
    mean_lesion_energy_ratio: float
    mean_hotspot_lesion_iou: float
    mean_deletion_prob_drop: float


def compute_pytorch_gradcam(
    model: MelanomaClassifier,
    image_source: str | Path | Image.Image,
    device: str | torch.device = "cpu",
    alpha: float = 0.45,
) -> GradCAMResult:
    """Compute true Grad-CAM via forward & backward hooks on `model.features[-1]`."""
    rgb_img = load_rgb_image(image_source)
    rgb_224 = to_rgb_array(rgb_img, resize_to=224)
    input_tensor = get_eval_transforms(224)(rgb_img).unsqueeze(0).to(device)

    activations: list[torch.Tensor] = []
    gradients: list[torch.Tensor] = []

    target_layer = model.get_target_conv_layer()

    def _fwd_hook(_module, _inp, output):
        activations.append(output.detach())

    def _bwd_hook(_module, _grad_in, grad_out):
        gradients.append(grad_out[0].detach())

    h_fwd = target_layer.register_forward_hook(_fwd_hook)
    h_bwd = target_layer.register_full_backward_hook(_bwd_hook)

    model.eval()
    try:
        with torch.enable_grad():
            model.zero_grad(set_to_none=True)
            logit = model(input_tensor)
            logit.backward()
    finally:
        h_fwd.remove()
        h_bwd.remove()

    act = activations[0].squeeze(0)  # (C, H, W)
    grad = gradients[0].squeeze(0)  # (C, H, W)
    weights = grad.mean(dim=(1, 2))  # alpha_k: (C,)

    cam = torch.relu(torch.sum(weights[:, None, None] * act, dim=0)).cpu().numpy()
    cam_max = float(np.max(cam))
    cam = cam / cam_max if cam_max > 1e-06 else np.zeros_like(cam, dtype=np.float32)

    cam_224 = cv2.resize(cam.astype(np.float32), (224, 224), interpolation=cv2.INTER_LINEAR)
    cam_224 = np.clip(cam_224, 0.0, 1.0)
    overlay = overlay_gradcam(rgb_224, cam_224, alpha=alpha)
    mal_prob = float(torch.sigmoid(logit.detach()).item())

    return GradCAMResult(cam_map=cam_224, overlay_rgb=overlay, malignant_prob=mal_prob)


def overlay_gradcam(
    rgb_image: np.ndarray,
    cam_map: np.ndarray,
    alpha: float = 0.45,
) -> np.ndarray:
    """Blend a normalized [0, 1] Grad-CAM heatmap onto an RGB image using JET colormap."""
    h, w = rgb_image.shape[:2]
    cam_resized = cv2.resize(cam_map.astype(np.float32), (w, h), interpolation=cv2.INTER_LINEAR)
    heatmap_u8 = np.clip(cam_resized * 255.0, 0, 255).astype(np.uint8)
    heatmap_bgr = cv2.applyColorMap(heatmap_u8, cv2.COLORMAP_JET)
    heatmap_rgb = cv2.cvtColor(heatmap_bgr, cv2.COLOR_BGR2RGB)
    blended = (1.0 - alpha) * rgb_image.astype(np.float32) + alpha * heatmap_rgb.astype(np.float32)
    result: np.ndarray = np.clip(blended, 0, 255).astype(np.uint8)
    return result


def compare_cam_maps(cam_a: np.ndarray, cam_b: np.ndarray) -> tuple[float, float]:
    """Compute (cosine_similarity, pearson_correlation) between two 2D CAM heatmaps."""
    a = np.asarray(cam_a, dtype=np.float64).reshape(-1)
    b = np.asarray(cam_b, dtype=np.float64).reshape(-1)

    norm_a = float(np.linalg.norm(a))
    norm_b = float(np.linalg.norm(b))
    cosine = float(np.dot(a, b) / (norm_a * norm_b)) if (norm_a > 1e-12 and norm_b > 1e-12) else 1.0

    std_a = float(np.std(a))
    std_b = float(np.std(b))
    if std_a > 1e-12 and std_b > 1e-12:
        pearson = float(np.corrcoef(a, b)[0, 1])
    else:
        pearson = 1.0 if np.allclose(a, b, atol=1e-5) else 0.0
    return cosine, pearson


def evaluate_xai_sample(
    model: MelanomaClassifier,
    image_source: str | Path | Image.Image,
    onnx_session: ort.InferenceSession | None = None,
    deletion_top_fraction: float = 0.20,
    hotspot_threshold: float = 0.50,
) -> XAISampleMetrics:
    """Compute stability, lesion-alignment, and deletion faithfulness metrics on one image."""
    rgb_img = load_rgb_image(image_source)
    rgb_224 = to_rgb_array(rgb_img, resize_to=224)

    gcam = compute_pytorch_gradcam(model, rgb_img)
    cam = gcam.cam_map

    # 1. On-Device ONNX CAM stability vs PyTorch backward Grad-CAM
    if onnx_session is not None:
        onnx_res = predict_onnx_xai(rgb_img, onnx_session, arch=model.arch)
        assert onnx_res.cam_map is not None
        cos_sim, pearson = compare_cam_maps(cam, onnx_res.cam_map)
    else:
        cos_sim, pearson = 1.0, 1.0

    # 2. Lesion Focus Energy Ratio & Hotspot IoU against Otsu lesion mask
    viz = run_visualization_pipeline(rgb_224, resize_to=224)
    lesion_mask = (viz.otsu_mask > 0).astype(np.float32)
    total_energy = float(np.sum(cam))
    lesion_energy = float(np.sum(cam * lesion_mask))
    energy_ratio = lesion_energy / total_energy if total_energy > 1e-8 else 0.0

    hotspot_mask = (cam >= hotspot_threshold).astype(np.float32)
    inter = float(np.sum((hotspot_mask > 0) & (lesion_mask > 0)))
    union = float(np.sum((hotspot_mask > 0) | (lesion_mask > 0)))
    iou = inter / union if union > 0 else 0.0

    # 3. Deletion Faithfulness: mask top-20% Grad-CAM pixels with mean image color
    cutoff = float(np.quantile(cam, 1.0 - deletion_top_fraction))
    masked_rgb = rgb_224.copy()
    mean_color = np.mean(rgb_224.reshape(-1, 3), axis=0).astype(np.uint8)
    masked_rgb[cam >= cutoff] = mean_color

    masked_tensor = get_eval_transforms(224)(Image.fromarray(masked_rgb)).unsqueeze(0)
    with torch.inference_mode():
        masked_prob = float(torch.sigmoid(model(masked_tensor)).item())
    deletion_drop = float(gcam.malignant_prob - masked_prob)

    return XAISampleMetrics(
        cam_cosine_similarity=cos_sim,
        cam_pearson_corr=pearson,
        lesion_energy_ratio=energy_ratio,
        hotspot_lesion_iou=iou,
        deletion_prob_drop=deletion_drop,
    )


def evaluate_xai_dataset(
    checkpoint_path: str | Path,
    onnx_xai_path: str | Path | None = None,
    data_dir: str | Path = DEFAULT_DATASET_DIR,
    output_dir: str | Path = CHECKPOINTS_DIR,
    max_samples: int = 60,
    save_json: bool = True,
) -> XAIDatasetReport:
    """Aggregate quantitative XAI metrics across held-out malignant & benign test images."""
    model, ckpt = load_checkpoint(checkpoint_path, device="cpu")
    arch: ModelArch = ckpt["arch"]
    session = (
        create_onnx_session(onnx_xai_path)
        if (onnx_xai_path and Path(onnx_xai_path).exists())
        else None
    )

    test_root = Path(data_dir) / "test"
    mal_files = sorted((test_root / "malignant").glob("*.jpg"))
    ben_files = sorted((test_root / "benign").glob("*.jpg"))
    half = max(1, max_samples // 2)
    sample_files = mal_files[:half] + ben_files[: max_samples - min(len(mal_files), half)]

    results = [evaluate_xai_sample(model, p, onnx_session=session) for p in sample_files]

    report = XAIDatasetReport(
        arch=arch,
        display_name=ARCH_DISPLAY_NAMES[arch],
        num_samples=len(results),
        mean_cam_cosine_sim=float(np.mean([r.cam_cosine_similarity for r in results])),
        mean_cam_pearson_corr=float(np.mean([r.cam_pearson_corr for r in results])),
        mean_lesion_energy_ratio=float(np.mean([r.lesion_energy_ratio for r in results])),
        mean_hotspot_lesion_iou=float(np.mean([r.hotspot_lesion_iou for r in results])),
        mean_deletion_prob_drop=float(np.mean([r.deletion_prob_drop for r in results])),
    )

    if save_json:
        out_dir = Path(output_dir)
        out_dir.mkdir(parents=True, exist_ok=True)
        (out_dir / f"{arch}_xai_eval.json").write_text(
            json.dumps(asdict(report), indent=2), encoding="utf-8"
        )

    return report


def render_xai_comparison_panel(
    original_rgb: np.ndarray,
    pytorch_overlay: np.ndarray,
    onnx_overlay: np.ndarray,
    soft_seg_rgb: np.ndarray,
    title: str = "Explainable AI (Grad-CAM) & Lesion Visual Aid",
) -> plt.Figure:
    """Render a 4-panel figure comparing Original, PyTorch Grad-CAM, On-Device ONNX CAM, and Soft Seg."""
    panels = [
        ("Original Dermoscopic ROI", original_rgb),
        ("PyTorch Grad-CAM", pytorch_overlay),
        ("On-Device ONNX CAM", onnx_overlay),
        ("OpenCV Soft Segmentation", soft_seg_rgb),
    ]
    fig, axes = plt.subplots(1, 4, figsize=(13, 3.2))
    for ax, (label, img) in zip(axes, panels, strict=False):
        ax.imshow(img)
        ax.set_title(label, fontsize=9)
        ax.axis("off")
    fig.suptitle(title, fontsize=11, fontweight="bold")
    fig.tight_layout()
    return fig
