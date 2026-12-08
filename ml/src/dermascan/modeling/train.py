"""Two-stage transfer learning and fine-tuning engine (CUDA AMP + CPU fallback)."""

from __future__ import annotations

import copy
import json
import random
import time
from dataclasses import asdict, dataclass
from pathlib import Path

import numpy as np
import torch
from torch import nn
from torch.utils.data import DataLoader

from dermascan.config import CHECKPOINTS_DIR, DEFAULT_DATASET_DIR
from dermascan.data import create_dataloaders
from dermascan.modeling.models import ARCH_DISPLAY_NAMES, ModelArch, build_model


@dataclass(frozen=True)
class EpochMetrics:
    """Per-epoch training and validation metrics."""

    stage: int
    epoch: int
    train_loss: float
    train_acc: float
    val_loss: float
    val_acc: float
    val_sensitivity: float
    val_specificity: float
    lr: float
    elapsed_sec: float


@dataclass(frozen=True)
class TrainingSummary:
    """Final summary returned after 2-stage training finishes."""

    arch: ModelArch
    display_name: str
    device: str
    checkpoint_path: Path
    history_path: Path
    best_val_loss: float
    best_val_acc: float
    best_val_sensitivity: float
    total_time_sec: float
    history: list[EpochMetrics]


def set_seed(seed: int = 42) -> None:
    random.seed(seed)
    np.random.seed(seed)
    torch.manual_seed(seed)
    if torch.cuda.is_available():
        torch.cuda.manual_seed_all(seed)


def _select_device(preferred: str | None = None) -> torch.device:
    if preferred:
        return torch.device(preferred)
    return torch.device("cuda" if torch.cuda.is_available() else "cpu")


def _run_epoch(
    model: nn.Module,
    loader: DataLoader,
    criterion: nn.Module,
    device: torch.device,
    optimizer: torch.optim.Optimizer | None = None,
    scaler: torch.amp.GradScaler | None = None,
    use_amp: bool = False,
) -> tuple[float, float, float, float]:
    is_train = optimizer is not None
    model.train(is_train)

    total_loss = 0.0
    total_samples = 0
    tp = tn = fp = fn = 0

    ctx = torch.enable_grad() if is_train else torch.inference_mode()
    with ctx:
        for images, labels in loader:
            images = images.to(device, non_blocking=True)
            targets = labels.float().unsqueeze(1).to(device, non_blocking=True)

            if optimizer is not None:
                optimizer.zero_grad(set_to_none=True)

            with torch.amp.autocast(device_type=device.type, enabled=use_amp):
                logits = model(images)
                loss = criterion(logits, targets)

            if is_train:
                assert optimizer is not None
                if scaler is not None and use_amp:
                    scaler.scale(loss).backward()
                    scaler.step(optimizer)
                    scaler.update()
                else:
                    loss.backward()
                    optimizer.step()

            bs = images.size(0)
            total_loss += float(loss.item()) * bs
            total_samples += bs

            probs = torch.sigmoid(logits.detach()).squeeze(1)
            preds = (probs >= 0.5).long()
            truth = labels.to(device)

            tp += int(((preds == 1) & (truth == 1)).sum().item())
            tn += int(((preds == 0) & (truth == 0)).sum().item())
            fp += int(((preds == 1) & (truth == 0)).sum().item())
            fn += int(((preds == 0) & (truth == 1)).sum().item())

    return (
        total_loss / max(total_samples, 1),
        (tp + tn) / max(total_samples, 1),
        tp / max(tp + fn, 1),
        tn / max(tn + fp, 1),
    )


