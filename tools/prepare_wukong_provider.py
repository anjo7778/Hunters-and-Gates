"""Reproduce the staff-only provider from its exact, reviewed upstream commit."""
from __future__ import annotations

import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import json
import hashlib


UPSTREAM = "https://github.com/genkiproject/WukongCompact.git"
SOURCE = "8fabccd3e2753907cbb102a8c0d6e84aa150f65c"
ROOT = Path(__file__).resolve().parents[1]


def git(folder: Path, *arguments: str, capture: bool = False) -> str:
    result = subprocess.run(["git", "-C", str(folder), *arguments], check=True,
                            text=True, stdout=subprocess.PIPE if capture else None)
    return result.stdout.strip() if capture else ""


def prepare(root: Path = ROOT, upstream: Path | None = None) -> None:
    root = root.resolve()
    cache = upstream.resolve() if upstream is not None else root / ".wukong-upstream"
    if upstream is not None:
        if not (cache / ".git").exists():
            raise RuntimeError("The supplied Wukong source must be an existing Git checkout.")
    elif not cache.exists():
        cache.mkdir()
        git(cache, "init")
        git(cache, "remote", "add", "origin", UPSTREAM)
        git(cache, "fetch", "--depth=1", "origin", SOURCE)
        git(cache, "checkout", "--detach", "FETCH_HEAD")
    elif not (cache / ".git").exists():
        raise RuntimeError("The dedicated Wukong source cache is not a Git checkout.")

    # The generator reads the pinned Git objects. A different or edited checkout
    # is a configuration error, never permission to replace someone's work.
    if git(cache, "rev-parse", "HEAD", capture=True) != SOURCE:
        raise RuntimeError("Wukong source does not match the reviewed commit.")
    if git(cache, "status", "--porcelain", "--untracked-files=all", capture=True):
        raise RuntimeError("Wukong source checkout must be clean; local edits are preserved.")
    node = os.environ.get("CODEX_PRIMARY_RUNTIME_NODE") or shutil.which("node")
    if not node:
        raise RuntimeError("Node.js is required to reproduce the native staff sources.")
    output = root / ".wukong-port-work"
    ownership = output / ".generated-source-inventory.json"
    if output.exists() or output.is_symlink():
        if output.is_symlink() or not output.is_dir():
            raise RuntimeError("Existing Wukong output is not owned by this generator; move it aside first.")
        # Gradle creates declared output directories before invoking this task.
        # An empty directory has nothing to replace; nonempty trees still need
        # our exact inventory and must contain no local edits or links.
        if any(output.iterdir()):
            if not ownership.is_file():
                raise RuntimeError("Existing Wukong output is not owned by this generator; move it aside first.")
            prior = json.loads(ownership.read_text())
            actual = {str(path.relative_to(output)): hashlib.sha256(path.read_bytes()).hexdigest()
                      for path in output.rglob("*") if path.is_file() and path != ownership}
            if prior != actual or any(path.is_symlink() for path in output.rglob("*")):
                raise RuntimeError("Generated Wukong output contains local changes; they are preserved.")
    # Build a new directory completely before replacing our unedited generated
    # output. A failed migration must not leave a partial usable source tree.
    with tempfile.TemporaryDirectory(prefix=".wukong-prepare-", dir=root) as temporary:
        prepared = Path(temporary) / "source"
        subprocess.run([node, str(root / "tools/prepare_wukong_staff_neoforge.mjs"),
                        str(cache), str(prepared)], cwd=root, check=True)
        inventory = {str(path.relative_to(prepared)): hashlib.sha256(path.read_bytes()).hexdigest()
                     for path in prepared.rglob("*") if path.is_file()}
        (prepared / ownership.name).write_text(json.dumps(inventory, sort_keys=True) + "\n")
        if output.exists():
            shutil.rmtree(output)
        prepared.rename(output)
    print("Verified and generated native Wukong staff source " + SOURCE)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--upstream", type=Path,
                        help="Reuse a clean checkout of the same exact upstream commit.")
    options = parser.parse_args()
    prepare(upstream=options.upstream)
