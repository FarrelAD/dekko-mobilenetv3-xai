"""Dual-output Android ONNX export (`logit + cam_map`) and unified clinical/XAI/edge benchmark."""

from __future__ import annotations

import json
import shutil
import time
from collections.abc import Sequence
from dataclasses import asdict, dataclass
from datetime import UTC, datetime
from pathlib import Path

import numpy as np
import onnx
import torch
from PIL import Image

from dekko.config import (
    ANDROID_ASSETS_DIR,
    CHECKPOINTS_DIR,
    DEFAULT_DATASET_DIR,
    SHARED_MODELS_DIR,
    SHARED_SAMPLES_DIR,
)
from dekko.data import IMAGENET_MEAN, IMAGENET_STD
from dekko.modeling.evaluate import create_onnx_session, evaluate_checkpoint, predict_onnx_xai
from dekko.modeling.models import (
    ARCH_DISPLAY_NAMES,
    SUPPORTED_ARCHS,
    DualOutputCAMWrapper,
    ModelArch,
    load_checkpoint,
)
from dekko.xai.gradcam import compare_cam_maps, compute_pytorch_gradcam, evaluate_xai_dataset


@dataclass(frozen=True)
class AndroidOnnxExport:
    """Export and parity verification report for a dual-output (`logit + cam_map`) ONNX model."""

    arch: ModelArch
    display_name: str
    onnx_path: str
    onnx_size_mb: float
    params_millions: float
    max_prob_diff: float
    cam_cosine_similarity: float
    cam_pearson_corr: float
    onnx_cpu_ms: float
    onnx_cpu_fps: float


@dataclass(frozen=True)
class UnifiedBenchmarkRow:
    """Combined clinical, XAI faithfulness, and on-device efficiency row."""

    arch: ModelArch
    display_name: str
    params_millions: float
    onnx_size_mb: float
    pytorch_cpu_ms: float
    onnx_cpu_ms: float
    onnx_cpu_fps: float
    test_accuracy: float
    malignant_sensitivity: float
    benign_specificity: float
    malignant_f1: float
    macro_f1: float
    roc_auc: float
    error_rate_pct: float
    test_loss: float
    xai_cam_cosine_sim: float
    xai_lesion_energy_ratio: float
    xai_deletion_drop: float


def _measure_dual_onnx_latency(
    onnx_path: Path,
    warmup: int = 5,
    runs: int = 20,
) -> tuple[float, float]:
    session = create_onnx_session(onnx_path)
    input_name = session.get_inputs()[0].name
    dummy = np.random.randn(1, 3, 224, 224).astype(np.float32)

    for _ in range(warmup):
        _ = session.run(None, {input_name: dummy})

    times: list[float] = []
    for _ in range(runs):
        t0 = time.perf_counter()
        _ = session.run(None, {input_name: dummy})
        times.append((time.perf_counter() - t0) * 1000.0)

    mean_ms = float(np.mean(times))
    fps = 1000.0 / mean_ms if mean_ms > 0 else 0.0
    return mean_ms, fps


def _measure_pytorch_cpu_latency(model: torch.nn.Module, warmup: int = 5, runs: int = 20) -> float:
    dummy = torch.randn(1, 3, 224, 224)
    with torch.inference_mode():
        for _ in range(warmup):
            _ = model(dummy)
        times: list[float] = []
        for _ in range(runs):
            t0 = time.perf_counter()
            _ = model(dummy)
            times.append((time.perf_counter() - t0) * 1000.0)
    return float(np.mean(times))


