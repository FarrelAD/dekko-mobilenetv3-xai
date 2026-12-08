"""Clinical evaluation metrics, threshold analysis, and single-image inference."""

from __future__ import annotations

import json
import time
from collections.abc import Sequence
from dataclasses import asdict, dataclass
from pathlib import Path

import numpy as np
import onnxruntime as ort
import torch
from PIL import Image
from sklearn.metrics import log_loss, roc_auc_score

from dermascan.config import CHECKPOINTS_DIR, DEFAULT_DATASET_DIR
from dermascan.data import create_dataloaders, get_eval_transforms, load_rgb_image
from dermascan.modeling.models import ARCH_DISPLAY_NAMES, ModelArch, load_checkpoint


@dataclass(frozen=True)
class ThresholdPoint:
    """Sensitivity/specificity trade-off at a given malignancy decision threshold."""

    threshold: float
    accuracy: float
    sensitivity: float
    specificity: float
    malignant_f1: float
    fp: int
    fn: int


@dataclass(frozen=True)
class ClinicalMetrics:
    """Binary clinical metrics (malignant=1 as positive class)."""

    threshold: float
    num_samples: int
    tp: int
    tn: int
    fp: int
    fn: int
    test_loss: float
    accuracy: float
    error_rate_pct: float
    roc_auc: float
    benign_precision: float
    benign_specificity: float
    benign_f1: float
    malignant_precision: float
    malignant_sensitivity: float
    malignant_f1: float
    macro_f1: float
    weighted_f1: float


@dataclass(frozen=True)
class EvaluationReport:
    """Held-out test set evaluation report."""

    arch: ModelArch
    display_name: str
    checkpoint_path: str
    metrics: ClinicalMetrics
    threshold_sweep: list[ThresholdPoint]


@dataclass(frozen=True)
class PredictionResult:
    """Single-image benign/malignant prediction with optional on-device CAM map."""

    arch: ModelArch
    backend: str
    predicted_label: str
    malignant_prob: float
    benign_prob: float
    threshold: float
    latency_ms: float
    cam_map: np.ndarray | None = None


def create_onnx_session(onnx_path: str | Path) -> ort.InferenceSession:
    """Create a CPU ONNX Runtime inference session."""
    path = Path(onnx_path)
    if not path.exists():
        raise FileNotFoundError(f"ONNX model not found at {path}.")
    opts = ort.SessionOptions()
    opts.graph_optimization_level = ort.GraphOptimizationLevel.ORT_ENABLE_ALL
    return ort.InferenceSession(str(path), sess_options=opts, providers=["CPUExecutionProvider"])


def _safe_div(num: float, den: float) -> float:
    return float(num / den) if den > 0 else 0.0


def compute_clinical_metrics(
    y_true: Sequence[int] | np.ndarray,
    y_prob: Sequence[float] | np.ndarray,
    threshold: float = 0.5,
) -> ClinicalMetrics:
    """Compute binary clinical classification metrics (malignant=1 positive)."""
    truth = np.asarray(y_true, dtype=np.int64).reshape(-1)
    probs = np.clip(np.asarray(y_prob, dtype=np.float64).reshape(-1), 1e-7, 1.0 - 1e-7)
    preds = (probs >= threshold).astype(np.int64)

    tp = int(np.sum((preds == 1) & (truth == 1)))
    tn = int(np.sum((preds == 0) & (truth == 0)))
    fp = int(np.sum((preds == 1) & (truth == 0)))
    fn = int(np.sum((preds == 0) & (truth == 1)))
    total = len(truth)

    accuracy = _safe_div(tp + tn, total)
    error_rate_pct = _safe_div(fp + fn, total) * 100.0

    mal_prec = _safe_div(tp, tp + fp)
    mal_sens = _safe_div(tp, tp + fn)
    mal_f1 = _safe_div(2 * mal_prec * mal_sens, mal_prec + mal_sens)

    ben_prec = _safe_div(tn, tn + fn)
    ben_spec = _safe_div(tn, tn + fp)
    ben_f1 = _safe_div(2 * ben_prec * ben_spec, ben_prec + ben_spec)

    macro_f1 = 0.5 * (ben_f1 + mal_f1)
    weighted_f1 = _safe_div(ben_f1 * (tn + fp) + mal_f1 * (tp + fn), total)

    has_both = len(np.unique(truth)) == 2
    bce_loss = float(log_loss(truth, probs, labels=[0, 1]))
    auc = float(roc_auc_score(truth, probs)) if has_both else 0.0

    return ClinicalMetrics(
        threshold=float(threshold),
        num_samples=total,
        tp=tp,
        tn=tn,
        fp=fp,
        fn=fn,
        test_loss=bce_loss,
        accuracy=accuracy,
        error_rate_pct=error_rate_pct,
        roc_auc=auc,
        benign_precision=ben_prec,
        benign_specificity=ben_spec,
        benign_f1=ben_f1,
        malignant_precision=mal_prec,
        malignant_sensitivity=mal_sens,
        malignant_f1=mal_f1,
        macro_f1=macro_f1,
        weighted_f1=weighted_f1,
    )


