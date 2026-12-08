"""Tests for the 5-stage OpenCV dermoscopic lesion visualization pipeline."""

from __future__ import annotations

import numpy as np
from PIL import Image, ImageDraw

from dermascan.xai.visualize import run_visualization_pipeline


def _synthetic_lesion() -> Image.Image:
    img = Image.new("RGB", (224, 224), color=(215, 175, 150))
    draw = ImageDraw.Draw(img)
    draw.ellipse((64, 64, 160, 160), fill=(70, 42, 32))
    draw.line((10, 30, 210, 190), fill=(25, 18, 18), width=2)
    return img


def test_five_stage_opencv_pipeline() -> None:
    steps = run_visualization_pipeline(_synthetic_lesion(), resize_to=224)
    assert steps.original.shape == (224, 224, 3)
    assert steps.hair_removed.shape == (224, 224, 3)
    assert steps.clahe.shape == (224, 224, 3)
    assert steps.blurred.shape == (224, 224, 3)
    assert steps.otsu_mask.shape == (224, 224)
    assert steps.soft_segmented.shape == (224, 224, 3)
    assert set(np.unique(steps.otsu_mask)).issubset({0, 255})
    assert 5.0 < steps.lesion_area_pct < 60.0
