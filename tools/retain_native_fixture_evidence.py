"""Retain bounded original native fixture observations; never infer acceptance."""
from __future__ import annotations

import argparse
import hashlib
import itertools
import json
import os
from pathlib import Path
import shutil

GROUPS = (
    ("work-cargo-recovery-evidence", "*/*.json"),
    ("work-cargo-retry-evidence", "*/*.json"),
    ("housing-journey-evidence", "*.json"),
    ("development-journey-evidence", "*.json"),
    ("world/development-journey-evidence", "*.json"),
    ("development-lectern-evidence", "*.json"),
    ("growth-journey-evidence", "*.json"),
    ("world/growth-journey-evidence", "*.json"),
    ("native-arrival-evidence", "*.json"),
    ("world/development-custody-evidence", "*.json"),
    ("world/colossus-mastery-evidence", "*.json"),
    ("world/weapon-funds-evidence", "*.json"),
    ("world/native-gate-lifecycle-evidence", "*.json"),
)
FILE_BYTES = 64 * 1024 * 1024
TOTAL_BYTES = 128 * 1024 * 1024
FILE_COUNT = 128
DISCOVERY_COUNT = 512


def retain(source: Path, destination: Path) -> dict:
    source, destination = Path(source), Path(destination)
    report = {
        "schema": 1, "status": "diagnostic_only",
        "scope": "Original fixture JSON; native XML and existing acceptance readers remain authoritative.",
        "source_commit": os.environ.get("GITHUB_SHA", "local"),
        "limits": {"file_bytes": FILE_BYTES, "total_bytes": TOTAL_BYTES, "files": FILE_COUNT, "discovered_files": DISCOVERY_COUNT},
        "retained_bytes": 0, "retained_files": 0, "groups": [], "files": [],
        "discovered_files": 0, "undiscovered_files_unknown": False,
    }
    destination.mkdir(parents=True, exist_ok=True)
    root = source.resolve()
    for directory, pattern in GROUPS:
        folder = source / directory
        remaining = DISCOVERY_COUNT - report["discovered_files"]
        if remaining <= 0:
            report["groups"].append({"directory": directory, "present": folder.is_dir(), "discovery_status": "not_scanned_limit"})
            report["undiscovered_files_unknown"] |= folder.is_dir()
            continue
        observed = list(itertools.islice(folder.glob(pattern), remaining + 1))
        truncated = len(observed) > remaining
        candidates = sorted(observed[:remaining])
        report["discovered_files"] += len(candidates)
        report["undiscovered_files_unknown"] |= truncated
        report["groups"].append({"directory": directory, "present": folder.is_dir(),
                                 "discovered_files": len(candidates),
                                 "discovery_status": "truncated_limit" if truncated else "complete"})
        for path in candidates:
            relative = path.relative_to(source)
            entry = {"path": relative.as_posix()}
            report["files"].append(entry)
            if path.is_symlink() or not path.is_file() or not path.resolve().is_relative_to(root):
                entry["status"] = "not_owned_regular_file"
                continue
            size = path.stat().st_size
            entry["size_bytes"] = size
            if size > FILE_BYTES:
                entry["status"] = "file_limit"
                continue
            if report["retained_files"] >= FILE_COUNT or report["retained_bytes"] + size > TOTAL_BYTES:
                entry["status"] = "total_limit"
                continue
            target = destination / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(path, target)
            digest = hashlib.sha256()
            with target.open("rb") as stream:
                for block in iter(lambda: stream.read(1024 * 1024), b""):
                    digest.update(block)
            entry.update(status="retained", sha256=digest.hexdigest())
            report["retained_files"] += 1
            report["retained_bytes"] += target.stat().st_size
    (destination / "retention.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    return report


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, type=Path)
    parser.add_argument("--destination", required=True, type=Path)
    args = parser.parse_args()
    report = retain(args.source, args.destination)
    print(json.dumps({"status": report["status"], "retained_files": report["retained_files"],
                      "retained_bytes": report["retained_bytes"],
                      "undiscovered_files_unknown": report["undiscovered_files_unknown"],
                      "omitted_files": sum(row["status"] != "retained" for row in report["files"])}))


if __name__ == "__main__":
    main()
