"""MobileNetV2 and MobileNetV3 binary skin lesion classifiers & Dual-Output CAM wrapper."""

from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path
from typing import Literal

import torch
from torch import nn
from torchvision.models import (
    MobileNet_V2_Weights,
    MobileNet_V3_Large_Weights,
    MobileNet_V3_Small_Weights,
    mobilenet_v2,
    mobilenet_v3_large,
    mobilenet_v3_small,
)

ModelArch = Literal["mobilenet_v2", "mobilenet_v3_small", "mobilenet_v3_large"]
SUPPORTED_ARCHS: tuple[ModelArch, ...] = (
    "mobilenet_v2",
    "mobilenet_v3_small",
    "mobilenet_v3_large",
)

ARCH_DISPLAY_NAMES: dict[ModelArch, str] = {
    "mobilenet_v2": "MobileNetV2 (Baseline)",
    "mobilenet_v3_small": "MobileNetV3-Small",
    "mobilenet_v3_large": "MobileNetV3-Large",
}

STAGE2_UNFREEZE_INDEX: dict[ModelArch, int] = {
    "mobilenet_v2": 14,
    "mobilenet_v3_small": 8,
    "mobilenet_v3_large": 12,
}


@dataclass(frozen=True)
class ModelSpec:
    """Architecture specifications for a binary melanoma classifier."""

    arch: ModelArch
    display_name: str
    total_params: int
    trainable_params: int
    fp32_size_mb: float
    input_size: int = 224

    @property
    def params_millions(self) -> float:
        return self.total_params / 1_000_000


class MelanomaClassifier(nn.Module):
    """Lightweight MobileNetV2/V3 binary classifier for dermoscopic skin lesions.

    Architecture:
        Pretrained MobileNet Features -> GlobalAveragePool2D -> Dropout -> Linear(1)
    Outputs a single malignancy logit (`sigmoid(logit) = P(malignant)`).
    """

    def __init__(
        self,
        arch: ModelArch = "mobilenet_v3_large",
        pretrained: bool = True,
        dropout: float = 0.2,
    ) -> None:
        super().__init__()
        if arch not in SUPPORTED_ARCHS:
            raise ValueError(f"Unsupported architecture {arch!r}. Choose from {SUPPORTED_ARCHS}.")

        self.arch: ModelArch = arch
        self.freeze_backbone_bn: bool = False

        if arch == "mobilenet_v2":
            weights = MobileNet_V2_Weights.DEFAULT if pretrained else None
            backbone = mobilenet_v2(weights=weights)
            in_features = backbone.last_channel  # 1280
        elif arch == "mobilenet_v3_small":
            weights = MobileNet_V3_Small_Weights.DEFAULT if pretrained else None
            backbone = mobilenet_v3_small(weights=weights)
            in_features = 576
        else:
            weights = MobileNet_V3_Large_Weights.DEFAULT if pretrained else None
            backbone = mobilenet_v3_large(weights=weights)
            in_features = 960

        self.features: nn.Sequential = backbone.features
        self.avgpool = nn.AdaptiveAvgPool2d((1, 1))
        self.head = nn.Sequential(
            nn.Flatten(),
            nn.Dropout(p=dropout),
            nn.Linear(in_features, 1),
        )

    def get_target_conv_layer(self) -> nn.Module:
        """Return the final convolutional block used for Grad-CAM / CAM extraction."""
        return self.features[-1]

    def get_linear_head(self) -> nn.Linear:
        """Return the final Linear(C, 1) layer."""
        linear = self.head[-1]
        assert isinstance(linear, nn.Linear)
        return linear

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        x = self.features(x)
        x = self.avgpool(x)
        out: torch.Tensor = self.head(x)
        return out

    def train(self, mode: bool = True) -> MelanomaClassifier:
        """Keep backbone BatchNorm layers in eval mode when `freeze_backbone_bn` is True."""
        super().train(mode)
        if mode and self.freeze_backbone_bn:
            for module in self.features.modules():
                if isinstance(module, nn.BatchNorm2d):
                    module.eval()
        return self

    def freeze_backbone(self) -> None:
        """Stage 1: Freeze entire pretrained backbone and train only the binary head."""
        self.freeze_backbone_bn = True
        for param in self.features.parameters():
            param.requires_grad = False
        for param in self.head.parameters():
            param.requires_grad = True
        for module in self.features.modules():
            if isinstance(module, nn.BatchNorm2d):
                module.eval()

    def unfreeze_top_blocks(self) -> None:
        """Stage 2: Unfreeze top convolutional blocks while keeping all BatchNorm layers frozen."""
        start_idx = STAGE2_UNFREEZE_INDEX[self.arch]
        self.freeze_backbone_bn = True
        for idx, block in enumerate(self.features):
            trainable = idx >= start_idx
            for param in block.parameters():
                param.requires_grad = trainable
        for module in self.features.modules():
            if isinstance(module, nn.BatchNorm2d):
                module.eval()
                for param in module.parameters():
                    param.requires_grad = False
        for param in self.head.parameters():
            param.requires_grad = True

    def get_spec(self) -> ModelSpec:
        total = sum(p.numel() for p in self.parameters())
        trainable = sum(p.numel() for p in self.parameters() if p.requires_grad)
        param_bytes = sum(p.nelement() * p.element_size() for p in self.parameters())
        buffer_bytes = sum(b.nelement() * b.element_size() for b in self.buffers())
        return ModelSpec(
            arch=self.arch,
            display_name=ARCH_DISPLAY_NAMES[self.arch],
            total_params=total,
            trainable_params=trainable,
            fp32_size_mb=(param_bytes + buffer_bytes) / (1024 * 1024),
        )