def train_two_stage(
    arch: ModelArch = "mobilenet_v3_large",
    data_dir: str | Path = DEFAULT_DATASET_DIR,
    output_dir: str | Path = CHECKPOINTS_DIR,
    stage1_epochs: int = 8,
    stage2_epochs: int = 12,
    batch_size: int = 32,
    lr_stage1: float = 1e-3,
    lr_stage2: float = 1e-5,
    dropout: float = 0.2,
    pos_weight: float | None = None,
    patience: int = 4,
    seed: int = 42,
    device_name: str | None = None,
    pretrained: bool = True,
    verbose: bool = True,
) -> TrainingSummary:
    """Two-stage transfer learning: frozen head warmup followed by BN-locked partial fine-tuning."""
    set_seed(seed)
    device = _select_device(device_name)
    use_amp = device.type == "cuda"

    loaders = create_dataloaders(data_dir=data_dir, batch_size=batch_size, num_workers=0)
    model = build_model(arch=arch, pretrained=pretrained, dropout=dropout).to(device)

    weight_tensor = (
        torch.tensor([pos_weight], dtype=torch.float32, device=device)
        if pos_weight is not None
        else None
    )
    criterion = nn.BCEWithLogitsLoss(pos_weight=weight_tensor)
    scaler = torch.amp.GradScaler("cuda", enabled=use_amp) if use_amp else None

    out_dir = Path(output_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    checkpoint_path = out_dir / f"{arch}_best.pt"
    history_path = out_dir / f"{arch}_history.json"

    history: list[EpochMetrics] = []
    best_val_score = -1.0
    best_val_loss = float("inf")
    best_val_acc = 0.0
    best_val_sens = 0.0
    best_state = copy.deepcopy(model.state_dict())

    overall_start = time.perf_counter()
    stages = [
        (1, stage1_epochs, lr_stage1, model.freeze_backbone),
        (2, stage2_epochs, lr_stage2, model.unfreeze_top_blocks),
    ]

    for stage_num, num_epochs, lr, configure_stage in stages:
        if num_epochs <= 0:
            continue
        if stage_num == 2:
            model.load_state_dict(best_state)

        configure_stage()
        trainable = [p for p in model.parameters() if p.requires_grad]
        optimizer = torch.optim.Adam(trainable, lr=lr)

        if verbose:
            spec = model.get_spec()
            print(
                f"\n[{ARCH_DISPLAY_NAMES[arch]}] Stage {stage_num} on {device} "
                f"(trainable={spec.trainable_params:,}/{spec.total_params:,}, lr={lr:.0e})",
                flush=True,
            )

        no_improve = 0
        for epoch in range(1, num_epochs + 1):
            t0 = time.perf_counter()
            tr_loss, tr_acc, _, _ = _run_epoch(
                model,
                loaders["train"],
                criterion,
                device,
                optimizer=optimizer,
                scaler=scaler,
                use_amp=use_amp,
            )
            va_loss, va_acc, va_sens, va_spec = _run_epoch(
                model,
                loaders["val"],
                criterion,
                device,
                optimizer=None,
                scaler=None,
                use_amp=use_amp,
            )
            elapsed = time.perf_counter() - t0

            history.append(
                EpochMetrics(
                    stage=stage_num,
                    epoch=epoch,
                    train_loss=tr_loss,
                    train_acc=tr_acc,
                    val_loss=va_loss,
                    val_acc=va_acc,
                    val_sensitivity=va_sens,
                    val_specificity=va_spec,
                    lr=lr,
                    elapsed_sec=elapsed,
                )
            )

            bal_acc = 0.5 * (va_sens + va_spec)
            improved = (bal_acc > best_val_score + 1e-4) or (
                abs(bal_acc - best_val_score) <= 1e-4 and va_loss < best_val_loss
            )
            if improved:
                best_val_score = bal_acc
                best_val_loss = va_loss
                best_val_acc = va_acc
                best_val_sens = va_sens
                best_state = copy.deepcopy(model.state_dict())
                no_improve = 0
                marker = " *"
            else:
                no_improve += 1
                marker = ""

            if verbose:
                print(
                    f"  S{stage_num} E{epoch:02d}/{num_epochs:02d} | "
                    f"train loss={tr_loss:.4f} acc={tr_acc * 100:.1f}% | "
                    f"val loss={va_loss:.4f} acc={va_acc * 100:.1f}% "
                    f"sens={va_sens * 100:.1f}% spec={va_spec * 100:.1f}% ({elapsed:.1f}s){marker}",
                    flush=True,
                )

            if no_improve >= patience:
                if verbose:
                    print(
                        f"  Early stopping Stage {stage_num} after {patience} epochs.", flush=True
                    )
                break

    total_time = time.perf_counter() - overall_start
    model.load_state_dict(best_state)
    spec = model.get_spec()

    torch.save(
        {
            "arch": arch,
            "display_name": spec.display_name,
            "dropout": dropout,
            "input_size": spec.input_size,
            "total_params": spec.total_params,
            "fp32_size_mb": spec.fp32_size_mb,
            "best_val_loss": best_val_loss,
            "best_val_acc": best_val_acc,
            "best_val_sensitivity": best_val_sens,
            "train_device": str(device),
            "train_time_sec": total_time,
            "state_dict": best_state,
        },
        checkpoint_path,
    )
    history_path.write_text(json.dumps([asdict(m) for m in history], indent=2), encoding="utf-8")

    return TrainingSummary(
        arch=arch,
        display_name=spec.display_name,
        device=str(device),
        checkpoint_path=checkpoint_path,
        history_path=history_path,
        best_val_loss=best_val_loss,
        best_val_acc=best_val_acc,
        best_val_sensitivity=best_val_sens,
        total_time_sec=total_time,
        history=history,
    )
