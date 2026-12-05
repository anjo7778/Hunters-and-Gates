"""Retain a bounded window of original passive diagnostic lines, never acceptance."""
from __future__ import annotations

import argparse
from collections import deque
import hashlib
import json
from pathlib import Path
import re


PREFIXES = (
    b"HG_NATIVE_FAILURE_OBSERVATION ",
    b"HG_RAIL_OBSERVER_OBSERVATION ",
    b"HG_NPC_CORE_OBSERVATION ",
    b"HG_NATIVE_WEAPON_FUNDS_FAILURE ",
)
# Separate from the existing 64-line/256-KiB weapon-funds transcript. A rail
# failure can flush (32 samples + 16 events) * 24 fields + 10 summary fields.
LIMITS = {"scan_bytes": 128 * 1024 * 1024, "line_bytes": 1024,
          "retained_bytes": 2 * 1024 * 1024, "retained_lines": 2048}


def _paths(root: Path, source: Path, output: Path, profile: str) -> tuple[Path, Path, Path]:
    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_-]{0,63}", profile):
        raise ValueError("Diagnostic profile must be a simple bounded filename label")
    root = root.resolve(strict=True)
    if not root.is_dir():
        raise ValueError("Diagnostic root must be the known repository directory")
    source = source if source.is_absolute() else root / source
    output = output if output.is_absolute() else root / output
    for path in (source, output):
        if not path.resolve().is_relative_to(root) or not path.is_relative_to(root):
            raise ValueError("Diagnostic paths must remain within the known repository root")
        for component in (path, *path.parents):
            if component == root:
                break
            if component.is_symlink():
                raise ValueError("Diagnostic paths cannot traverse a symbolic link")
    log = output / (profile + "-native-observations.log")
    receipt = output / (profile + "-native-observations-retention.json")
    for target in (log, receipt):
        if target.is_symlink() or target.exists() and not target.is_file():
            raise ValueError("Diagnostic output must be a regular file")
        if target.exists() and target.stat().st_nlink != 1:
            raise ValueError("Diagnostic output cannot overwrite a hardlinked file")
        if target.resolve() == source.resolve():
            raise ValueError("Diagnostic output cannot overwrite its original source")
    output.mkdir(parents=True, exist_ok=True)
    return source, log, receipt


def retain(source: Path, output: Path, profile: str, *, root: Path, limits: dict | None = None) -> dict:
    """Copy only complete allowlisted lines; count every omitted matching line.

    The newest complete matching lines are kept in original order. Oversized
    lines are drained in bounded reads. A scan boundary never manufactures a
    complete line. Neither this record nor its contents grant a test pass.
    """
    source, output = Path(source), Path(output)
    bounds = dict(LIMITS if limits is None else limits)
    if set(bounds) != set(LIMITS) or any(type(value) is not int or value <= 0 for value in bounds.values()):
        raise ValueError("Diagnostic limits must be positive integral byte/line limits")
    root = Path(root).resolve(strict=True)
    source, log, receipt = _paths(root, source, output, profile)
    report = {
        "schema": 1, "kind": "bounded_original_native_observations_v1",
        "scope": "OBSERVATION_ONLY_NO_ACCEPTANCE", "profile": profile,
        "source": source.relative_to(root).as_posix(), "source_state": "missing", "source_bytes": 0,
        "limits": bounds, "prefixes": [prefix.decode("ascii") for prefix in PREFIXES],
        "scanned_bytes": 0, "matched_lines": 0, "retained_lines": 0, "retained_bytes": 0,
        "oversized_matches_dropped": 0, "capacity_matches_dropped": 0,
        "incomplete_matches_dropped": 0, "partial_line_dropped": False,
        "scan_limit_reached": False, "source_changed_during_scan": False,
        "source_sha256": None, "scanned_bytes_sha256": None,
        "retained_sha256": None, "record_window_complete": False,
    }
    retained = deque()
    scanned_digest = hashlib.sha256()
    if source.is_file():
        report["source_state"] = "regular_file"
        before = source.stat()
        report["source_bytes"] = before.st_size
        scan_end = min(before.st_size, bounds["scan_bytes"])
        overlap_size = max(map(len, PREFIXES)) - 1
        with source.open("rb") as stream:
            while report["scanned_bytes"] < scan_end:
                line = stream.readline(min(bounds["line_bytes"] + 1, scan_end - report["scanned_bytes"]))
                if not line:
                    break
                report["scanned_bytes"] += len(line)
                scanned_digest.update(line)
                matched = any(prefix in line for prefix in PREFIXES)
                oversized = len(line) > bounds["line_bytes"]
                complete = line.endswith(b"\n") or report["scanned_bytes"] == before.st_size
                overlap = line[-overlap_size:]
                while not complete and report["scanned_bytes"] < scan_end:
                    rest = stream.readline(min(bounds["line_bytes"] + 1, scan_end - report["scanned_bytes"]))
                    if not rest:
                        break
                    report["scanned_bytes"] += len(rest)
                    scanned_digest.update(rest)
                    window = overlap + rest
                    matched = matched or any(prefix in window for prefix in PREFIXES)
                    overlap = window[-overlap_size:]
                    oversized = True
                    complete = rest.endswith(b"\n") or report["scanned_bytes"] == before.st_size
                if matched:
                    report["matched_lines"] += 1
                if not complete:
                    report["partial_line_dropped"] = True
                    report["incomplete_matches_dropped"] += int(matched)
                    break
                if not matched:
                    continue
                if oversized:
                    report["oversized_matches_dropped"] += 1
                    continue
                if len(line) > bounds["retained_bytes"]:
                    report["capacity_matches_dropped"] += 1
                    continue
                while retained and (len(retained) >= bounds["retained_lines"]
                                    or report["retained_bytes"] + len(line) > bounds["retained_bytes"]):
                    report["retained_bytes"] -= len(retained.popleft())
                    report["capacity_matches_dropped"] += 1
                retained.append(line)
                report["retained_bytes"] += len(line)
        try:
            after = source.stat()
            report["source_changed_during_scan"] = (before.st_size, before.st_mtime_ns, before.st_ino) != (after.st_size, after.st_mtime_ns, after.st_ino)
        except FileNotFoundError:
            report["source_changed_during_scan"] = True
        report["scan_limit_reached"] = report["scanned_bytes"] < before.st_size
        report["scanned_bytes_sha256"] = scanned_digest.hexdigest()
        if not report["scan_limit_reached"] and not report["source_changed_during_scan"]:
            report["source_sha256"] = report["scanned_bytes_sha256"]
        report["record_window_complete"] = not any(report[key] for key in (
            "scan_limit_reached", "source_changed_during_scan", "oversized_matches_dropped",
            "capacity_matches_dropped", "incomplete_matches_dropped", "partial_line_dropped"))
    elif source.exists():
        report["source_state"] = "non_regular_file_rejected"
    data = b"".join(retained)
    report["retained_lines"] = len(retained)
    report["retained_sha256"] = hashlib.sha256(data).hexdigest()
    # Also clear any prior diagnostic window when this invocation has no source.
    # The original source is never opened for writing.
    log.write_bytes(data)
    receipt.write_text(json.dumps(report, indent=2, allow_nan=False) + "\n", encoding="utf-8")
    return report


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1],
                        help="Known repository root; source and output must remain inside it")
    parser.add_argument("--source", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--profile", required=True)
    args = parser.parse_args()
    report = retain(args.source, args.output, args.profile, root=args.root)
    print(json.dumps(report, indent=2, allow_nan=False))


if __name__ == "__main__":
    main()
