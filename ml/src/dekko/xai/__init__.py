"""Explainable AI (Grad-CAM, faithfulness metrics, and OpenCV visual aid)."""

from dekko.xai.gradcam import (
    GradCAMResult,
    XAIDatasetReport,
    XAISampleMetrics,
    compare_cam_maps,
    compute_pytorch_gradcam,
    evaluate_xai_dataset,
    evaluate_xai_sample,
    overlay_gradcam,
    render_xai_comparison_panel,
)
from dekko.xai.visualize import (
    VisualizationSteps,
    render_visualization_strip,
    run_visualization_pipeline,
)

__all__ = [
    "GradCAMResult",
    "VisualizationSteps",
    "XAIDatasetReport",
    "XAISampleMetrics",
    "compare_cam_maps",
    "compute_pytorch_gradcam",
    "evaluate_xai_dataset",
    "evaluate_xai_sample",
    "overlay_gradcam",
    "render_visualization_strip",
    "render_xai_comparison_panel",
    "run_visualization_pipeline",
]
