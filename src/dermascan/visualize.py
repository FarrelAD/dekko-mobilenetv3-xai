"""5-stage OpenCV dermoscopic visual inspection pipeline (Hair Removal -> Soft Segmentation)."""

from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path

import cv2
import matplotlib.pyplot as plt
import numpy as np
from PIL import Image


@dataclass(frozen=True)
class VisualizationSteps:
    """Intermediate and final images from the 5-stage visual aid pipeline."""

    original: np.ndarray        # RGB uint8
    hair_removed: np.ndarray    # RGB uint8
    clahe: np.ndarray           # RGB uint8
    blurred: np.ndarray         # RGB uint8
    otsu_mask: np.ndarray       # Grayscale uint8 (0 or 255)
    soft_segmented: np.ndarray  # RGB uint8
    lesion_area_pct: float


def to_rgb_array(image: Image.Image | np.ndarray | str | Path, resize_to: int | None = None) -> np.ndarray:
    """Convert PIL Image, numpy array, or file path into RGB uint8 numpy array."""
    if isinstance(image, (str, Path)):
        with Image.open(image) as img:
            rgb = img.convert("RGB")
            if resize_to is not None:
                rgb = rgb.resize((resize_to, resize_to), Image.Resampling.BILINEAR)
            return np.asarray(rgb, dtype=np.uint8)
    if isinstance(image, Image.Image):
        rgb = image.convert("RGB")
        if resize_to is not None:
            rgb = rgb.resize((resize_to, resize_to), Image.Resampling.BILINEAR)
        return np.asarray(rgb, dtype=np.uint8)
    arr = np.asarray(image)
    if arr.ndim == 2:
        arr = cv2.cvtColor(arr.astype(np.uint8), cv2.COLOR_GRAY2RGB)
    else:
        arr = arr[:, :, :3].astype(np.uint8)
    if resize_to is not None and (arr.shape[0] != resize_to or arr.shape[1] != resize_to):
        arr = cv2.resize(arr, (resize_to, resize_to), interpolation=cv2.INTER_LINEAR)
    return arr


def remove_hair_artifacts(rgb_img: np.ndarray) -> np.ndarray:
    """Step 1: Suppress dark hair artifacts via Black-Hat morphology and Telea inpainting."""
    gray = cv2.cvtColor(rgb_img, cv2.COLOR_RGB2GRAY)
    kernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (17, 17))
    blackhat = cv2.morphologyEx(gray, cv2.MORPH_BLACKHAT, kernel)
    _, hair_mask = cv2.threshold(blackhat, 12, 255, cv2.THRESH_BINARY)
    hair_mask = cv2.dilate(hair_mask, np.ones((3, 3), np.uint8), iterations=1)

    bgr = cv2.cvtColor(rgb_img, cv2.COLOR_RGB2BGR)
    inpainted_bgr = cv2.inpaint(bgr, hair_mask, inpaintRadius=3, flags=cv2.INPAINT_TELEA)
    return cv2.cvtColor(inpainted_bgr, cv2.COLOR_BGR2RGB)


def apply_clahe(rgb_img: np.ndarray, clip_limit: float = 2.0, tile_size: int = 8) -> np.ndarray:
    """Step 2: Local contrast enhancement on CIE LAB luminance channel."""
    lab = cv2.cvtColor(rgb_img, cv2.COLOR_RGB2LAB)
    l_ch, a_ch, b_ch = cv2.split(lab)
    clahe = cv2.createCLAHE(clipLimit=clip_limit, tileGridSize=(tile_size, tile_size))
    merged = cv2.merge((clahe.apply(l_ch), a_ch, b_ch))
    return cv2.cvtColor(merged, cv2.COLOR_LAB2RGB)


def apply_gaussian_blur(rgb_img: np.ndarray, kernel_size: int = 5) -> np.ndarray:
    """Step 3: Reduce high-frequency skin texture noise."""
    return cv2.GaussianBlur(rgb_img, (kernel_size, kernel_size), 0)


def generate_otsu_mask(rgb_img: np.ndarray) -> np.ndarray:
    """Step 4: Generate a binary lesion mask using inverted Otsu thresholding."""
    gray = cv2.cvtColor(rgb_img, cv2.COLOR_RGB2GRAY)
    _, mask = cv2.threshold(gray, 0, 255, cv2.THRESH_BINARY_INV + cv2.THRESH_OTSU)

    kernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5))
    mask = cv2.morphologyEx(mask, cv2.MORPH_OPEN, kernel, iterations=1)
    mask = cv2.morphologyEx(mask, cv2.MORPH_CLOSE, kernel, iterations=2)

    num_labels, labels, stats, _ = cv2.connectedComponentsWithStats(mask, connectivity=8)
    if num_labels > 1:
        largest = 1 + int(np.argmax(stats[1:, cv2.CC_STAT_AREA]))
        return np.where(labels == largest, 255, 0).astype(np.uint8)
    return mask


def apply_soft_segmentation(
    original_rgb: np.ndarray,
    binary_mask: np.ndarray,
    background_dim: float = 0.35,
) -> np.ndarray:
    """Step 5: Alpha-blend feathered lesion mask onto original image with boundary contour."""
    soft_alpha = cv2.GaussianBlur(binary_mask.astype(np.float32) / 255.0, (15, 15), 0)
    weight = background_dim + (1.0 - background_dim) * soft_alpha[:, :, None]
    blended = np.clip(original_rgb.astype(np.float32) * weight, 0, 255).astype(np.uint8)

    contours, _ = cv2.findContours(binary_mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    if contours:
        cv2.drawContours(blended, contours, -1, color=(255, 80, 80), thickness=2)
    return blended


def run_visualization_pipeline(
    image: Image.Image | np.ndarray | str | Path,
    resize_to: int | None = 224,
) -> VisualizationSteps:
    """Execute all 5 visual segmentation stages."""
    original = to_rgb_array(image, resize_to=resize_to)
    hair_removed = remove_hair_artifacts(original)
    clahe = apply_clahe(hair_removed)
    blurred = apply_gaussian_blur(clahe)
    otsu_mask = generate_otsu_mask(blurred)
    soft_segmented = apply_soft_segmentation(original, otsu_mask)

    return VisualizationSteps(
        original=original,
        hair_removed=hair_removed,
        clahe=clahe,
        blurred=blurred,
        otsu_mask=otsu_mask,
        soft_segmented=soft_segmented,
        lesion_area_pct=float(np.mean(otsu_mask > 0) * 100.0),
    )


def render_visualization_strip(steps: VisualizationSteps) -> plt.Figure:
    """Render Original + 5 processing stages into a horizontal matplotlib figure."""
    panels = [
        ("Original ROI", steps.original, None),
        ("1. Hair Removal", steps.hair_removed, None),
        ("2. CLAHE", steps.clahe, None),
        ("3. Gaussian Blur", steps.blurred, None),
        ("4. Otsu Mask", steps.otsu_mask, "gray"),
        ("5. Soft Segmentation", steps.soft_segmented, None),
    ]
    fig, axes = plt.subplots(1, 6, figsize=(15, 2.7))
    for ax, (title, img, cmap) in zip(axes, panels):
        ax.imshow(img, cmap=cmap)
        ax.set_title(title, fontsize=9)
        ax.axis("off")
    fig.tight_layout()
    return fig
