#!/usr/bin/env python3
"""Parse immutable hosted road logs; never invoke a game, Git, or native method.

All matching original lines survive in JSONL, including malformed observations.
Derived findings describe recorded gates, not a root cause or game acceptance.
"""
from __future__ import annotations

import argparse
import base64
from collections import Counter
from datetime import datetime, timezone
import hashlib
import json
import math
from pathlib import Path
import re
import sys

MAX_INPUT = 128 * 1024 * 1024
MAX_LINE = 1024 * 1024
MAX_ROWS = 4096
FULL_KEY = "minecraft:full"
TICKING = re.compile(r"Native road ticking ([A-Za-z0-9_.-]+): observation=(.*)")
ROAD = re.compile(r"Native road journey ([A-Za-z0-9_.-]+): tick=(\d+) travelled=([^ ]+) diagnostics=(.*)")
UTC = re.compile(r"^(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:\.\d{1,9})?Z)")
STATES = {"absent", "cancelled", "exceptional", "pending", "completed_null", "success", "unloaded_or_error"}
GATES = ["same_body_as_boarded", "same_as_loaded_uuid_lookup", "same_level_as_player",
         "player_parent_is_body", "tick_list_contains_id", "tick_list_has_exact_body",
         "tick_list_iteration_in_progress", "iterated_list_has_exact_body",
         "body_cached_section_matches_position", "body_cached_section_visibility",
         "position_entity_ticking", "entities_loaded", "distance_entity_ticking_range",
         "tick_rate_runs_normally", "tick_rate_frozen", "tick_rate",
         "player_current_section", "player_cached_section", "player_tracking_center",
         "player_tracking_view_contains_vehicle", "player_tracking_view_distance",
         "player_awaiting_teleport_ack", "player_spectator", "player_tick_list_has_exact_body"]


def digest(path):
    result = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            result.update(chunk)
    return result.hexdigest()


def unique_pairs(pairs):
    value = {}
    for key, item in pairs:
        if key in value:
            raise ValueError("duplicate JSON key: " + key)
        value[key] = item
    return value


def reject_constant(value):
    raise ValueError("non-finite JSON constant: " + value)


def stamp_ns(value):
    if not isinstance(value, str):
        return None
    match = re.fullmatch(r"(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d)(?:\.(\d{1,9}))?Z", value)
    if not match:
        return None
    seconds = int(datetime.fromisoformat(match[1]).replace(tzinfo=timezone.utc).timestamp())
    return seconds * 10**9 + int((match[2] or "").ljust(9, "0"))


def exact_int(value):
    return type(value) is int


def vector(value, size):
    return isinstance(value, list) and len(value) == size and all(
        type(item) in (int, float) and math.isfinite(item) for item in value)