def export_android_onnx(
    checkpoint_path: str | Path,
    export_dir: str | Path = SHARED_MODELS_DIR,
    opset_version: int = 18,
    benchmark_runs: int = 20,
) -> AndroidOnnxExport:
    """Export a trained checkpoint to dual-output FP32 ONNX (`logit`, `cam_map`) for Android."""
    ckpt_path = Path(checkpoint_path)
    model, ckpt = load_checkpoint(ckpt_path, device="cpu")
    arch: ModelArch = ckpt["arch"]
    spec = model.get_spec()

    wrapper = DualOutputCAMWrapper(model)
    wrapper.eval()

    out_dir = Path(export_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    onnx_path = out_dir / f"{arch}_xai.onnx"

    dummy_input = torch.randn(1, 3, 224, 224)
    with torch.inference_mode():
        torch.onnx.export(
            wrapper,
            (dummy_input,),
            str(onnx_path),
            opset_version=opset_version,
            input_names=["input"],
            output_names=["logit", "cam_map"],
            dynamic_shapes=({0: torch.export.Dim("batch_size", min=1)},),
            dynamo=True,
            external_data=False,
        )

    exported_model = onnx.load(str(onnx_path))
    actual_opset = next(op.version for op in exported_model.opset_import if not op.domain)
    if actual_opset != opset_version:
        raise ValueError(
            f"Requested ONNX opset {opset_version}, but the exporter produced {actual_opset}."
        )
    onnx.checker.check_model(exported_model)

    # Verify both probability parity and exact Grad-CAM vs On-Device ONNX CAM equivalence
    rng = np.random.default_rng(42)
    test_img = Image.fromarray(
        rng.integers(40, 220, size=(224, 224, 3), dtype=np.uint8), mode="RGB"
    )

    pt_gcam = compute_pytorch_gradcam(model, test_img)
    ox_res = predict_onnx_xai(test_img, onnx_path, arch=arch)
    assert ox_res.cam_map is not None

    cos_sim, pearson = compare_cam_maps(pt_gcam.cam_map, ox_res.cam_map)
    prob_diff = abs(pt_gcam.malignant_prob - ox_res.malignant_prob)
    mean_ms, fps = _measure_dual_onnx_latency(onnx_path, warmup=5, runs=benchmark_runs)

    return AndroidOnnxExport(
        arch=arch,
        display_name=ARCH_DISPLAY_NAMES[arch],
        onnx_path=str(onnx_path),
        onnx_size_mb=onnx_path.stat().st_size / (1024 * 1024),
        params_millions=spec.params_millions,
        max_prob_diff=prob_diff,
        cam_cosine_similarity=cos_sim,
        cam_pearson_corr=pearson,
        onnx_cpu_ms=mean_ms,
        onnx_cpu_fps=fps,
    )


def sync_android_assets(
    models_dir: str | Path = SHARED_MODELS_DIR,
    samples_dir: str | Path = SHARED_SAMPLES_DIR,
    android_assets_dir: str | Path = ANDROID_ASSETS_DIR,
) -> tuple[int, int]:
    """Copy exported ONNX models, manifest, and sample images into Android `assets/`."""
    src_models = Path(models_dir)
    src_samples = Path(samples_dir)
    dst_root = Path(android_assets_dir)
    dst_models = dst_root / "models"
    dst_samples = dst_root / "samples"
    dst_models.mkdir(parents=True, exist_ok=True)
    dst_samples.mkdir(parents=True, exist_ok=True)

    model_count = 0
    for pattern in ("*.onnx", "model_manifest.json"):
        for src in src_models.glob(pattern):
            shutil.copy2(src, dst_models / src.name)
            model_count += 1

    sample_count = 0
    if src_samples.exists():
        for src in src_samples.iterdir():
            if src.is_file() and src.suffix.lower() in {".jpg", ".jpeg", ".png", ".webp"}:
                shutil.copy2(src, dst_samples / src.name)
                sample_count += 1

    return model_count, sample_count


def export_android_bundle(
    archs: Sequence[ModelArch] = SUPPORTED_ARCHS,
    checkpoints_dir: str | Path = CHECKPOINTS_DIR,
    export_dir: str | Path = SHARED_MODELS_DIR,
    benchmark_runs: int = 20,
    sync_android: bool = False,
    android_assets_dir: str | Path = ANDROID_ASSETS_DIR,
) -> list[AndroidOnnxExport]:
    """Export all available trained models and write `model_manifest.json`."""
    ckpt_root = Path(checkpoints_dir)
    out_dir = Path(export_dir)
    exports: list[AndroidOnnxExport] = []

    for arch in archs:
        ckpt_path = ckpt_root / f"{arch}_best.pt"
        if not ckpt_path.exists():
            continue
        exports.append(
            export_android_onnx(
                checkpoint_path=ckpt_path,
                export_dir=out_dir,
                benchmark_runs=benchmark_runs,
            )
        )

    manifest = {
        "schema_version": "1.0",
        "generated_at": datetime.now(UTC).isoformat(),
        "runtime_target": "ONNX Runtime Mobile (Android CPU / XNNPACK / NNAPI)",
        "disclaimer": "Research & educational proof-of-concept only. Not for clinical diagnosis.",
        "preprocessing": {
            "input_name": "input",
            "input_shape": [1, 3, 224, 224],
            "color_order": "RGB",
            "pixel_scale": "divide by 255.0 then normalize (x - mean) / std",
            "imagenet_mean": list(IMAGENET_MEAN),
            "imagenet_std": list(IMAGENET_STD),
        },
        "outputs": {
            "logit": {
                "shape": [1, 1],
                "postprocess": "p_malignant = 1 / (1 + exp(-logit))",
                "default_threshold": 0.50,
                "classes": ["Benign", "Malignant"],
            },
            "cam_map": {
                "shape": [1, 1, 7, 7],
                "postprocess": "normalize by max(cam_map), bilinear upsample to 224x224, apply JET colormap",
                "notes": "Mathematically identical to backward Grad-CAM on GAP->Linear head (zero backprop on device).",
            },
        },
        "models": [asdict(e) for e in exports],
    }

    out_dir.mkdir(parents=True, exist_ok=True)
    (out_dir / "model_manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    if sync_android:
        sync_android_assets(models_dir=out_dir, android_assets_dir=android_assets_dir)
    return exports


def run_unified_benchmark(
    archs: Sequence[ModelArch] = SUPPORTED_ARCHS,
    data_dir: str | Path = DEFAULT_DATASET_DIR,
    checkpoints_dir: str | Path = CHECKPOINTS_DIR,
    export_dir: str | Path = SHARED_MODELS_DIR,
    threshold: float = 0.5,
    runs: int = 20,
    xai_samples: int = 40,
) -> list[UnifiedBenchmarkRow]:
    """Run clinical evaluation, dual-output ONNX export, XAI faithfulness eval, and CPU latency benchmark."""
    ckpt_root = Path(checkpoints_dir)
    out_dir = Path(export_dir)
    rows: list[UnifiedBenchmarkRow] = []

    exports = export_android_bundle(
        archs=archs,
        checkpoints_dir=ckpt_root,
        export_dir=out_dir,
        benchmark_runs=runs,
    )
    export_by_arch = {e.arch: e for e in exports}

    for arch in archs:
        ckpt_path = ckpt_root / f"{arch}_best.pt"
        if not ckpt_path.exists() or arch not in export_by_arch:
            continue

        exp = export_by_arch[arch]
        eval_report = evaluate_checkpoint(
            checkpoint_path=ckpt_path,
            data_dir=data_dir,
            threshold=threshold,
            output_dir=ckpt_root,
            save_json=True,
        )
        xai_report = evaluate_xai_dataset(
            checkpoint_path=ckpt_path,
            onnx_xai_path=exp.onnx_path,
            data_dir=data_dir,
            output_dir=ckpt_root,
            max_samples=xai_samples,
            save_json=True,
        )
        model, _ = load_checkpoint(ckpt_path, device="cpu")
        pt_ms = _measure_pytorch_cpu_latency(model, warmup=5, runs=runs)

        m = eval_report.metrics
        rows.append(
            UnifiedBenchmarkRow(
                arch=arch,
                display_name=ARCH_DISPLAY_NAMES[arch],
                params_millions=exp.params_millions,
                onnx_size_mb=exp.onnx_size_mb,
                pytorch_cpu_ms=pt_ms,
                onnx_cpu_ms=exp.onnx_cpu_ms,
                onnx_cpu_fps=exp.onnx_cpu_fps,
                test_accuracy=m.accuracy,
                malignant_sensitivity=m.malignant_sensitivity,
                benign_specificity=m.benign_specificity,
                malignant_f1=m.malignant_f1,
                macro_f1=m.macro_f1,
                roc_auc=m.roc_auc,
                error_rate_pct=m.error_rate_pct,
                test_loss=m.test_loss,
                xai_cam_cosine_sim=xai_report.mean_cam_cosine_sim,
                xai_lesion_energy_ratio=xai_report.mean_lesion_energy_ratio,
                xai_deletion_drop=xai_report.mean_deletion_prob_drop,
            )
        )

    ckpt_root.mkdir(parents=True, exist_ok=True)
    (ckpt_root / "comparison_report.json").write_text(
        json.dumps([asdict(r) for r in rows], indent=2),
        encoding="utf-8",
    )
    return rows


def format_unified_table(rows: Sequence[UnifiedBenchmarkRow]) -> str:
    """Format clinical + XAI + on-device efficiency metrics into an ASCII table."""
    header = (
        f"{'Architecture':<23} {'Acc%':>6} {'Sens%':>6} {'Spec%':>6} {'AUC':>6} "
        f"{'CAM-Sim':>7} {'Lesion%':>7} {'DelDrop':>7} {'MB':>6} {'CPU(ms)':>7} {'FPS':>6}"
    )
    divider = "-" * len(header)
    lines = [header, divider]
    for r in rows:
        lines.append(
            f"{r.display_name:<23} {r.test_accuracy * 100:>6.2f} {r.malignant_sensitivity * 100:>6.2f} "
            f"{r.benign_specificity * 100:>6.2f} {r.roc_auc:>6.3f} {r.xai_cam_cosine_sim:>7.4f} "
            f"{r.xai_lesion_energy_ratio * 100:>7.1f} {r.xai_deletion_drop:>7.3f} "
            f"{r.onnx_size_mb:>6.2f} {r.onnx_cpu_ms:>7.2f} {r.onnx_cpu_fps:>6.1f}"
        )
    return "\n".join(lines)