class DualOutputCAMWrapper(nn.Module):
    """Wraps a MelanomaClassifier to emit `(logit, cam_map)` in a single forward pass.

    Because the classifier uses `GAP -> Linear(C, 1)`, computing
    `ReLU(Conv1x1(A, weight=W_linear))` over the last feature map `A` (shape B,C,7,7)
    is mathematically identical (up to a positive scalar) to backward Grad-CAM—enabling
    zero-backpropagation XAI heatmaps on Android via ONNX Runtime Mobile.
    """

    def __init__(self, classifier: MelanomaClassifier) -> None:
        super().__init__()
        self.features = classifier.features
        self.avgpool = classifier.avgpool
        self.head = classifier.head
        linear = classifier.get_linear_head()
        self.register_buffer("cam_weight", linear.weight.detach().clone().view(1, -1, 1, 1))

    def forward(self, x: torch.Tensor) -> tuple[torch.Tensor, torch.Tensor]:
        feat_maps = self.features(x)
        pooled = self.avgpool(feat_maps)
        logit = self.head(pooled)
        assert isinstance(self.cam_weight, torch.Tensor)
        cam_map = torch.relu(nn.functional.conv2d(feat_maps, self.cam_weight))
        return logit, cam_map


def build_model(
    arch: ModelArch = "mobilenet_v3_large",
    pretrained: bool = True,
    dropout: float = 0.2,
) -> MelanomaClassifier:
    """Instantiate a MobileNetV2 / MobileNetV3 binary skin lesion classifier."""
    return MelanomaClassifier(arch=arch, pretrained=pretrained, dropout=dropout)


def load_checkpoint(
    checkpoint_path: str | Path,
    device: str | torch.device = "cpu",
) -> tuple[MelanomaClassifier, dict]:
    """Load a trained melanoma checkpoint and return `(eval_model, metadata)`."""
    ckpt = torch.load(str(checkpoint_path), map_location=device, weights_only=False)
    arch: ModelArch = ckpt["arch"]
    dropout = float(ckpt.get("dropout", 0.2))
    model = build_model(arch=arch, pretrained=False, dropout=dropout)
    model.load_state_dict(ckpt["state_dict"])
    model.to(device)
    model.eval()
    return model, ckpt
