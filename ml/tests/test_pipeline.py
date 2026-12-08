"""End-to-end tests for clinical metrics and synthetic train -> eval -> Android ONNX export."""

from __future__ import annotations

from pathlib import Path

import pytest
from PIL import Image, ImageDraw

from dermascan.export import export_android_bundle
from dermascan.modeling.evaluate import compute_clinical_metrics, evaluate_checkpoint
from dermascan.modeling.train import train_two_stage


def _make_lesion(dark: bool) -> Image.Image:
    img = Image.new("RGB", (224, 224), color=(215, 175, 150))
    draw = ImageDraw.Draw(img)
    draw.ellipse((64, 64, 160, 160), fill=(70, 40, 30) if dark else (175, 130, 105))
    return img


def test_clinical_metrics_equations() -> None:
    y_true = [0] * 359 + [1] * 300
    y_prob = [0.1] * 296 + [0.9] * 63 + [0.1] * 35 + [0.9] * 265
    m = compute_clinical_metrics(y_true, y_prob, threshold=0.5)
    assert (m.tn, m.fp, m.fn, m.tp) == (296, 63, 35, 265)
    assert pytest.approx(m.accuracy, abs=1e-4) == 561 / 659
    assert pytest.approx(m.malignant_sensitivity, abs=1e-4) == 265 / 300
    assert pytest.approx(m.benign_specificity, abs=1e-4) == 296 / 359


def test_synthetic_train_eval_and_android_bundle(tmp_path: Path) -> None:
    data_root = tmp_path / "data"
    for split in ("train", "val", "test"):
        for cls_name, dark in (("benign", False), ("malignant", True)):
            folder = data_root / split / cls_name
            folder.mkdir(parents=True, exist_ok=True)
            for idx in range(4):
                _make_lesion(dark).save(folder / f"{cls_name}_{idx}.jpg")

    ckpt_dir = tmp_path / "ckpts"
    summary = train_two_stage(
        arch="mobilenet_v3_small",
        data_dir=data_root,
        output_dir=ckpt_dir,
        stage1_epochs=1,
        stage2_epochs=1,
        batch_size=4,
        device_name="cpu",
        pretrained=False,
        verbose=False,
    )
    assert summary.checkpoint_path.exists()

    ev = evaluate_checkpoint(summary.checkpoint_path, data_dir=data_root, output_dir=ckpt_dir)
    assert ev.metrics.num_samples == 8
    assert len(ev.threshold_sweep) == 11

    export_dir = tmp_path / "android"
    exports = export_android_bundle(
        archs=("mobilenet_v3_small",),
        checkpoints_dir=ckpt_dir,
        export_dir=export_dir,
        benchmark_runs=2,
    )
    assert len(exports) == 1
    assert (export_dir / "model_manifest.json").exists()
    assert exports[0].cam_cosine_similarity > 0.999
