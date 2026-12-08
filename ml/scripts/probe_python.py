"""Probe whether all project dependencies have wheels for a target Python version."""

from __future__ import annotations

import argparse
import shutil
import subprocess
import tomllib
from pathlib import Path


def probe_python_version(target_version: str, pyproject_path: Path) -> tuple[bool, str]:
    """Run `uv pip compile` against project dependencies for `target_version`."""
    uv_bin = shutil.which("uv")
    if uv_bin is None:
        return False, "uv executable not found on PATH."

    data = tomllib.loads(pyproject_path.read_text(encoding="utf-8"))
    deps: list[str] = list(data.get("project", {}).get("dependencies", []))
    dev_deps: list[str] = list(
        data.get("project", {}).get("optional-dependencies", {}).get("dev", [])
    )
    extra_indexes: list[str] = [
        idx["url"] for idx in data.get("tool", {}).get("uv", {}).get("index", []) if "url" in idx
    ]

    cmd = [uv_bin, "pip", "compile", "-", "--python-version", target_version, "--quiet"]
    for url in extra_indexes:
        cmd.extend(["--extra-index-url", url])

    req_input = "\n".join(deps + dev_deps) + "\n"
    proc = subprocess.run(cmd, input=req_input, text=True, capture_output=True)
    if proc.returncode == 0:
        return True, proc.stdout
    return False, proc.stderr or proc.stdout


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Check dependency wheel readiness for a target Python version."
    )
    parser.add_argument(
        "version", nargs="?", default="3.15", help="Target Python version (default: 3.15)"
    )
    parser.add_argument(
        "--strict", action="store_true", help="Exit with code 1 if the version is blocked"
    )
    args = parser.parse_args()

    pyproject = Path(__file__).resolve().parent.parent / "pyproject.toml"
    ok, output = probe_python_version(args.version, pyproject)

    if ok:
        print(f"[READY] Python {args.version}: all project dependencies resolved successfully.")
        return 0

    print(f"[BLOCKED] Python {args.version}: dependency resolution failed.")
    for line in output.strip().splitlines():
        print(f"  {line}")
    return 1 if args.strict else 0


if __name__ == "__main__":
    raise SystemExit(main())
