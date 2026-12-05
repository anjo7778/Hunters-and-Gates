#!/usr/bin/env python3
"""Summarize exact original diagnostic rows without replacing gameplay acceptance."""
import argparse
from collections import Counter, defaultdict
import hashlib
import json
from pathlib import Path
import re


def identity(raw):
    return {"bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest(),
            "git_blob": hashlib.sha1(b"blob " + str(len(raw)).encode() + b"\0" + raw).hexdigest()}


def inspect(path, source):
    raw = path.read_bytes()
    if len(raw) > 16 * 1024 * 1024:
        raise ValueError("Original result exceeds this reader's explicit16MiB inspection bound")
    result = json.loads(raw)
    if result.get("source_commit") != source:
        raise ValueError("Original report source does not equal the explicitly selected diagnostic source")
    summary = {"schema": 1, "kind": "derived_original_rail_protocol_analysis", "source": source,
               "original_report": identity(raw), "original_gameplay_status": result.get("status"),
               "original_current_step": result.get("current_step"), "original_error": result.get("error"),
               "acceptance_scope": "Analysis only; original runtime and unchanged strict-verifier outcomes remain separate."}
    trace = result.get("native_rail_protocol_observation")
    if not isinstance(trace, dict):
        summary["protocol"] = {"present": False, "meaning": "No retained trace; not evidence that no protocol calls occurred."}
        return summary
    summary["protocol"] = {"present": True, "producer_metadata": {
        k: v for k, v in trace.items() if k not in ("contexts", "first_events", "last_events")}}
    if trace.get("output_cap_exceeded") or trace.get("observer_snapshot_unavailable"):
        summary["protocol"]["meaning"] = "Producer explicitly could not retain a complete bounded trace; no absent-event inference."
        return summary
    if trace.get("schema") != 1 or trace.get("kind") != "bounded_original_rail_protocol_observation_v1":
        raise ValueError("Unrecognized original observer schema")
    contexts, first, last = trace.get("contexts"), trace.get("first_events"), trace.get("last_events")
    if not all(isinstance(x, list) for x in (contexts, first, last)):
        raise ValueError("Original observer lists missing")
    if len(contexts) > 16 or len(first) > 16 or len(last) > 80:
        raise ValueError("Original lists exceed the frozen source retention bounds")
    events = first + last
    by_context = {row["id"]: row for row in contexts}
    if len(by_context) != len(contexts):
        raise ValueError("Duplicate retained context IDs")
    sequences = [row["sequence"] for row in events]
    if sequences != sorted(set(sequences)):
        raise ValueError("Retained event sequences are duplicated or out of order")
    gaps = [(a + 1, b - 1) for a, b in zip(sequences, sequences[1:]) if b != a + 1]
    errors = []
    if trace.get("observer_errors") == 0:
        total = trace["events_total"]
        if len(first) != min(total, 16) or len(last) != max(0, min(total - 16, 80)):
            errors.append("Visible event counts do not match the zero-error producer's first/tail rule")
        if trace["events_dropped"] != total - len(events):
            errors.append("Dropped-event count does not match the zero-error producer's visible count")
        if first and first[0]["sequence"] != 1:
            errors.append("The retained first window does not begin at event1")
        if events and events[-1]["sequence"] != total:
            errors.append("The retained tail does not reach the producer's final captured event")
    calls = defaultdict(list)
    for row in events:
        if not isinstance(row.get("facts"), dict):
            raise ValueError("Original event facts are not an object")
        if not isinstance(row.get("kind"), str) or not isinstance(row.get("thread"), str):
            raise ValueError("Original event identity is malformed")
        if not re.fullmatch(r"-?[0-9]+", row.get("observation_nanos", "")):
            raise ValueError("Original passive monotonic observation is not an exact decimal string")
        if row["call"]:
            calls[row["call"]].append(row)
    paired = []
    for call, rows in sorted(calls.items()):
        starts = [r for r in rows if r["kind"].endswith("_begin")]
        ends = [r for r in rows if r["kind"].endswith("_return")]
        if len(starts) > 1 or len(ends) > 1:
            errors.append(f"Repeated captured begin/return for call{call}")
        begin, end = (starts[0] if starts else None), (ends[0] if ends else None)
        context = by_context.get(rows[0]["context"])
        record = {"call": call, "context": rows[0]["context"],
                  "context_retained": context is not None,
                  "journey": context.get("journey") if context else None,
                  "leg": context.get("leg") if context else None,
                  "begin": begin, "return": end,
                  "complete_visible_pair": begin is not None and end is not None}
        if begin is not None and end is not None:
            if begin["sequence"] >= end["sequence"] or begin["kind"][:-6] != end["kind"][:-7]:
                errors.append(f"Inconsistent paired method identity/order for call{call}")
            record["observed_elapsed_nanos"] = int(end["observation_nanos"]) - int(begin["observation_nanos"])
        if begin and begin["kind"] == "allow_packet_begin":
            car = begin["facts"].get("packet_car")
            record["guard_packet_scope"] = "dismount" if isinstance(car, int) and car < 0 else "on_vehicle" if isinstance(car, int) else "unsummarized_payload"
            record["interpretation"] = "Original guard result only; it does not establish simulator rider registration."
        paired.append(record)
    dispatch = []
    for row in events:
        if row["kind"] == "native_transport_consumer_begin":
            scheduled = row["facts"].get("scheduled_call")
            dispatch.append({"event": row["sequence"], "consumer_call": row["call"],
                             "scheduled_call": scheduled, "scheduling_rows_retained": scheduled in calls,
                             "segment_bytes": row["facts"].get("segment_bytes")})
    summary["protocol"].update({
        "contexts": contexts, "retained_event_count": len(events),
        "retained_kind_counts": dict(sorted(Counter(r["kind"] for r in events).items())),
        "retained_sequence_gaps": gaps,
        "missing_context_ids": sorted({r["context"] for r in events} - set(by_context)),
        "integrity_findings": errors,
        "paired_original_calls": paired, "actual_segment_consumer_links": dispatch,
        "original_native_field_write_events": [r for r in events if r["kind"] in
            ("native_timer_armed_after_original_write", "native_move_player_clear_after_original_write")],
        "already_selected_rejections": [r for r in events if r["kind"] == "existing_reject_begin"],
        "actual_exit_handler_events": [r for r in events if r["kind"] == "client_exit_handler_begin"],
        "limits": [
            "Missing events/context metadata can result from finite retention or terminal closure; no absent-call conclusion follows.",
            "A call pair's duration is observer timing, not a native scheduling guarantee or alternate success condition.",
            "The recorded scheduled_call link is original client-side callback association only. No wire packet ID or server-call bijection is invented.",
            "The shared direct-clear marker covers two pinned original sites and does not identify which one executed.",
            "Actual gameplay/strict status and all original files remain unchanged. This reader grants no native acceptance."
        ]})
    return summary


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("result", type=Path)
    parser.add_argument("--source", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    args.output.write_text(json.dumps(inspect(args.result, args.source), indent=2) + "\n")
