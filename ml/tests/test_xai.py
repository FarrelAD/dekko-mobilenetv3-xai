"""Tests for PyTorch Grad-CAM, On-Device ONNX CAM equivalence (>0.999), and XAI metrics."""

from __future__ import annotations

from pathlib import Path

import numpy as np
import torch
from PIL import Image, ImageDraw

from dermascan.export import export_android_onnx
from dermascan.modeling.evaluate import create_onnx_session, predict_onnx_xai
from dermascan.modeling.models import build_model
from dermascan.xai.gradcam import compare_cam_maps, compute_pytorch_gradcam, evaluate_xai_sample


def _synthetic_lesion() -> Image.Image:
    img = Image.new("RGB", (224, 224), color=(210, 170, 145))
    draw = ImageDraw.Draw(img)
    draw.ellipse((60, 60, 164, 164), fill=(65, 38, 28))
    return img


def test_gradcam_and_ondevice_onnx_cam_exact_parity(tmp_path: Path) -> None:
    torch.manual_seed(0)
    model = build_model("mobilenet_v3_small", pretrained=False)
    # Ensure positive linear weights so untrained test model produces a non-trivial spatial CAM map
    with torch.no_grad():
        model.get_linear_head().weight.abs_()
    model.eval()

    ckpt_path = tmp_path / "mobilenet_v3_small_best.pt"
    torch.save(
        {"arch": "mobilenet_v3_small", "dropout": 0.2, "state_dict": model.state_dict()}, ckpt_path
    )

    exp = export_android_onnx(ckpt_path, export_dir=tmp_path / "android", benchmark_runs=2)
    assert Path(exp.onnx_path).exists()
    assert exp.max_prob_diff < 1e-4
    assert exp.cam_cosine_similarity > 0.999

    img = _synthetic_lesion()
    pt_gcam = compute_pytorch_gradcam(model, img)
    assert pt_gcam.cam_map.shape == (224, 224)
    assert float(pt_gcam.cam_map.min()) >= 0.0
    assert float(pt_gcam.cam_map.max()) <= 1.0 + 1e-5
    assert pt_gcam.overlay_rgb.shape == (224, 224, 3)

    sess = create_onnx_session(exp.onnx_path)
    ox_res = predict_onnx_xai(img, sess, arch="mobilenet_v3_small")
    assert ox_res.cam_map is not None

    cos_sim, pearson = compare_cam_maps(pt_gcam.cam_map, ox_res.cam_map)
    assert cos_sim > 0.999
    assert pearson > 0.999

    sample_metrics = evaluate_xai_sample(model, img, onnx_session=sess)
    assert sample_metrics.cam_cosine_similarity > 0.999
    assert 0.0 <= sample_metrics.lesion_energy_ratio <= 1.0
    assert 0.0 <= sample_metrics.hotspot_lesion_iou <= 1.0
    assert np.isfinite(sample_metrics.deletion_prob_drop)
