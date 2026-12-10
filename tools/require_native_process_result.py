#!/usr/bin/env python3
"""Fail a native launch task unless its own report and normal-stop receipt agree.

This is a process-completion gate. The complete independent native evidence
reader remains required for owner, movement, currency and gameplay acceptance.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re


def require(condition, message):
    if not condition:
        raise ValueError(message)


def verify(directory, kind, phase, source, metadata_only=False):
    require(re.fullmatch(r"[0-9a-f]{40}", source) is not None,
            "Native qualification requires an exact committed source identity")
    require(kind in ("population", "regional-food") and phase in ("fresh", "reopen"),
            "Unknown native process kind or phase")
    require(not metadata_only or kind == "regional-food" and phase == "fresh",
            "Metadata diagnostics require a separate fresh regional process")
    prefix = "population" if kind == "population" else "regional-food"
    report_phase = "metadata" if metadata_only else phase
    status = "diagnostic_complete" if metadata_only else "passed"
    report_path = directory / f"{prefix}-{report_phase}.json"
    raw = report_path.read_bytes()
    report = json.loads(raw)
    stopped = json.loads((directory / f"{prefix}-{report_phase}-stopped.json").read_bytes())
    require(report.get("status") == status and stopped.get("status") == status,
            "Native process did not produce successful observations and a completed normal stop")
    require(report.get("phase") == report_phase and
            (kind == "population" or stopped.get("phase") == report_phase),
            "Native result belongs to a different process phase")
    require(report.get("source") == source and stopped.get("source") == source,
            "Native report or normal-stop receipt belongs to another source")
    require(type(report.get("process_id")) is int and report["process_id"] > 0 and
            type(stopped.get("process_id")) is int and stopped["process_id"] == report["process_id"] and
            isinstance(report.get("session"), str) and report["session"] and stopped.get("session") == report["session"],
            "Native report and normal-stop receipt belong to different processes")
    require(stopped.get("report_sha256") == hashlib.sha256(raw).hexdigest(),
            "Native report bytes changed after the original normal stop")
    if kind == "population" and "daily_schedule" in report:
        require(report["daily_schedule"].get("mode") == "native_natural_daylight"
                and report["daily_schedule"].get("daylight_cycle") is True
                and stopped.get("normal_stop_completed") is True,
                "Daily schedule needs an actual successful original native stopServer return")
    if metadata_only:
        for row in (report, stopped):
            require(row.get("metadata_only") is True and row.get("diagnostic_only") is True and
                    row.get("passed") is False and row.get("acceptance_eligible") is False and
                    row.get("acceptance_qualified") is False,
                    "Metadata diagnostic cannot be classified as gameplay acceptance")
        require(stopped.get("normal_stop_observed") is True, "Missing diagnostic normal-stop observation")
    return dict(status="diagnostic_verified" if metadata_only else "process_verified",
                source=source, kind=kind, phase=report_phase, process_id=report["process_id"],
                scope="Process result and normal stop only; independent complete native evidence verification remains mandatory")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", type=Path, required=True)
    parser.add_argument("--kind", choices=("population", "regional-food"), required=True)
    parser.add_argument("--phase", choices=("fresh", "reopen"), required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--metadata-only", action="store_true")
    args = parser.parse_args()
    try:
        result = verify(args.directory, args.kind, args.phase, args.source, args.metadata_only)
    except (OSError, ValueError, KeyError, TypeError) as failure:
        print(json.dumps(dict(status="rejected", reason=str(failure)), sort_keys=True))
        return 1
    print(json.dumps(result, sort_keys=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
