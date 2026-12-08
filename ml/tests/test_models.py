"""Tests for MobileNetV2/V3 melanoma classifiers, Stage 1/2 freezing, and DualOutputCAMWrapper."""

from __future__ import annotations

import pytest
import torch
from torch import nn

from dermascan.modeling.models import SUPPORTED_ARCHS, DualOutputCAMWrapper, build_model


@pytest.mark.parametrize("arch", SUPPORTED_ARCHS)
def test_forward_and_stage_freezing(arch: str) -> None:
    model = build_model(arch=arch, pretrained=False)  # type: ignore[arg-type]
    x = torch.randn(2, 3, 224, 224)
    out = model(x)
    assert tuple(out.shape) == (2, 1)

    # Stage 1: backbone completely frozen, head trainable
    model.freeze_backbone()
    assert all(not p.requires_grad for p in model.features.parameters())
    assert all(p.requires_grad for p in model.head.parameters())

    # Stage 2: top blocks unfrozen, ALL BatchNorm2d remain frozen & in eval mode
    model.unfreeze_top_blocks()
    model.train(True)
    assert any(p.requires_grad for p in model.features.parameters())
    assert all(p.requires_grad for p in model.head.parameters())
    for module in model.features.modules():
        if isinstance(module, nn.BatchNorm2d):
            assert module.training is False
            assert all(not p.requires_grad for p in module.parameters())


@pytest.mark.parametrize("arch", SUPPORTED_ARCHS)
def test_dual_output_cam_wrapper_shapes(arch: str) -> None:
    model = build_model(arch=arch, pretrained=False)  # type: ignore[arg-type]
    model.eval()
    wrapper = DualOutputCAMWrapper(model)
    wrapper.eval()

    x = torch.randn(1, 3, 224, 224)
    with torch.inference_mode():
        logit_base = model(x)
        logit_wrap, cam_map = wrapper(x)

    assert torch.allclose(logit_base, logit_wrap, atol=1e-5)
    assert tuple(cam_map.shape) == (1, 1, 7, 7)
    assert float(cam_map.min()) >= 0.0
