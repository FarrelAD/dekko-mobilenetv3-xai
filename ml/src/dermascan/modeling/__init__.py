"""Model architectures, 2-stage training, and clinical evaluation."""

from dermascan.modeling.evaluate import (
    ClinicalMetrics,
    EvaluationReport,
    PredictionResult,
    ThresholdPoint,
    compute_clinical_metrics,
    create_onnx_session,
    evaluate_checkpoint,
    predict_onnx_xai,
    predict_pytorch,
)
from dermascan.modeling.models import (
    ARCH_DISPLAY_NAMES,
    SUPPORTED_ARCHS,
    DualOutputCAMWrapper,
    MelanomaClassifier,
    ModelArch,
    ModelSpec,
    build_model,
    load_checkpoint,
)
from dermascan.modeling.train import EpochMetrics, TrainingSummary, train_two_stage

__all__ = [
    "ARCH_DISPLAY_NAMES",
    "ClinicalMetrics",
    "DualOutputCAMWrapper",
    "EpochMetrics",
    "EvaluationReport",
    "MelanomaClassifier",
    "ModelArch",
    "ModelSpec",
    "PredictionResult",
    "SUPPORTED_ARCHS",
    "ThresholdPoint",
    "TrainingSummary",
    "build_model",
    "compute_clinical_metrics",
    "create_onnx_session",
    "evaluate_checkpoint",
    "load_checkpoint",
    "predict_onnx_xai",
    "predict_pytorch",
    "train_two_stage",
]