def derive(observation):
    flags = []
    if not isinstance(observation, dict):
        return {"flags": ["observation_not_object"], "identity_verified": False}
    if observation.get("schema") != 1:
        flags.append("unexpected_schema")
    if "observation_error" in observation:
        flags.append("observation_error")
    for name in ["passengers_truncated", "parent_chain_truncated"]:
        if observation.get(name) is True:
            flags.append(name)
    for name, bound in [("passengers", 8), ("parent_chain", 4)]:
        value = observation.get(name)
        if isinstance(value, list) and len(value) > bound:
            flags.append(name + "_exceeds_helper_bound")
    body = observation.get("body")
    if not isinstance(body, dict):
        body = {}
        flags.append("body_missing_or_malformed")
    identity_names = ["same_body_as_boarded", "same_as_loaded_uuid_lookup",
                      "same_level_as_player", "player_parent_is_body"]
    identity = all(observation.get(name) is True for name in identity_names)
    for name in identity_names:
        if observation.get(name) is False:
            flags.append(name + "_false")
        elif observation.get(name) is not True:
            flags.append(name + "_unknown")
    for name in ["tick_list_has_exact_body", "distance_entity_ticking_range",
                 "position_entity_ticking", "body_cached_section_matches_position"]:
        if observation.get(name) is False:
            flags.append(name + "_false")
    if body.get("removed") is True:
        flags.append("body_removed")
    if body.get("added_to_level") is False:
        flags.append("body_not_added_to_level")
    if observation.get("player_awaiting_teleport_ack") is True:
        flags.append("player_awaiting_teleport_ack")
    current, cached = observation.get("player_current_section"), observation.get("player_cached_section")
    if vector(current, 3) and vector(cached, 3) and current != cached:
        flags.append("player_current_and_cached_sections_differ")
        if [current[0], current[2]] != [cached[0], cached[2]]:
            flags.append("player_current_and_cached_chunks_differ")
    if observation.get("parent_chain"):
        flags.append("body_parent_chain_nonempty")
    holders = observation.get("existing_chunk_holders")
    if not isinstance(holders, list):
        holders = []
        flags.append("holder_rows_missing_or_malformed")
    if len(holders) != 25:
        flags.append("holder_row_count_not_25")
    if len(holders) > 25:
        return {"flags": flags + ["unexpected_holder_bound"], "identity_verified": identity}
    slots = []
    for holder in holders:
        if not isinstance(holder, dict):
            flags.append("holder_row_malformed")
            continue
        generation = holder.get("generation_futures", {})
        if not isinstance(generation, dict):
            generation = {}
            flags.append("generation_map_malformed")
        if holder.get("generation_states_truncated") is True:
            flags.append("generation_states_truncated")
        slot = {name: holder.get(name) for name in ["chunk", "body_chunk", "holder_present",
                "holder_identity_hash", "ticket_level", "old_ticket_level", "queue_level",
                "ticket_requested_full_status", "full_future", "block_ticking_future", "entity_ticking_future"]}
        slot["generation_full"] = generation.get(FULL_KEY, "not_recorded")
        if "full" in generation:
            flags.append("unexpected_bare_full_generation_key")
        for name in ["full_future", "block_ticking_future", "entity_ticking_future", "generation_full"]:
            if slot[name] not in STATES | {None, "not_recorded"}:
                flags.append("unknown_future_state")
        slots.append(slot)
    centers = [slot for slot in slots if slot.get("body_chunk") is True]
    center = centers[0] if len(centers) == 1 else None
    if len(centers) != 1:
        flags.append("center_holder_row_not_unique")
    if center and center.get("chunk") != body.get("chunk"):
        flags.append("center_holder_disagrees_with_body_chunk")
    coordinates = [tuple(s["chunk"]) for s in slots if vector(s.get("chunk"), 2)]
    expected = set()
    if vector(body.get("chunk"), 2):
        x, z = body["chunk"]
        expected = {(x + dx, z + dz) for dx in range(-2, 3) for dz in range(-2, 3)}
    footprint = len(coordinates) == 25 and len(set(coordinates)) == 25 and set(coordinates) == expected
    if not footprint:
        flags.append("radius_two_footprint_not_verified")
    counters = {key: dict(Counter(str(s[key]) for s in slots)) for key in [
        "generation_full", "full_future", "block_ticking_future", "entity_ticking_future"]}
    present = sum(s.get("holder_present") is True for s in slots)
    return {"flags": sorted(set(flags)), "identity_verified": identity,
            "gates": {key: observation[key] for key in GATES if key in observation},
            "body": body, "world_tick": observation.get("world_tick"),
            "embedded_utc": observation.get("recorded_at"), "center": center,
            "visible_holder_count": present, "radius_two_footprint_verified": footprint,
            "future_state_counts": counters,
            "all_25_visible_generation_full_success": footprint and present == 25 and counters["generation_full"].get("success") == 25,
            "all_25_visible_accessible_full_success": footprint and present == 25 and counters["full_future"].get("success") == 25,
            "generation_full_pending_slots": [s["chunk"] for s in slots if s["generation_full"] == "pending"],
            "accessible_full_pending_slots": [s["chunk"] for s in slots if s["full_future"] == "pending"],
            "slots": slots}


