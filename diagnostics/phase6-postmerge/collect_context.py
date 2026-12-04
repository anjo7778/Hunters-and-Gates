"""Retain bounded diagnostic inputs after a native command; never grant acceptance."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "tools"))
from compatibility import scrub


def identity(data):
    return {"bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}


def scrub_bounded(data, limit, *, tail=False):
    lines, omitted = [], 0
    for line in data.decode("utf-8", errors="replace").splitlines(keepends=True):
        length = len(line.rstrip("\r\n"))
        if length > 1024:
            lines.append(f"[omitted diagnostic log line: {length} retained characters; limit 1024]\n")
            omitted += 1
        else:
            lines.append(line)
    clean = scrub("".join(lines)).encode("utf-8")
    truncated = len(clean) > limit
    bounded = clean[-limit:] if tail else clean[:limit]
    return bounded.decode("utf-8", errors="ignore").encode("utf-8"), {
        "omitted_overlong_lines": omitted, "final_bound_applied": truncated}


def retain_file(source, target, limit=8 * 1024 * 1024):
    if not source.is_file() or source.is_symlink():
        return {"status": "missing_or_linked", "source": str(source)}
    with source.open("rb") as stream:
        data = stream.read(limit + 1)
    if len(data) > limit:
        return {"status": "exceeds_bound", "source": str(source), "bound": limit}
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(data)
    return {"status": "original_bytes", "source": str(source), **identity(data)}


def retain_stdout(source, output):
    report = {"status": "missing_or_linked", "scan_bound_bytes": 128 * 1024 * 1024,
              "tail_bound_bytes": 2 * 1024 * 1024, "context_bound_bytes": 64 * 1024,
              "context_bound_blocks": 4, "context_lines_after_marker": 64,
              "line_bound_bytes": 1024, "matched_markers": 0, "retained_blocks": 0,
              "omitted_long_context_lines": 0, "context_capacity_dropped_lines": 0,
              "context_blocks_meaning": "admitted marker windows; not a completeness claim",
              "scanned_bytes": 0}
    if not source.is_file() or source.is_symlink():
        return report
    size = source.stat().st_size
    with source.open("rb") as stream:
        stream.seek(max(0, size - report["tail_bound_bytes"]))
        tail = stream.read(report["tail_bound_bytes"])
    clean, tail_scrub = scrub_bounded(tail, report["tail_bound_bytes"], tail=True)
    (output / "native-stdout-tail.scrubbed.log").write_bytes(clean)
    report.update(status="scrubbed_diagnostic_only", source_bytes=size,
                  original_tail=identity(tail), scrubbed_tail=identity(clean), tail_scrub=tail_scrub)
    context = bytearray()
    remaining = 0
    with source.open("rb") as stream:
        while report["scanned_bytes"] < min(size, report["scan_bound_bytes"]):
            budget = report["scan_bound_bytes"] - report["scanned_bytes"]
            line = stream.readline(min(report["line_bound_bytes"] + 1, budget))
            if not line:
                break
            report["scanned_bytes"] += len(line)
            marker = b"HG_NATIVE_FUEL_PRE_ADVANCE" in line
            if marker:
                report["matched_markers"] += 1
                if report["retained_blocks"] < report["context_bound_blocks"]:
                    report["retained_blocks"] += 1
                    remaining = 1 + report["context_lines_after_marker"]
            complete = line.endswith(b"\n") or report["scanned_bytes"] >= size
            oversized = len(line) > report["line_bound_bytes"]
            while not complete and report["scanned_bytes"] < report["scan_bound_bytes"]:
                budget = report["scan_bound_bytes"] - report["scanned_bytes"]
                rest = stream.readline(min(report["line_bound_bytes"] + 1, budget))
                if not rest:
                    complete = True
                    break
                oversized = True
                report["scanned_bytes"] += len(rest)
                complete = rest.endswith(b"\n") or report["scanned_bytes"] >= size
            if remaining:
                if oversized or not complete:
                    report["omitted_long_context_lines"] += 1
                elif len(context) + len(line) <= report["context_bound_bytes"]:
                    context.extend(line)
                else:
                    report["context_capacity_dropped_lines"] += 1
                remaining -= 1
    clean_context, context_scrub = scrub_bounded(context, report["context_bound_bytes"])
    (output / "fuel-checkpoint-context.scrubbed.log").write_bytes(clean_context)
    report["original_context"] = identity(context)
    report["scrubbed_context"] = identity(clean_context)
    report["context_scrub"] = context_scrub
    report["scan_limit_reached"] = report["scanned_bytes"] < size
    return report


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--profile", choices=("city", "modern"), required=True)
    parser.add_argument("--stdout", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    run = Path("addon/build/gametest-world")
    files = {}
    for name, relative in (("native.xml", "gametest-results.xml"),
                           ("terrain-calibration.json", "terrain-evidence/terrain-calibration.json")):
        files[name] = retain_file(run / relative, args.output / name)
    report = {
        "kind": "bounded_postmerge_native_diagnostic_v1",
        "status": "diagnostic_only_no_acceptance_granted",
        "profile": args.profile,
        "source_commit": os.environ.get("GITHUB_SHA"),
        "checkout_head": subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip(),
        "tracked_status": subprocess.check_output(["git", "status", "--short", "--untracked-files=no"], text=True),
        "original_files": files,
        "stdout": retain_stdout(args.stdout, args.output),
    }
    (args.output / "retention.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
