"""Command-line interface for DermaScan (MobileNetV3 + Grad-CAM + Android ONNX)."""

from __future__ import annotations

import argparse
import sys
from collections.abc import Sequence
from pathlib import Path

from dermascan.config import CHECKPOINTS_DIR, DEFAULT_DATASET_DIR, SHARED_MODELS_DIR
from dermascan.modeling.models import SUPPORTED_ARCHS, ModelArch


def _resolve_archs(value: str) -> list[ModelArch]:
    return list(SUPPORTED_ARCHS) if value == "all" else [value]  # type: ignore[list-item]


def _cmd_prepare(args: argparse.Namespace) -> int:
    from dermascan.data import prepare_ham10000_binary

    manifest = prepare_ham10000_binary(
        data_dir=args.data_dir,
        balance_train=args.balance_train,
        melanoma_only=args.melanoma_only,
        max_train_per_class=args.max_train_per_class,
        force=args.force,
    )
    print(f"\nPrepared HAM10000 binary dataset from {manifest.source}:")
    for split, counts in manifest.counts.items():
        print(
            f"  {split:<6}: benign={counts['benign']:<5} malignant={counts['malignant']:<5} total={counts['total']}"
        )
    print()
    return 0


def _cmd_train(args: argparse.Namespace) -> int:
    from dermascan.modeling.train import train_two_stage

    for arch in _resolve_archs(args.arch):
        summary = train_two_stage(
            arch=arch,
            data_dir=args.data_dir,
            output_dir=args.checkpoints_dir,
            stage1_epochs=args.stage1_epochs,
            stage2_epochs=args.stage2_epochs,
            batch_size=args.batch_size,
            lr_stage1=args.lr_stage1,
            lr_stage2=args.lr_stage2,
            pos_weight=args.pos_weight,
            patience=args.patience,
        )
        print(
            f"Finished {summary.display_name} in {summary.total_time_sec:.1f}s -> "
            f"{summary.checkpoint_path} (val_acc={summary.best_val_acc * 100:.2f}%, "
            f"val_sens={summary.best_val_sensitivity * 100:.2f}%)"
        )
    return 0


def _cmd_eval(args: argparse.Namespace) -> int:
    from dermascan.modeling.evaluate import evaluate_checkpoint

    for arch in _resolve_archs(args.arch):
        ckpt = Path(args.checkpoints_dir) / f"{arch}_best.pt"
        if not ckpt.exists():
            print(f"Checkpoint not found: {ckpt}. Skipping.")
            continue
        report = evaluate_checkpoint(
            checkpoint_path=ckpt,
            data_dir=args.data_dir,
            threshold=args.threshold,
            output_dir=args.checkpoints_dir,
        )
        m = report.metrics
        print(f"\n=== {report.display_name} (Test N={m.num_samples}, thr={m.threshold:.2f}) ===")
        print(
            f"  Accuracy         : {m.accuracy * 100:.2f}%  (Error Rate: {m.error_rate_pct:.2f}%)"
        )
        print(f"  Test BCE Loss    : {m.test_loss:.4f}  |  ROC-AUC: {m.roc_auc:.4f}")
        print(f"  Confusion Matrix : TN={m.tn}  FP={m.fp}  FN={m.fn}  TP={m.tp}")
        print(
            f"  Malignant (Pos)  : Prec={m.malignant_precision * 100:.2f}%  Sens={m.malignant_sensitivity * 100:.2f}%  F1={m.malignant_f1 * 100:.2f}%"
        )
        print(
            f"  Benign (Neg)     : Prec={m.benign_precision * 100:.2f}%  Spec={m.benign_specificity * 100:.2f}%  F1={m.benign_f1 * 100:.2f}%"
        )
    print()
    return 0


def _cmd_export_android(args: argparse.Namespace) -> int:
    from dermascan.export import export_android_bundle

    exports = export_android_bundle(
        archs=_resolve_archs(args.arch),
        checkpoints_dir=args.checkpoints_dir,
        export_dir=args.export_dir,
        benchmark_runs=args.runs,
        sync_android=args.sync_android,
    )
    print(f"\nExported Android Dual-Output ONNX (`logit + cam_map`) Bundle -> {args.export_dir}\n")
    for e in exports:
        print(
            f"  {e.display_name:<24} | {e.onnx_size_mb:5.2f} MB | {e.onnx_cpu_ms:6.2f} ms ({e.onnx_cpu_fps:5.1f} FPS) | "
            f"prob_diff={e.max_prob_diff:.2e} | CAM_cos={e.cam_cosine_similarity:.6f}"
        )
    print(f"\nWrote manifest: {Path(args.export_dir) / 'model_manifest.json'}")
    if args.sync_android:
        print("Synced ONNX models & sample images into android/app/src/main/assets/")
    print()
    return 0


