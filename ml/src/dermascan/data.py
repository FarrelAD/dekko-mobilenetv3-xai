"""Stratified HAM10000 binary dermoscopic dataset preparation and DataLoaders."""

from __future__ import annotations

import json
import random
import shutil
import time
import urllib.request
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from dataclasses import asdict, dataclass
from datetime import UTC, datetime
from io import BytesIO
from pathlib import Path

import torch
from PIL import Image
from torch.utils.data import DataLoader
from torchvision import datasets as tv_datasets
from torchvision import transforms

from dermascan.config import DEFAULT_DATASET_DIR, SHARED_SAMPLES_DIR

IMAGENET_MEAN: tuple[float, float, float] = (0.485, 0.456, 0.406)
IMAGENET_STD: tuple[float, float, float] = (0.229, 0.224, 0.225)
CLASS_NAMES: tuple[str, str] = ("benign", "malignant")

DEFAULT_MALIGNANT_LABELS: frozenset[str] = frozenset({"mel", "bcc", "akiec"})
MELANOMA_ONLY_LABELS: frozenset[str] = frozenset({"mel"})
BENIGN_LABELS: frozenset[str] = frozenset({"nv", "bkl", "df", "vasc"})
DEFAULT_HF_DATASET = "hawking32/ham10000_ttv"


@dataclass(frozen=True)
class DatasetManifest:
    """Metadata describing the prepared binary dermoscopic dataset splits."""

    source: str
    data_dir: str
    image_size: int
    malignant_codes: list[str]
    benign_codes: list[str]
    train_balanced: bool
    counts: dict[str, dict[str, int]]
    created_at: str


def load_rgb_image(image_source: str | Path | Image.Image) -> Image.Image:
    """Load an image path or PIL Image and normalize to RGB."""
    if isinstance(image_source, Image.Image):
        return image_source.convert("RGB")
    path = Path(image_source)
    if not path.exists():
        raise FileNotFoundError(f"Image not found: {path}")
    with Image.open(path) as img:
        return img.convert("RGB")


def get_train_transforms(image_size: int = 224) -> transforms.Compose:
    """Augmentation pipeline applied strictly to the training split."""
    return transforms.Compose(
        [
            transforms.RandomResizedCrop(image_size, scale=(0.85, 1.0)),
            transforms.RandomHorizontalFlip(p=0.5),
            transforms.RandomVerticalFlip(p=0.5),
            transforms.RandomRotation(degrees=20),
            transforms.ColorJitter(brightness=0.1, contrast=0.1),
            transforms.ToTensor(),
            transforms.Normalize(mean=IMAGENET_MEAN, std=IMAGENET_STD),
        ]
    )


def get_eval_transforms(image_size: int = 224) -> transforms.Compose:
    """Deterministic preprocessing pipeline for validation, testing, and inference."""
    return transforms.Compose(
        [
            transforms.Resize((image_size, image_size)),
            transforms.ToTensor(),
            transforms.Normalize(mean=IMAGENET_MEAN, std=IMAGENET_STD),
        ]
    )


def _save_resized_rgb(image: Image.Image, dest: Path, image_size: int = 224) -> None:
    rgb = image.convert("RGB")
    if rgb.size != (image_size, image_size):
        rgb = rgb.resize((image_size, image_size), Image.Resampling.BILINEAR)
    rgb.save(dest, format="JPEG", quality=92)


def _download_hf_image(hf_dataset: str, repo_file: str, dest: Path, image_size: int = 224) -> None:
    url = f"https://huggingface.co/datasets/{hf_dataset}/resolve/main/{repo_file}"
    for attempt in range(5):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=25) as resp:
                data = resp.read()
            with Image.open(BytesIO(data)) as img:
                _save_resized_rgb(img, dest, image_size=image_size)
            return
        except Exception:
            if attempt == 4:
                raise
            time.sleep(2.0 * (attempt + 1))