def stable_key(row, mode):
    value = row.get("derived", {})
    body = value.get("body", {})
    if not value.get("identity_verified") or any(flag in value.get("flags", []) for flag in [
            "observation_error", "unexpected_schema", "utf8_decode_replacement"]):
        return None
    if not exact_int(value.get("world_tick")) or not exact_int(body.get("tick_count")) or not vector(body.get("position"), 3):
        return None
    prefix = (row["journey"], body.get("uuid"), body.get("id"), body.get("type"))
    return prefix + ((body["tick_count"],) if mode == "counter" else tuple(body["position"]))


def plateau_summary(rows, mode):
    first, last = rows[0], rows[-1]
    a, b = first["derived"], last["derived"]
    summaries = {}
    for name in GATES:
        summaries[name] = dict(Counter(json.dumps(r["derived"].get("gates", {}).get(name, "not_recorded"), sort_keys=True) for r in rows))
    own = {}
    for name in ["ticket_requested_full_status", "generation_full", "full_future", "block_ticking_future", "entity_ticking_future"]:
        own[name] = dict(Counter(str((r["derived"].get("center") or {}).get(name, "not_recorded")) for r in rows))
    output = {"journey": first["journey"], "mode": mode, "sample_count": len(rows),
              "row_indices": [r["row_index"] for r in rows], "source_line_numbers": [r["line_number"] for r in rows],
              "first_world_tick": a["world_tick"], "last_world_tick": b["world_tick"],
              "world_tick_span": b["world_tick"] - a["world_tick"],
              "first_body_tick": a["body"]["tick_count"], "last_body_tick": b["body"]["tick_count"],
              "body_tick_span": b["body"]["tick_count"] - a["body"]["tick_count"],
              "first_position": a["body"]["position"], "last_position": b["body"]["position"],
              "position_unchanged": all(r["derived"]["body"]["position"] == a["body"]["position"] for r in rows),
              "observed_gate_variants": summaries, "observed_center_future_variants": own,
              "flags": sorted({f for r in rows for f in r["derived"].get("flags", [])}),
              "generation_full_pending_seen": any(r["derived"].get("generation_full_pending_slots") for r in rows),
              "accessible_full_pending_seen": any(r["derived"].get("accessible_full_pending_slots") for r in rows)}
    for label, getter in [("embedded", lambda r: r["derived"].get("embedded_utc")), ("outer", lambda r: r.get("outer_utc"))]:
        start, end = getter(first), getter(last)
        start_ns, end_ns = stamp_ns(start), stamp_ns(end)
        output[label + "_utc_first"] = start
        output[label + "_utc_last"] = end
        output[label + "_wall_span_ns"] = None if start_ns is None or end_ns is None else end_ns - start_ns
    return output


