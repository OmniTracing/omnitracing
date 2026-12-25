#!/usr/bin/env python3
"""Diff-scoped Go mutation testing adapter emitting canonical braces-jsonl reports.

Supports both `braces mutate diff` Unix-protocol env vars
(`BRACES_MUTATE_CHANGED_FILES`, `BRACES_MUTATE_OUT_DIR`) and standalone CLI mode
(`--target <go-pkg-dir> --out <report.jsonl>`).
"""
import argparse
import json
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

STATUS_MAP = {
    "KILLED": "killed",
    "LIVED": "survived",
    "NOT COVERED": "no_coverage",
    "TIMED OUT": "timed_out",
    "RUN TIMED OUT": "timed_out",
    "NOT VIABLE": "unviable",
    "SKIPPED": "unviable",
    "ERRORED": "unviable",
    "FLAKY": "survived",
}


def find_gremlins() -> str:
    found = shutil.which("gremlins")
    if found:
        return found
    gopath = subprocess.check_output(["go", "env", "GOPATH"], text=True).strip()
    candidate = Path(gopath) / "bin" / "gremlins"
    if candidate.is_file():
        return str(candidate)
    raise RuntimeError("gremlins not found on PATH or $GOPATH/bin")


def find_go_mod_root(start: Path, repo_root: Path) -> Path | None:
    cur = start if start.is_dir() else start.parent
    while cur.is_relative_to(repo_root):
        if (cur / "go.mod").is_file():
            return cur
        if cur == repo_root:
            break
        cur = cur.parent
    return None


def collect_target_packages(repo_root: Path, files: list[str]) -> dict[Path, list[str]]:
    grouped: dict[Path, set[str]] = {}
    for rel in files:
        cleaned = rel.strip()
        if not cleaned.endswith(".go") or cleaned.endswith("_test.go"):
            continue
        abs_path = (repo_root / cleaned).resolve()
        if not abs_path.is_file():
            continue
        mod_root = find_go_mod_root(abs_path, repo_root)
        if mod_root is None:
            continue
        pkg_rel = abs_path.parent.relative_to(mod_root)
        pkg_arg = "." if str(pkg_rel) == "." else f"./{pkg_rel.as_posix()}"
        grouped.setdefault(mod_root, set()).add(pkg_arg)
    return {k: sorted(v) for k, v in grouped.items()}


def normalize_gremlins_json(raw: dict, repo_root: Path, mod_root: Path) -> list[dict]:
    mod_name = raw.get("go_module", "")
    mod_rel = mod_root.relative_to(repo_root).as_posix()
    outcomes: list[dict] = []
    for fentry in raw.get("files", []):
        fname = fentry.get("file_name", "")
        for mut in fentry.get("mutations", []):
            pkg = mut.get("package", "")
            sub = pkg[len(mod_name):].lstrip("/") if mod_name and pkg.startswith(mod_name) else ""
            parts = [p for p in (mod_rel, sub, fname) if p and p != "."]
            rel_path = "/".join(parts)
            status = STATUS_MAP.get(mut.get("status", ""), "unviable")
            outcomes.append({
                "mutant_id": mut.get("id", ""),
                "file_path": rel_path,
                "line": max(1, int(mut.get("line", 1))),
                "description": f"{mut.get('type', '')} in {mut.get('function', '')}",
                "status": status,
            })
    return outcomes


def run_gremlins_for_module(gremlins_bin: str, mod_root: Path, pkgs: list[str], repo_root: Path) -> list[dict]:
    with tempfile.NamedTemporaryFile(suffix=".json", delete=False) as tf:
        tmp_json = Path(tf.name)
    try:
        cmd = [gremlins_bin, "unleash", "--output", str(tmp_json), *pkgs]
        proc = subprocess.run(cmd, cwd=mod_root, capture_output=True, text=True)
        if not tmp_json.is_file() or tmp_json.stat().st_size == 0:
            raise RuntimeError(f"gremlins failed (exit {proc.returncode}): {proc.stderr[-500:]}")
        raw = json.loads(tmp_json.read_text(encoding="utf-8"))
        return normalize_gremlins_json(raw, repo_root, mod_root)
    finally:
        tmp_json.unlink(missing_ok=True)


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Run gremlins mutation testing and emit braces-jsonl")
    parser.add_argument("--repo-root", default=".")
    parser.add_argument("--target", action="append", default=[], help="Go package dir relative to repo root")
    parser.add_argument("--out", default="", help="Output JSONL path")
    return parser.parse_args()


def resolve_targets_and_out(args: argparse.Namespace, repo_root: Path) -> tuple[dict[Path, list[str]], Path]:
    if args.target:
        grouped: dict[Path, set[str]] = {}
        for tgt in args.target:
            abs_dir = (repo_root / tgt).resolve()
            mod_root = find_go_mod_root(abs_dir, repo_root)
            if mod_root is None:
                raise RuntimeError(f"no go.mod found above {tgt}")
            pkg_rel = abs_dir.relative_to(mod_root)
            grouped.setdefault(mod_root, set()).add("." if str(pkg_rel) == "." else f"./{pkg_rel.as_posix()}")
        out_path = Path(args.out) if args.out else repo_root / ".braces" / "reports" / "mutants.jsonl"
        return {k: sorted(v) for k, v in grouped.items()}, out_path
    changed = [f for f in os.environ.get("BRACES_MUTATE_CHANGED_FILES", "").split(",") if f.strip()]
    out_dir = Path(os.environ.get("BRACES_MUTATE_OUT_DIR", ".braces/reports"))
    out_path = Path(args.out) if args.out else out_dir / "report.jsonl"
    return collect_target_packages(repo_root, changed), out_path


def main() -> int:
    args = parse_args()
    repo_root = Path(args.repo_root).resolve()
    targets, out_path = resolve_targets_and_out(args, repo_root)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    outcomes: list[dict] = []
    if targets:
        gremlins_bin = find_gremlins()
        for mod_root, pkgs in targets.items():
            outcomes.extend(run_gremlins_for_module(gremlins_bin, mod_root, pkgs, repo_root))
    out_path.write_text("\n".join(json.dumps(o) for o in outcomes) + ("\n" if outcomes else ""), encoding="utf-8")
    print(f"[run-diff-mutants] wrote {len(outcomes)} mutant outcomes to {out_path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