def _cmd_xai_eval(args: argparse.Namespace) -> int:
    from dermascan.xai.gradcam import evaluate_xai_dataset

    for arch in _resolve_archs(args.arch):
        ckpt = Path(args.checkpoints_dir) / f"{arch}_best.pt"
        onnx_xai = Path(args.export_dir) / f"{arch}_xai.onnx"
        if not ckpt.exists():
            print(f"Checkpoint not found: {ckpt}. Skipping.")
            continue
        rep = evaluate_xai_dataset(
            checkpoint_path=ckpt,
            onnx_xai_path=onnx_xai if onnx_xai.exists() else None,
            data_dir=args.data_dir,
            output_dir=args.checkpoints_dir,
            max_samples=args.max_samples,
        )
        print(
            f"\n=== XAI Evaluation: {rep.display_name} (N={rep.num_samples}) ===\n"
            f"  On-Device CAM Stability : Cosine={rep.mean_cam_cosine_sim:.6f}, Pearson={rep.mean_cam_pearson_corr:.6f}\n"
            f"  Lesion Focus Energy     : {rep.mean_lesion_energy_ratio * 100:.1f}% inside Otsu lesion mask\n"
            f"  Hotspot-Lesion IoU      : {rep.mean_hotspot_lesion_iou:.3f}\n"
            f"  Deletion Faithfulness   : mean ΔP(malignant) = {rep.mean_deletion_prob_drop:+.4f}"
        )
    print()
    return 0


def _cmd_predict(args: argparse.Namespace) -> int:
    import matplotlib.pyplot as plt

    from dermascan.export import export_android_onnx
    from dermascan.modeling.evaluate import predict_onnx_xai
    from dermascan.modeling.models import load_checkpoint
    from dermascan.xai.gradcam import (
        compare_cam_maps,
        compute_pytorch_gradcam,
        overlay_gradcam,
        render_xai_comparison_panel,
    )
    from dermascan.xai.visualize import run_visualization_pipeline, to_rgb_array

    ckpt_path = Path(args.checkpoints_dir) / f"{args.arch}_best.pt"
    onnx_path = Path(args.export_dir) / f"{args.arch}_xai.onnx"
    if not onnx_path.exists():
        export_android_onnx(ckpt_path, export_dir=args.export_dir, benchmark_runs=5)

    model, _ = load_checkpoint(ckpt_path, device="cpu")
    pt_gcam = compute_pytorch_gradcam(model, args.image)
    ox_res = predict_onnx_xai(args.image, onnx_path, arch=args.arch, threshold=args.threshold)
    assert ox_res.cam_map is not None
    cos_sim, _ = compare_cam_maps(pt_gcam.cam_map, ox_res.cam_map)

    print("\n[Research & Educational PoC Only — Not for Clinical Diagnosis]")
    print(f"Architecture  : {args.arch} ({ox_res.backend})")
    print(f"Image         : {args.image}")
    print(f"Prediction    : {ox_res.predicted_label} (threshold={ox_res.threshold:.2f})")
    print(f"  Benign      : {ox_res.benign_prob * 100:6.2f}%")
    print(f"  Malignant   : {ox_res.malignant_prob * 100:6.2f}%")
    print(f"ONNX Latency  : {ox_res.latency_ms:.2f} ms (logit + CAM single pass)")
    print(f"XAI Parity    : Grad-CAM vs On-Device CAM cosine = {cos_sim:.6f}")

    if args.save_viz:
        rgb_224 = to_rgb_array(args.image, resize_to=224)
        onnx_overlay = overlay_gradcam(rgb_224, ox_res.cam_map)
        viz = run_visualization_pipeline(rgb_224, resize_to=224)
        fig = render_xai_comparison_panel(
            rgb_224,
            pt_gcam.overlay_rgb,
            onnx_overlay,
            viz.soft_segmented,
            title=f"{args.arch} | {ox_res.predicted_label} ({ox_res.malignant_prob * 100:.1f}% Mal) | CAM Cos={cos_sim:.4f}",
        )
        out_path = Path(args.save_viz)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        fig.savefig(out_path, dpi=150, bbox_inches="tight")
        plt.close(fig)
        print(f"Saved XAI panel: {out_path}")
    print()
    return 0