def plateaus(rows, mode):
    active, result = {}, []
    for row in rows:
        name = row["journey"]
        group = active.get(name, [])
        key = stable_key(row, mode)
        if group and (key is None or stable_key(group[-1], mode) != key or
                      row["derived"]["world_tick"] <= group[-1]["derived"]["world_tick"]):
            if len(group) > 1:
                result.append(plateau_summary(group, mode))
            group = []
        active[name] = group + [row] if key is not None else []
    for group in active.values():
        if len(group) > 1:
            result.append(plateau_summary(group, mode))
    return sorted(result, key=lambda p: p["world_tick_span"], reverse=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--log", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--expected-source", required=True)
    parser.add_argument("--run-id", type=int, required=True)
    parser.add_argument("--job-id", type=int, required=True)
    args = parser.parse_args()
    if not re.fullmatch("[0-9a-f]{40}", args.expected_source):
        parser.error("expected-source must be an exact commit SHA; it is provenance, not a claim derived from the log")
    original = args.log.resolve(strict=True)
    before = original.stat()
    if not original.is_file() or before.st_size > MAX_INPUT:
        parser.error("original log is not a bounded regular file")
    args.out.mkdir(parents=True, exist_ok=False)
    source_hash = digest(original)
    receipt = {"schema": 1, "status": "started", "source_log": str(original),
               "source_log_sha256": source_hash, "source_log_bytes": before.st_size,
               "expected_source_commit": args.expected_source, "run_id": args.run_id, "job_id": args.job_id,
               "parser_sha256": digest(Path(__file__)), "input_max_bytes": MAX_INPUT,
               "line_max_bytes": MAX_LINE, "each_marker_max_rows": MAX_ROWS,
               "scope": "Derived read-only log analysis, not game acceptance or root-cause proof",
               "full_generation_key": FULL_KEY,
               "limitations": ["Only logged points; no interpolation", "Future reads are non-atomic",
                               "Visible holder identity with updating dependency holders is unproved",
                               "No client own-chunk, camera or individual movement-packet observations",
                               "Expected source must be authenticated separately from original source receipts"]}
    rows, road_rows, flags = [], [], Counter()
    stream_hash = hashlib.sha256()
    try:
        with original.open("rb") as stream, (args.out / "original-ticking-rows.jsonl").open("w") as tick_out, (args.out / "original-road-rows.jsonl").open("w") as road_out:
            line_number, offset = 0, 0
            while True:
                raw = stream.readline(MAX_LINE + 1)
                if not raw:
                    break
                line_number += 1
                if len(raw) > MAX_LINE:
                    raise ValueError("input line exceeds declared bound at line " + str(line_number))
                stream_hash.update(raw)
                text = raw.decode("utf-8", errors="replace")
                outer = UTC.match(text)
                common = {"source_log_sha256": source_hash, "line_number": line_number, "byte_offset": offset,
                          "line_bytes": len(raw), "original_line_sha256": hashlib.sha256(raw).hexdigest(),
                          "outer_utc": outer[1] if outer else None, "original_line": text}
                offset += len(raw)
                if offset > MAX_INPUT:
                    raise ValueError("input grew beyond declared bound")
                if text.encode("utf-8") != raw:
                    common["original_line_base64"] = base64.b64encode(raw).decode("ascii")
                    common["utf8_decode_replacement"] = True
                match = TICKING.search(text)
                if match:
                    if len(rows) >= MAX_ROWS:
                        raise ValueError("ticking row bound exceeded; no rows silently discarded")
                    row = {**common, "row_index": len(rows), "journey": match[1], "original_json_text": match[2]}
                    try:
                        row["observation"] = json.loads(match[2], object_pairs_hook=unique_pairs, parse_constant=reject_constant)
                        row["derived"] = derive(row["observation"])
                    except (ValueError, TypeError, KeyError, RecursionError) as error:
                        row["parse_or_analysis_error"] = str(error)[:2048]
                        row["derived"] = {"flags": ["parse_or_analysis_error"], "identity_verified": False}
                    if common.get("utf8_decode_replacement"):
                        row["derived"]["flags"].append("utf8_decode_replacement")
                    flags.update(row["derived"].get("flags", []))
                    tick_out.write(json.dumps(row, ensure_ascii=False, allow_nan=False) + "\n")
                    rows.append({key: row[key] for key in ["row_index", "line_number", "outer_utc", "journey", "derived"]})
                match = ROAD.search(text)
                if match:
                    if len(road_rows) >= MAX_ROWS:
                        raise ValueError("road row bound exceeded; no rows silently discarded")
                    row = {**common, "row_index": len(road_rows), "journey": match[1], "world_tick": int(match[2]),
                           "travelled_original_text": match[3], "original_diagnostics": match[4]}
                    road_out.write(json.dumps(row, ensure_ascii=False, allow_nan=False) + "\n")
                    road_rows.append({key: row[key] for key in ["row_index", "line_number", "journey", "world_tick"]})
        after = original.stat()
        receipt["input_hash_after_stream"] = stream_hash.hexdigest()
        receipt["input_metadata_unchanged"] = (before.st_dev, before.st_ino, before.st_size, before.st_mtime_ns) == (after.st_dev, after.st_ino, after.st_size, after.st_mtime_ns)
        if stream_hash.hexdigest() != source_hash or not receipt["input_metadata_unchanged"]:
            raise ValueError("original log changed during parsing")
        ticks = Counter((r["journey"], r["derived"].get("world_tick")) for r in rows)
        roads = Counter((r["journey"], r["world_tick"]) for r in road_rows)
        previous, transitions, nonincreasing = {}, [], []
        for row in rows:
            old = previous.get(row["journey"])
            if old:
                old_body, body = old["derived"].get("body", {}), row["derived"].get("body", {})
                changed = {key: [old_body.get(key), body.get(key)] for key in ["uuid", "id", "type", "identity_hash"]
                           if old_body.get(key) != body.get(key)}
                if changed:
                    transitions.append({"journey": row["journey"], "previous_row": old["row_index"],
                                        "current_row": row["row_index"], "changed_fields": changed,
                                        "scope": "Observed fields only; identity hash is not an object-reference proof"})
                a, b = old["derived"].get("world_tick"), row["derived"].get("world_tick")
                if exact_int(a) and exact_int(b) and b <= a:
                    nonincreasing.append({"journey": row["journey"], "previous_row": old["row_index"],
                                          "current_row": row["row_index"], "ticks": [a, b]})
            previous[row["journey"]] = row
        summary = {"schema": 1, "source_log_sha256": source_hash, "ticking_rows": len(rows), "road_rows": len(road_rows),
                   "flags": dict(flags), "absence_of_ticking_rows": not rows,
                   "journeys": dict(Counter(r["journey"] for r in rows)),
                   "duplicate_ticking_keys": [{"journey": k[0], "world_tick": k[1], "count": v} for k, v in ticks.items() if v > 1],
                   "observed_identity_field_transitions": transitions,
                   "nonincreasing_world_tick_pairs": nonincreasing,
                   "unpaired_original_road_rows": [r for r in road_rows if (r["journey"], r["world_tick"]) not in ticks],
                   "unpaired_ticking_rows": [{"row_index": r["row_index"], "line_number": r["line_number"]} for r in rows if (r["journey"], r["derived"].get("world_tick")) not in roads],
                   "counter_plateaus": plateaus(rows, "counter"), "position_plateaus": plateaus(rows, "position"),
                   "interpretation": "Recorded gate combinations only. generation_full and full_future are distinct. No client/packet state or cause inferred."}
        (args.out / "derived-ticking-rows.json").write_text(json.dumps(rows, indent=2, allow_nan=False) + "\n")
        (args.out / "plateau-summary.json").write_text(json.dumps(summary, indent=2, allow_nan=False) + "\n")
        receipt["status"] = "complete_input_parsed"
        receipt["ticking_rows"], receipt["road_rows"] = len(rows), len(road_rows)
        receipt["flags"] = dict(flags)
    except Exception as error:
        receipt["status"] = "failed_partial_outputs_retained"
        receipt["error"] = repr(error)
        raise
    finally:
        receipt["outputs"] = {p.name: {"bytes": p.stat().st_size, "sha256": digest(p)} for p in sorted(args.out.iterdir()) if p.is_file() and p.name != "parser-receipt.json"}
        (args.out / "parser-receipt.json").write_text(json.dumps(receipt, indent=2) + "\n")
    print(json.dumps({"status": receipt["status"], "ticking_rows": len(rows), "road_rows": len(road_rows), "flags": dict(flags), "output": str(args.out)}))


if __name__ == "__main__":
    main()