def compute_threshold_sweep(
    y_true: np.ndarray,
    y_prob: np.ndarray,
    thresholds: Sequence[float] | None = None,
) -> list[ThresholdPoint]:
    grid = thresholds or [round(0.25 + 0.05 * i, 2) for i in range(11)]
    points: list[ThresholdPoint] = []
    for thr in grid:
        m = compute_clinical_metrics(y_true, y_prob, threshold=thr)
        points.append(
            ThresholdPoint(
                threshold=thr,
                accuracy=m.accuracy,
                sensitivity=m.malignant_sensitivity,
                specificity=m.benign_specificity,
                malignant_f1=m.malignant_f1,
                fp=m.fp,
                fn=m.fn,
            )
        )
    return points


def evaluate_checkpoint(
    checkpoint_path: str | Path,
    data_dir: str | Path = DEFAULT_DATASET_DIR,
    threshold: float = 0.5,
    batch_size: int = 32,
    output_dir: str | Path = CHECKPOINTS_DIR,
    save_json: bool = True,
) -> EvaluationReport:
    """Evaluate a trained checkpoint on the held-out independent test split."""
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    ckpt_path = Path(checkpoint_path)
    model, ckpt = load_checkpoint(ckpt_path, device=device)
    arch: ModelArch = ckpt["arch"]

    loaders = create_dataloaders(data_dir=data_dir, batch_size=batch_size, num_workers=0)
    all_labels: list[int] = []
    all_probs: list[float] = []

    with torch.inference_mode():
        for images, labels in loaders["test"]:
            images = images.to(device, non_blocking=True)
            probs = torch.sigmoid(model(images).squeeze(1)).cpu().numpy()
            all_labels.extend(labels.numpy().tolist())
            all_probs.extend(probs.tolist())

    y_true = np.asarray(all_labels, dtype=np.int64)
    y_prob = np.asarray(all_probs, dtype=np.float64)
    report = EvaluationReport(
        arch=arch,
        display_name=ARCH_DISPLAY_NAMES[arch],
        checkpoint_path=str(ckpt_path),
        metrics=compute_clinical_metrics(y_true, y_prob, threshold=threshold),
        threshold_sweep=compute_threshold_sweep(y_true, y_prob),
    )

    if save_json:
        out_dir = Path(output_dir)
        out_dir.mkdir(parents=True, exist_ok=True)
        (out_dir / f"{arch}_eval.json").write_text(
            json.dumps(asdict(report), indent=2), encoding="utf-8"
        )

    return report


def predict_pytorch(
    image_source: str | Path | Image.Image,
    checkpoint_path: str | Path,
    threshold: float = 0.5,
    device_name: str = "cpu",
) -> PredictionResult:
    """Run single-image prediction using PyTorch."""
    image = load_rgb_image(image_source)
    tensor = get_eval_transforms(224)(image).unsqueeze(0).to(device_name)

    model, ckpt = load_checkpoint(checkpoint_path, device=device_name)
    arch: ModelArch = ckpt["arch"]

    t0 = time.perf_counter()
    with torch.inference_mode():
        logit = float(model(tensor).squeeze().item())
    elapsed_ms = (time.perf_counter() - t0) * 1000.0

    mal_prob = float(1.0 / (1.0 + np.exp(-logit)))
    return PredictionResult(
        arch=arch,
        backend=f"pytorch-{device_name}",
        predicted_label="Malignant" if mal_prob >= threshold else "Benign",
        malignant_prob=mal_prob,
        benign_prob=1.0 - mal_prob,
        threshold=threshold,
        latency_ms=elapsed_ms,
    )


def predict_onnx_xai(
    image_source: str | Path | Image.Image,
    onnx_model: str | Path | ort.InferenceSession,
    arch: ModelArch,
    threshold: float = 0.5,
    backend_label: str = "onnx-xai-cpu",
) -> PredictionResult:
    """Run single-pass ONNX Runtime inference returning both probability and 224x224 CAM map."""
    import cv2

    image = load_rgb_image(image_source)
    input_np = get_eval_transforms(224)(image).unsqueeze(0).numpy().astype(np.float32)

    session = (
        onnx_model
        if isinstance(onnx_model, ort.InferenceSession)
        else create_onnx_session(onnx_model)
    )
    input_name = session.get_inputs()[0].name

    t0 = time.perf_counter()
    outputs = session.run(None, {input_name: input_np})
    elapsed_ms = (time.perf_counter() - t0) * 1000.0

    logit = float(np.asarray(outputs[0]).reshape(-1)[0])
    mal_prob = float(1.0 / (1.0 + np.exp(-logit)))

    cam_224: np.ndarray | None = None
    if len(outputs) > 1:
        raw_cam = np.asarray(outputs[1], dtype=np.float32).squeeze()
        cam_max = float(np.max(raw_cam))
        norm_cam = raw_cam / cam_max if cam_max > 1e-6 else np.zeros_like(raw_cam)
        cam_224 = cv2.resize(norm_cam, (224, 224), interpolation=cv2.INTER_LINEAR)
        cam_224 = np.clip(cam_224, 0.0, 1.0)

    return PredictionResult(
        arch=arch,
        backend=backend_label,
        predicted_label="Malignant" if mal_prob >= threshold else "Benign",
        malignant_prob=mal_prob,
        benign_prob=1.0 - mal_prob,
        threshold=threshold,
        latency_ms=elapsed_ms,
        cam_map=cam_224,
    )