def _cmd_benchmark(args: argparse.Namespace) -> int:
    from dermascan.export import format_unified_table, run_unified_benchmark

    rows = run_unified_benchmark(
        archs=_resolve_archs(args.arch),
        data_dir=args.data_dir,
        checkpoints_dir=args.checkpoints_dir,
        export_dir=args.export_dir,
        threshold=args.threshold,
        runs=args.runs,
        xai_samples=args.xai_samples,
    )
    print("\n" + format_unified_table(rows) + "\n")
    print(f"Saved unified report -> {Path(args.checkpoints_dir) / 'comparison_report.json'}\n")
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="dermascan",
        description="DermaScan: On-device MobileNetV3 + Grad-CAM XAI for melanoma dermoscopic analysis.",
    )
    sub = parser.add_subparsers(dest="command", required=True)

    p_prep = sub.add_parser("prepare", help="Prepare stratified 224x224 HAM10000 binary splits.")
    p_prep.add_argument("--data-dir", type=Path, default=DEFAULT_DATASET_DIR)
    p_prep.add_argument("--balance-train", action=argparse.BooleanOptionalAction, default=True)
    p_prep.add_argument("--melanoma-only", action="store_true")
    p_prep.add_argument("--max-train-per-class", type=int, default=1200)
    p_prep.add_argument("--force", action="store_true")
    p_prep.set_defaults(func=_cmd_prepare)

    p_tr = sub.add_parser("train", help="2-stage transfer learning & fine-tuning.")
    p_tr.add_argument("--arch", choices=[*SUPPORTED_ARCHS, "all"], default="all")
    p_tr.add_argument("--data-dir", type=Path, default=DEFAULT_DATASET_DIR)
    p_tr.add_argument("--checkpoints-dir", type=Path, default=CHECKPOINTS_DIR)
    p_tr.add_argument("--stage1-epochs", type=int, default=8)
    p_tr.add_argument("--stage2-epochs", type=int, default=12)
    p_tr.add_argument("--batch-size", type=int, default=32)
    p_tr.add_argument("--lr-stage1", type=float, default=1e-3)
    p_tr.add_argument("--lr-stage2", type=float, default=1e-5)
    p_tr.add_argument("--pos-weight", type=float, default=None)
    p_tr.add_argument("--patience", type=int, default=4)
    p_tr.set_defaults(func=_cmd_train)

    p_ev = sub.add_parser("eval", help="Evaluate trained checkpoint on held-out test set.")
    p_ev.add_argument("--arch", choices=[*SUPPORTED_ARCHS, "all"], default="all")
    p_ev.add_argument("--data-dir", type=Path, default=DEFAULT_DATASET_DIR)
    p_ev.add_argument("--checkpoints-dir", type=Path, default=CHECKPOINTS_DIR)
    p_ev.add_argument("--threshold", type=float, default=0.5)
    p_ev.set_defaults(func=_cmd_eval)

    p_ex = sub.add_parser(
        "export-android", help="Export dual-output ONNX (`logit + cam_map`) Android bundle."
    )
    p_ex.add_argument("--arch", choices=[*SUPPORTED_ARCHS, "all"], default="all")
    p_ex.add_argument("--checkpoints-dir", type=Path, default=CHECKPOINTS_DIR)
    p_ex.add_argument("--export-dir", type=Path, default=SHARED_MODELS_DIR)
    p_ex.add_argument("--runs", type=int, default=20)
    p_ex.add_argument(
        "--sync-android",
        action="store_true",
        help="Copy exported ONNX models & samples into android/app/src/main/assets.",
    )
    p_ex.set_defaults(func=_cmd_export_android)

    p_xai = sub.add_parser(
        "xai-eval", help="Evaluate Grad-CAM stability, lesion focus, and deletion faithfulness."
    )
    p_xai.add_argument("--arch", choices=[*SUPPORTED_ARCHS, "all"], default="all")
    p_xai.add_argument("--data-dir", type=Path, default=DEFAULT_DATASET_DIR)
    p_xai.add_argument("--checkpoints-dir", type=Path, default=CHECKPOINTS_DIR)
    p_xai.add_argument("--export-dir", type=Path, default=SHARED_MODELS_DIR)
    p_xai.add_argument("--max-samples", type=int, default=40)
    p_xai.set_defaults(func=_cmd_xai_eval)

    p_pr = sub.add_parser(
        "predict", help="Predict Benign/Malignant with Grad-CAM & On-Device ONNX CAM."
    )
    p_pr.add_argument("image", type=Path)
    p_pr.add_argument("--arch", choices=list(SUPPORTED_ARCHS), default="mobilenet_v3_large")
    p_pr.add_argument("--threshold", type=float, default=0.5)
    p_pr.add_argument("--checkpoints-dir", type=Path, default=CHECKPOINTS_DIR)
    p_pr.add_argument("--export-dir", type=Path, default=SHARED_MODELS_DIR)
    p_pr.add_argument("--save-viz", type=Path, default=None)
    p_pr.set_defaults(func=_cmd_predict)

    p_bm = sub.add_parser(
        "benchmark", help="Run unified clinical, XAI faithfulness, and ONNX CPU benchmark."
    )
    p_bm.add_argument("--arch", choices=[*SUPPORTED_ARCHS, "all"], default="all")
    p_bm.add_argument("--data-dir", type=Path, default=DEFAULT_DATASET_DIR)
    p_bm.add_argument("--checkpoints-dir", type=Path, default=CHECKPOINTS_DIR)
    p_bm.add_argument("--export-dir", type=Path, default=SHARED_MODELS_DIR)
    p_bm.add_argument("--threshold", type=float, default=0.5)
    p_bm.add_argument("--runs", type=int, default=20)
    p_bm.add_argument("--xai-samples", type=int, default=40)
    p_bm.set_defaults(func=_cmd_benchmark)

    return parser


def main(argv: Sequence[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    return int(args.func(args))


if __name__ == "__main__":
    sys.exit(main())
