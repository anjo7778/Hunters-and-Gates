"""Index the diagnostic's original bounded TXT without promoting it to acceptance.

Usage: python inspect_stalls.py ORIGINAL_TXT OUTPUT_JSON
Incomplete, truncated, stopped, or transitioning records remain explicit.
An unchanged heartbeat and one sampled stack do not prove continuous blocking.
"""
from __future__ import annotations

import hashlib
import json
from pathlib import Path
import re
import sys


FIELD = re.compile(r"(?:^| )([a-z][a-z0-9_]*)=(.*?)(?= [a-z][a-z0-9_]*=|$)")


def fields(line: str) -> dict:
    result = {}
    for key, value in FIELD.findall(line):
        if value in ("true", "false"):
            value = value == "true"
        elif re.fullmatch(r"-?\d+", value):
            value = int(value)
        result[key] = value
    return result


def inspect(path: Path) -> dict:
    raw = path.read_bytes()
    text = raw.decode("ascii")
    lines = text.splitlines()
    records, sessions, errors = [], [], []
    active = None
    thread = None
    header = {}
    for number, line in enumerate(lines, 1):
        if line.startswith("HG_NATIVE_FLIGHT_STALLS "):
            header = fields(line)
        elif line.startswith("HG_NATIVE_FLIGHT_SESSION_"):
            sessions.append({"line": number, "kind": line.split(" ", 1)[0], **fields(line)})
        elif line.startswith("HG_NATIVE_FLIGHT_STALL_CAPTURE_ERROR"):
            errors.append({"line": number, **fields(line)})
        elif line.startswith("HG_NATIVE_FLIGHT_STALL_BEGIN "):
            if active is not None:
                records.append(active)
            active = {"first_line": number, "complete": False, "metadata": fields(line), "threads": []}
            thread = None
        elif active is not None and line.startswith("HG_NATIVE_FLIGHT_STALL_END "):
            active["metadata"].update(fields(line))
            active["last_line"] = number
            active["complete"] = True
            records.append(active)
            active = thread = None
        elif active is not None and line.startswith("thread_id="):
            thread = {**fields(line), "frames": []}
            active["threads"].append(thread)
        elif active is not None and thread is not None and line.startswith("  at "):
            thread["frames"].append(line[5:])
        elif active is not None and thread is not None and line.startswith("  waiting_on="):
            thread.update(fields(line.strip()))
        elif active is not None and line:
            active["metadata"].update(fields(line))
    if active is not None:
        records.append(active)
    for record in records:
        metadata = record["metadata"]
        record["active_unchanged_heartbeat_at_sample_boundaries"] = (
            record["complete"]
            and metadata.get("record_truncated") is False
            and metadata.get("session_running_at_entry") is True
            and metadata.get("session_running_at_exit") is True
            and metadata.get("stopped_or_transitional_sample") is False
            and metadata.get("heartbeat_changed_before_capture") is False
            and metadata.get("heartbeat_changed_during_capture") is False
            and metadata.get("heartbeat_changed_since_trigger") is False
        )
        selected = [item for item in record["threads"] if item.get("thread_id") == metadata.get("server_thread_id")]
        record["exact_server_thread"] = selected[0] if len(selected) == 1 else None
    counts = {}
    for record in records:
        phase = record["metadata"].get("trigger_heartbeat_phase", "unknown")
        counts[phase] = counts.get(phase, 0) + 1
    return {
        "schema": 1,
        "scope": "Derived index of original diagnostic TXT; no full-journey acceptance or continuous-blocking attribution",
        "original": {"bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest(),
                     "git_blob": hashlib.sha1(b"blob " + str(len(raw)).encode() + b"\0" + raw).hexdigest()},
        "header": header,
        "observed_file_within_256_kib": len(raw) <= 262144,
        "record_count": len(records),
        "complete_records": sum(row["complete"] for row in records),
        "active_unchanged_boundary_records": sum(row["active_unchanged_heartbeat_at_sample_boundaries"] for row in records),
        "trigger_phase_counts": counts,
        "selected_thread_limit_observed": all(len(row["threads"]) <= 5 for row in records),
        "frame_limit_observed": all(len(thread["frames"]) <= 32 for row in records for thread in row["threads"]),
        "sessions": sessions,
        "capture_errors": errors,
        "records": records,
        "interpretation_limits": [
            "An aged RETURN heartbeat includes work outside tickServer and is not a tickServer duration.",
            "Stacks are instantaneous observations; unchanged boundary heartbeats do not prove the entire preceding gap had the same stack.",
            "Stopped, incomplete, truncated, or changed-heartbeat samples cannot be assigned to a continuous active stall.",
            "Thread CPU values are cumulative lifetime counters, not time spent in the sampled stack.",
            "The global32 budget and5s trigger select a bounded subset of long gaps, not a whole-run performance profile.",
        ],
    }


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    result = inspect(Path(sys.argv[1]))
    Path(sys.argv[2]).write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps({key: result[key] for key in (
        "original", "header", "record_count", "complete_records", "active_unchanged_boundary_records", "trigger_phase_counts"
    )}, indent=2))