def prepare_ham10000_binary(
    data_dir: str | Path = DEFAULT_DATASET_DIR,
    samples_dir: str | Path = SHARED_SAMPLES_DIR,
    hf_dataset: str = DEFAULT_HF_DATASET,
    image_size: int = 224,
    balance_train: bool = True,
    melanoma_only: bool = False,
    max_train_per_class: int = 1200,
    seed: int = 42,
    force: bool = False,
) -> DatasetManifest:
    """Prepare a compact 224x224 binary HAM10000 dataset stratified across all 7 lesion codes."""
    from huggingface_hub import HfApi

    root = Path(data_dir)
    manifest_path = root / "manifest.json"
    if manifest_path.exists() and not force:
        return DatasetManifest(**json.loads(manifest_path.read_text(encoding="utf-8")))

    malignant_set = MELANOMA_ONLY_LABELS if melanoma_only else DEFAULT_MALIGNANT_LABELS
    allowed_set = malignant_set | BENIGN_LABELS
    rng = random.Random(seed)

    api = HfApi()
    repo_files = api.list_repo_files(repo_id=hf_dataset, repo_type="dataset")
    image_exts = {".jpg", ".jpeg", ".png"}

    grouped: dict[str, dict[str, list[str]]] = {"train": {}, "val": {}, "test": {}}
    split_aliases = {"train": "train", "val": "val", "validation": "val", "test": "test"}

    for rel in repo_files:
        parts = rel.split("/")
        if len(parts) < 3:
            continue
        split_key = split_aliases.get(parts[0].lower())
        dx = parts[1].lower()
        if split_key is None or dx not in allowed_set:
            continue
        if Path(rel).suffix.lower() not in image_exts:
            continue
        grouped[split_key].setdefault(dx, []).append(rel)

    counts: dict[str, dict[str, int]] = {}
    for local_split in ("train", "val", "test"):
        split_dir = root / local_split
        existing_ben = (
            list((split_dir / "benign").glob("*.jpg")) if (split_dir / "benign").exists() else []
        )
        existing_mal = (
            list((split_dir / "malignant").glob("*.jpg"))
            if (split_dir / "malignant").exists()
            else []
        )
        if local_split in ("val", "test") and existing_ben and existing_mal:
            counts[local_split] = {
                "benign": len(existing_ben),
                "malignant": len(existing_mal),
                "total": len(existing_ben) + len(existing_mal),
            }
            continue

        if split_dir.exists():
            shutil.rmtree(split_dir)
        for cls_name in CLASS_NAMES:
            (split_dir / cls_name).mkdir(parents=True, exist_ok=True)

        dx_buckets = grouped[local_split]
        selected: list[tuple[str, str, str]] = []

        if local_split == "train" and balance_train and max_train_per_class > 0:
            for cls_name, code_set in (("malignant", malignant_set), ("benign", BENIGN_LABELS)):
                present = sorted(c for c in code_set if dx_buckets.get(c))
                if not present:
                    continue
                per_code = max(1, max_train_per_class // len(present))
                for dx in present:
                    candidates = list(dx_buckets[dx])
                    rng.shuffle(candidates)
                    for rel in candidates[:per_code]:
                        selected.append((cls_name, dx, rel))
        else:
            for dx, files in sorted(dx_buckets.items()):
                cls_name = "malignant" if dx in malignant_set else "benign"
                for rel in sorted(files):
                    selected.append((cls_name, dx, rel))

        def _fetch_one(
            item: tuple[int, str, str, str],
            target_dir: Path = split_dir,
            split_name: str = local_split,
        ) -> str:
            idx, cls_name, dx, rel = item
            out_path = target_dir / cls_name / f"{split_name}_{dx}_{idx:05d}.jpg"
            _download_hf_image(hf_dataset, rel, out_path, image_size=image_size)
            return cls_name

        jobs = [(idx, cls_name, dx, rel) for idx, (cls_name, dx, rel) in enumerate(selected)]
        cls_counts: Counter[str] = Counter()
        with ThreadPoolExecutor(max_workers=6) as pool:
            for cls_name in pool.map(_fetch_one, jobs):
                cls_counts[cls_name] += 1

        counts[local_split] = {
            "benign": cls_counts["benign"],
            "malignant": cls_counts["malignant"],
            "total": cls_counts["benign"] + cls_counts["malignant"],
        }

    # Export 4 representative held-out test samples (melanoma & nevus)
    sample_root = Path(samples_dir)
    sample_root.mkdir(parents=True, exist_ok=True)
    mel_tests = sorted((root / "test" / "malignant").glob("test_mel_*.jpg")) or sorted(
        (root / "test" / "malignant").glob("*.jpg")
    )
    ben_tests = sorted((root / "test" / "benign").glob("test_nv_*.jpg")) or sorted(
        (root / "test" / "benign").glob("*.jpg")
    )
    for i, src in enumerate(ben_tests[:2], start=1):
        shutil.copy2(src, sample_root / f"benign_{i}.jpg")
    for i, src in enumerate(mel_tests[:2], start=1):
        shutil.copy2(src, sample_root / f"malignant_{i}.jpg")

    manifest = DatasetManifest(
        source=hf_dataset,
        data_dir=str(root),
        image_size=image_size,
        malignant_codes=sorted(malignant_set),
        benign_codes=sorted(BENIGN_LABELS),
        train_balanced=balance_train,
        counts=counts,
        created_at=datetime.now(UTC).isoformat(),
    )
    manifest_path.write_text(json.dumps(asdict(manifest), indent=2), encoding="utf-8")
    return manifest


def create_dataloaders(
    data_dir: str | Path = DEFAULT_DATASET_DIR,
    batch_size: int = 32,
    image_size: int = 224,
    num_workers: int = 0,
    pin_memory: bool | None = None,
) -> dict[str, DataLoader]:
    """Create memory-safe lazy DataLoaders for train, val, and test splits."""
    root = Path(data_dir)
    if pin_memory is None:
        pin_memory = torch.cuda.is_available()

    train_ds = tv_datasets.ImageFolder(root / "train", transform=get_train_transforms(image_size))
    val_ds = tv_datasets.ImageFolder(root / "val", transform=get_eval_transforms(image_size))
    test_ds = tv_datasets.ImageFolder(root / "test", transform=get_eval_transforms(image_size))

    expected = {"benign": 0, "malignant": 1}
    for name, ds in (("train", train_ds), ("val", val_ds), ("test", test_ds)):
        if ds.class_to_idx != expected:
            raise ValueError(f"Unexpected class mapping in {name}: {ds.class_to_idx}")

    return {
        "train": DataLoader(
            train_ds,
            batch_size=batch_size,
            shuffle=True,
            num_workers=num_workers,
            pin_memory=pin_memory,
        ),
        "val": DataLoader(
            val_ds,
            batch_size=batch_size,
            shuffle=False,
            num_workers=num_workers,
            pin_memory=pin_memory,
        ),
        "test": DataLoader(
            test_ds,
            batch_size=batch_size,
            shuffle=False,
            num_workers=num_workers,
            pin_memory=pin_memory,
        ),
    }
