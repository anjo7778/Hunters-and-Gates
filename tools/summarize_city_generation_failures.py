"""Summarize retained city-audit evidence without accepting or repairing it.

Exit zero means a diagnostic summary was produced, even when the captured audit
failed. The strict verifier remains the authority for city-audit acceptance.
"""
import argparse
from collections import defaultdict
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
MAX_INPUT_BYTES = 32_000_000
MAX_RECORDS = 4096
BLOCK = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+\Z")
HASH = re.compile(r"[0-9a-f]{64}\Z")
COORDINATE = re.compile(r"-?\d+,-?\d+\Z")
NATIVE_FIELDS = ("native_city", "native_building", "ground_y", "floors", "ruin_level", "explosions")


def _require(condition, message):
    if not condition:
        raise ValueError(message)


def _integer(value, low=0, high=(1 << 63) - 1):
    _require(type(value) is int and low <= value <= high, "Malformed or out-of-bounds diagnostic integer")
    return value


def _boolean(value):
    _require(type(value) is bool, "Diagnostic boolean must be explicit")
    return value


def _string(value, limit=512, nullable=False):
    if value is None and nullable:
        return value
    _require(type(value) is str and 0 < len(value) <= limit, "Malformed or oversized diagnostic string")
    return value


def _position(value, length):
    _require(type(value) is list and len(value) == length, "Malformed diagnostic position")
    for coordinate in value:
        _integer(coordinate, -(1 << 31), (1 << 31) - 1)
    return value


def _errors(value):
    count = _integer(value.get("error_count"))
    errors = value.get("errors")
    _require(type(errors) is list and len(errors) == min(count, 8), "Diagnostic error accounting is inconsistent")
    for error in errors:
        _string(error)
    return {"error_count": count, "errors": errors}


def _block(value):
    _string(value, 256)
    _require(BLOCK.fullmatch(value) is not None, "Malformed diagnostic block or structure registry ID")
    return value


def _manufactured(block):
    return (any(part in block for part in ("glass", "terracotta", "concrete", "bricks"))
            or block.endswith(("_planks", "_bookshelf"))
            or block in ("minecraft:bookshelf", "minecraft:iron_bars", "minecraft:glowstone", "minecraft:sea_lantern"))


def _feature_trace(world, manifest, limit):
    if "feature_write_trace" not in world:
        return {"status": "not_recorded"}
    trace = _object(world["feature_write_trace"], "Feature write trace")
    if not trace:
        return {"status": "not_captured"}
    _require(_integer(trace.get("schema")) == 1, "Unsupported feature write trace schema")
    _require(_integer(trace.get("manifest_size")) == 98 == len(manifest), "Feature trace must use its fixed 98-target manifest")
    scope = _string(trace.get("scope"), 1024)
    _require(_integer(trace.get("sample_limit")) == 512 and _integer(trace.get("transition_limit")) == 256,
             "Feature trace declared bounds changed")
    observed = _integer(trace.get("observed_writes"))
    samples, transitions = trace.get("samples"), trace.get("transitions")
    _require(type(samples) is list and len(samples) == min(observed, 512), "Feature sample accounting is inconsistent")
    _require(_integer(trace.get("omitted_samples")) == observed - len(samples), "Feature sample omission count is inconsistent")
    _require(type(transitions) is list and len(transitions) <= 256, "Feature transition bound exceeded")
    by_transition = {}
    for row in transitions:
        row = _object(row, "Feature transition")
        key = (_string(row.get("feature")), _block(row.get("before")), _block(row.get("after")))
        _require(key[1] != key[2] and _manufactured(key[1]), "Feature transition does not match the recorder's source-block scope")
        _require(key not in by_transition, "Duplicated feature transition")
        by_transition[key] = _integer(row.get("count"), 1)
    omitted = _integer(trace.get("omitted_transition_writes"))
    _require(sum(by_transition.values()) + omitted == observed, "Feature transition counts do not account for observed writes")
    _require(not omitted or len(transitions) == 256, "Feature transition writes omitted before the declared bound")
    sampled_counts = defaultdict(int)
    for index, value in enumerate(samples, 1):
        sample = _object(value, "Feature write sample")
        _require(_integer(sample.get("sequence"), 1) == index, "Feature samples are not the bounded initial recorder sequence")
        _position(sample.get("generating_chunk"), 2)
        target = _position(sample.get("target_chunk"), 2)
        position = _position(sample.get("position"), 3)
        _require(f"{target[0]},{target[1]}" in manifest and position[0] // 16 == target[0] and position[2] // 16 == target[1],
                 "Feature sample target or position escapes the manifest")
        _require(-64 <= position[1] <= 319, "Feature sample is outside the normal Overworld build height")
        key = (_string(sample.get("feature")), _block(sample.get("before")), _block(sample.get("after")))
        _require(key[1] != key[2] and _manufactured(key[1]), "Feature sample does not match the recorder's source-block scope")
        sampled_counts[key] += 1
    _require(all(count <= by_transition[key] for key, count in sampled_counts.items() if key in by_transition),
             "Feature samples exceed their aggregated transition counts")
    _require(sum(count for key, count in sampled_counts.items() if key not in by_transition) <= omitted,
             "Unaggregated feature samples exceed the omitted-write count")
    return {"status": "captured", "scope": scope, "observed_writes": observed,
            "stopped": _boolean(trace.get("stopped")), **_errors(trace),
            "trace_omitted_samples": trace["omitted_samples"], "trace_omitted_transition_writes": omitted,
            "transitions": [{"feature": feature, "before": before, "after": after, "count": count}
                            for (feature, before, after), count in sorted(by_transition.items())],
            "samples": _bounded(samples, limit),
            "provenance_limit": "Manufactured-looking source IDs are observed; original city placement provenance is not inferred. Direct section writes are excluded."}


def _native_fields(value):
    value = _object(value, "Native generation metadata")
    for name in ("native_city", "has_building", "direct_structure_avoidance"):
        _boolean(value.get(name))
    for name in ("outside_chunk", "city_dispatch_before_void_check"):
        if name in value:
            _boolean(value[name])
    for name in ("native_building", "selected_building"):
        _require(name in value, "Native metadata is missing " + name)
        _string(value[name], nullable=True)
    for name in ("city_level", "ground_y", "floors"):
        _integer(value.get(name), -(1 << 31), (1 << 31) - 1)
    _position(value.get("multibuilding_position"), 4)
    return value


def _structure_references(value, center):
    _require(type(value) is list and len(value) == 9, "Native structure references must retain the exact 3x3 region")
    expected = {f"{x},{z}" for x in range(center[0] - 1, center[0] + 2) for z in range(center[1] - 1, center[1] + 2)}
    seen = set()
    for item in value:
        entry = _object(item, "Native structure-reference chunk")
        key = _coordinate(entry)
        _require(key in expected and key not in seen, "Repeated or unexpected native structure-reference chunk")
        seen.add(key)
        structures = entry.get("structures")
        _require(type(structures) is list, "Native structure list is missing")
        if not _boolean(entry.get("available")):
            _require(not structures, "Unavailable chunk claims native structure references")
            continue
        count = _integer(entry.get("structure_type_count"))
        _require(len(structures) == min(count, 32), "Native structure-type accounting is inconsistent")
        truncated, identities = count > 32, set()
        for row in structures:
            row = _object(row, "Native structure")
            identity = _block(row.get("structure"))
            _require(identity not in identities, "Duplicate native structure ID")
            identities.add(identity)
            _boolean(row.get("village"))
            starts = row.get("starts")
            start_count = _integer(row.get("start_count"))
            _require(type(starts) is list and len(starts) == min(start_count, 128), "Native structure-start accounting is inconsistent")
            for position in starts:
                _position(position, 2)
            _require(len({tuple(position) for position in starts}) == len(starts), "Duplicated native structure starts")
            truncated |= start_count > 128
        _require(_boolean(entry.get("truncated")) == truncated, "Native structure truncation flag is inconsistent")
    return value


def _generation_calls(world, manifest, limit):
    if "native_generation_calls" not in world:
        return {"status": "not_recorded"}, {}
    value = _object(world["native_generation_calls"], "Native generation calls")
    if not value:
        return {"status": "not_captured"}, {}
    _require(_integer(value.get("schema")) == 1, "Unsupported native generation-call schema")
    _require(_integer(value.get("manifest_size")) == 98 == len(manifest), "Native generation calls must use their fixed 98-target manifest")
    chunks = _records(value.get("chunks"), "Native generation calls by chunk")
    _require(_integer(value.get("captured_chunks")) == len(chunks) <= 98, "Native generation capture count is inconsistent")
    incomplete = []
    for key, item in chunks.items():
        entry = _object(item, "Native generation call")
        _require(key in manifest and _coordinate(entry) == key, "Native generation call is outside its manifest")
        for name in ("building_info_identity_hash", "provider_identity_hash"):
            _integer(entry.get(name), -(1 << 31), (1 << 31) - 1)
        _string(entry.get("generation_world_class"))
        _require(entry.get("returned_original") is True, "Native generation recorder did not return the original result")
        _require(entry.get("stage") in ("metadata", "structure_references", "complete"), "Unknown native capture stage")
        if "metadata" in entry:
            _native_fields(entry["metadata"])
        if "region_center" in entry:
            _position(entry["region_center"], 2)
            _require(entry["region_center"] == [entry["chunk_x"], entry["chunk_z"]], "Native capture did not retain its own center region")
        if "structure_references" in entry:
            _require("region_center" in entry, "Native structure references lack their original region")
            _structure_references(entry["structure_references"], entry["region_center"])
        if entry["stage"] == "complete":
            _require(all(name in entry for name in ("metadata", "region_center", "structure_references")), "Complete native capture is missing evidence")
        if "error" in entry:
            _string(entry["error"])
        if entry["stage"] != "complete" or entry.get("error"):
            incomplete.append({"chunk": key, "stage": entry["stage"], "error": entry.get("error")})
    return {"status": "captured", "scope": _string(value.get("scope"), 1024), "captured_chunks": len(chunks),
            "duplicates": _integer(value.get("duplicates")), "stopped": _boolean(value.get("stopped")),
            **_errors(value), "incomplete_calls": _bounded(incomplete, limit)}, chunks


def _reference_comparison(value, original):
    value = _object(value, "Retained native reference comparison")
    captured = _boolean(value.get("captured"))
    _integer(value.get("readback_identity_hash"), -(1 << 31), (1 << 31) - 1)
    if not captured:
        _require("same_building_info_reference" not in value, "Uncaptured native reference claims identity evidence")
        return {"captured": False, "identity": "not_recorded"}
    same = _boolean(value.get("same_building_info_reference"))
    generation = _native_fields(value.get("generation_metadata"))
    retained = _native_fields(value.get("retained_original_metadata"))
    _require(original is not None and original.get("metadata") == generation, "Readback generation metadata does not match its original captured call")
    unchanged = _boolean(value.get("original_metadata_unchanged"))
    _require(unchanged == (generation == retained), "Retained original metadata-change flag contradicts the fields")
    result = {"captured": True, "identity": "same" if same else "different",
              "original_metadata_unchanged": unchanged, "generation_metadata": generation,
              "retained_original_metadata": retained}
    if "readback_metadata" in value:
        current = _native_fields(value["readback_metadata"])
        equal = _boolean(value.get("generation_metadata_equal"))
        _require(equal == (generation == current), "Generation/readback equality flag contradicts the fields")
        result.update(generation_metadata_equal=equal, readback_metadata=current)
    else:
        _require("generation_metadata_equal" not in value, "Native readback equality lacks the compared fields")
        result["readback_class"] = _string(value.get("readback_class"))
    return result


def _object(value, name):
    if type(value) is not dict:
        raise ValueError(name + " must be an object")
    return value


def _records(value, name):
    result = _object(value, name)
    if len(result) > MAX_RECORDS:
        raise ValueError(name + " exceeds the diagnostic record bound")
    return result


def _text(value, limit=4096):
    if value is None:
        return None
    if type(value) is not str:
        raise ValueError("Expected a string or null in report identity/error fields")
    if len(value) > limit:
        return value[:limit] + " [truncated]"
    return value


def _bounded(values, limit):
    values = list(values)
    return {"count": len(values), "items": values[:limit], "omitted": max(0, len(values) - limit)}


def _coordinate(item):
    if type(item) is not dict or type(item.get("chunk_x")) is not int or type(item.get("chunk_z")) is not int:
        raise ValueError("Malformed chunk coordinates")
    return f"{item['chunk_x']},{item['chunk_z']}"


def _chunks(world):
    chunks = _records(world.get("chunks", {}), "Chunk snapshots")
    for key, value in chunks.items():
        if type(key) is not str or len(key) > 64 or not COORDINATE.fullmatch(key):
            raise ValueError("Malformed chunk coordinate key")
        if _coordinate(value) != key:
            raise ValueError("Chunk snapshot coordinates disagree with its key: " + key)
    return chunks


def _counts(value, name):
    result = _records(value, name)
    if not result:
        raise ValueError(name + " must contain captured block counts")
    for block, count in result.items():
        if (type(block) is not str or len(block) > 256 or BLOCK.fullmatch(block) is None
                or type(count) is not int or count <= 0 or count > 100_000_000):
            raise ValueError("Malformed block/count in " + name)
    return result


def _readback_summary(world, manifest, limit):
    calls_summary, calls = _generation_calls(world, manifest, limit)
    readbacks = _records(world.get("metadata_readback", {}), "Native metadata readbacks")
    observations = _object(world.get("native_observations", {}), "Native observations")
    events = observations.get("events", [])
    if type(events) is not list or len(events) > MAX_RECORDS:
        raise ValueError("Malformed or unbounded native event list")
    event_kinds = {}
    for event in events:
        key = _coordinate(event)
        event_kinds.setdefault(key, []).append(event.get("kind"))
    mismatches, incomplete, reference_changes = [], [], []
    identities = {"same": 0, "different": 0, "not_recorded": 0}
    comparable = 0
    for key, value in sorted(readbacks.items()):
        entry = _object(value, "Native readback")
        if _coordinate(entry) != key:
            raise ValueError("Native readback coordinates disagree with its key: " + key)
        kind = entry.get("recorded_event_kind")
        if kind is None and len(event_kinds.get(key, [])) == 1:
            kind = event_kinds[key][0]
        native_city = entry.get("native_city")
        reference = (_reference_comparison(entry["generation_call"], calls.get(key))
                     if "generation_call" in entry else {"captured": False, "identity": "not_recorded"})
        identities[reference["identity"]] += 1
        if reference["captured"] and (reference["identity"] == "different"
                                       or not reference["original_metadata_unchanged"]
                                       or reference.get("generation_metadata_equal") is False):
            reference_changes.append({"chunk": key, **reference})
        if kind in ("city", "outside") and type(native_city) is bool:
            comparable += 1
            if (kind == "city") != native_city:
                mismatches.append({"chunk": key, "event_kind": kind, "readback_native_city": native_city,
                                   "readback_building": entry.get("native_building"),
                                   "read_index": entry.get("read_index"), "stage": entry.get("stage"),
                                   "generation_object_identity": reference["identity"],
                                   "retained_reference_comparison": reference,
                                   "actual_level_before_read": entry.get("before_read_is_actual_level"),
                                   "actual_level_after_metadata": entry.get("after_metadata_is_actual_level")})
        if entry.get("stage") != "complete" or entry.get("error"):
            incomplete.append({"chunk": key, "stage": entry.get("stage"), "error": _text(entry.get("error"))})
    return {"captured_generation_events": len(events), "captured_readbacks": len(readbacks),
            "event_kind_comparable_readbacks": comparable,
            "event_kind_mismatches": _bounded(mismatches, limit),
            "incomplete_readbacks": _bounded(incomplete, limit),
            "generation_calls": calls_summary,
            "generation_reference_identity_counts": identities,
            "generation_reference_or_metadata_changes": _bounded(reference_changes, limit),
            "identity_scope": "Provider/information reacquisition is not generation BuildingInfo object identity."}


def _world_summary(world, limit):
    manifest = world.get("manifest", [])
    if type(manifest) is not list or len(manifest) > MAX_RECORDS:
        raise ValueError("Malformed or unbounded manifest")
    keys = [_coordinate(item) for item in manifest]
    if len(set(keys)) != len(keys):
        raise ValueError("Duplicate manifest coordinates")
    chunks = _chunks(world)
    missing = sorted(set(keys) - set(chunks))
    unexpected = sorted(set(chunks) - set(keys))
    complete = (bool(keys) and not missing and not unexpected and world.get("scans_complete") is True
                and world.get("scanned_chunks") == len(keys))
    return {"label": world["label"], "seed": world.get("seed"), "actual_level_seed": world.get("actual_level_seed"),
            "explicit_full_requests": world.get("explicit_full_requests"),
            "reported_scanned_chunks": world.get("scanned_chunks"), "captured_chunks": len(chunks),
            "manifest_chunks": len(keys), "reported_scans_complete": world.get("scans_complete"),
            "snapshot_manifest_complete": complete,
            "completion": "complete" if complete else "partial" if chunks else "not_scanned",
            "missing_snapshots": _bounded(missing, limit), "unexpected_snapshots": _bounded(unexpected, limit),
            "native_metadata": _readback_summary(world, set(keys), limit),
            "feature_write_trace": _feature_trace(world, set(keys), limit)}


def _count_comparison(first, second, shared, field, bounds, limit):
    changed, unavailable, incompatible, details = [], [], [], []
    aggregate = defaultdict(lambda: {"changed_chunks": 0, "net_reverse_minus_forward": 0,
                                     "sum_absolute_chunk_delta": 0})
    compared = 0
    for key in shared:
        a, b = first[key], second[key]
        if field not in a or field not in b or any(name not in a or name not in b for name in bounds):
            unavailable.append(key)
            continue
        if any(a[name] != b[name] for name in bounds):
            incompatible.append(key)
            continue
        ac, bc = _counts(a[field], field), _counts(b[field], field)
        compared += 1
        delta = {block: bc.get(block, 0) - ac.get(block, 0) for block in sorted(set(ac) | set(bc))
                 if bc.get(block, 0) != ac.get(block, 0)}
        if not delta:
            continue
        changed.append(key)
        for block, count in delta.items():
            row = aggregate[block]
            row["changed_chunks"] += 1
            row["net_reverse_minus_forward"] += count
            row["sum_absolute_chunk_delta"] += abs(count)
        if len(details) < limit:
            changes = [{"block": block, "reverse_minus_forward": count} for block, count in delta.items()]
            details.append({"chunk": key, "block_count_deltas": _bounded(changes, limit)})
    totals = [{"block": block, **data} for block, data in sorted(aggregate.items())]
    return {"compared_chunks": compared, "observed_counts_equal": not changed if compared else None,
            "different_chunks": _bounded(changed, limit), "unavailable_chunks": _bounded(unavailable, limit),
            "incompatible_height_ranges": _bounded(incompatible, limit),
            "block_differences": _bounded(totals, max(128, limit)),
            "chunk_details": {"count": len(changed), "items": details, "omitted": max(0, len(changed) - len(details))}}


def _compare(worlds, summaries, limit):
    if set(worlds) != {"forward", "reverse"}:
        return {"status": "unavailable_missing_world", "complete_manifest_comparison": False,
                "matched_captured_chunks": 0, "missing_worlds": sorted({"forward", "reverse"} - set(worlds))}
    first, second = _chunks(worlds["forward"]), _chunks(worlds["reverse"])
    shared = sorted(set(first) & set(second))
    complete = (all(summary["snapshot_manifest_complete"] for summary in summaries)
                and set(first) == set(second) and bool(shared))
    hashes, unavailable, inconsistent, native = [], [], [], []
    comparable = 0
    for key in shared:
        a, b = first[key], second[key]
        ah, bh = a.get("sha256"), b.get("sha256")
        valid = (type(ah) is str and HASH.fullmatch(ah) is not None and type(bh) is str and HASH.fullmatch(bh) is not None)
        if not valid or any(name not in a or name not in b or a[name] != b[name] for name in ("min_y", "max_y", "hash_scope")):
            unavailable.append(key)
        else:
            comparable += 1
            if ah != bh:
                hashes.append(key)
            elif "block_counts" in a and "block_counts" in b and a["block_counts"] != b["block_counts"]:
                inconsistent.append(key)
        differing = [name for name in NATIVE_FIELDS if name in a and name in b and a[name] != b[name]]
        if differing:
            native.append({"chunk": key, "differing_fields": differing})
    return {"status": "complete_snapshot_comparison" if complete else "partial_snapshot_comparison",
            "complete_manifest_comparison": complete, "matched_captured_chunks": len(shared),
            "forward_only_captured_chunks": _bounded(sorted(set(first) - set(second)), limit),
            "reverse_only_captured_chunks": _bounded(sorted(set(second) - set(first)), limit),
            "hashes": {"compared_chunks": comparable, "observed_hashes_equal": not hashes if comparable else None,
                       "different_chunks": _bounded(hashes, limit), "unavailable_or_incompatible_chunks": _bounded(unavailable, limit),
                       "identical_hashes_with_different_counts": _bounded(inconsistent, limit)},
            "full_height_counts": _count_comparison(first, second, shared, "block_counts", ("min_y", "max_y"), limit),
            "above_ground_counts": _count_comparison(first, second, shared, "above_ground_block_counts",
                                                      ("above_ground_min_y", "above_ground_max_y"), limit),
            "native_snapshot_differences": _bounded(native, limit)}


def summarize(report, max_details=16):
    if type(max_details) is not int or not 1 <= max_details <= 128:
        raise ValueError("max_details must be an integer from 1 to 128")
    report = _object(report, "City audit report")
    if type(report.get("schema")) is not int or report["schema"] != 1:
        raise ValueError("Unsupported city audit report schema")
    rows = report.get("worlds", [])
    if type(rows) is not list or len(rows) > 2:
        raise ValueError("Expected at most the two independent audit worlds")
    worlds = {}
    for value in rows:
        world = _object(value, "Audit world")
        label = world.get("label")
        if label not in ("forward", "reverse") or label in worlds:
            raise ValueError("Unexpected or duplicated audit-world label")
        worlds[label] = world
    summaries = [_world_summary(worlds[label], max_details) for label in ("forward", "reverse") if label in worlds]
    seed_issues = []
    for label, world in worlds.items():
        for field in ("seed", "actual_level_seed"):
            if field in world and world[field] != report.get("seed"):
                seed_issues.append({"world": label, "field": field, "value": world[field], "report_seed": report.get("seed")})
    comparison = (_compare(worlds, summaries, max_details) if not seed_issues else
                  {"status": "unavailable_inconsistent_seed", "complete_manifest_comparison": False, "matched_captured_chunks": 0})
    return {"schema": 1, "status": "diagnostic_summary", "city_audit_acceptance": False,
            "scope": "Summarizes captured evidence, including failures and partial worlds; does not validate or accept the city audit.",
            "source_commit": _text(report.get("source_commit"), 128), "seed": report.get("seed"),
            "report_status": _text(report.get("status"), 128), "recorded_at": _text(report.get("recorded_at"), 128),
            "current_step": _text(report.get("current_step")), "error": _text(report.get("error")),
            "reported_explicit_full_requests": report.get("explicit_full_requests"),
            "missing_worlds": sorted({"forward", "reverse"} - set(worlds)), "worlds": summaries,
            "seed_identity_issues": seed_issues, "comparison": comparison}


def _unique_object(pairs):
    value = {}
    for key, item in pairs:
        if key in value:
            raise ValueError("Duplicate JSON object key: " + key)
        value[key] = item
    return value


def _invalid_constant(value):
    raise ValueError("Nonfinite JSON number: " + value)


def read_report(path):
    with Path(path).open("rb") as stream:
        raw = stream.read(MAX_INPUT_BYTES + 1)
    if len(raw) > MAX_INPUT_BYTES:
        raise ValueError("Audit report exceeds the input size bound")
    return json.loads(raw.decode("utf-8"), object_pairs_hook=_unique_object, parse_constant=_invalid_constant)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("evidence", nargs="?", type=Path,
                        default=ROOT / "addon/build/city-audit-world/city-audit-evidence/result.json")
    parser.add_argument("--output", type=Path)
    parser.add_argument("--max-details", type=int, default=16, help="Maximum individual examples per group (1–128)")
    args = parser.parse_args(argv)
    try:
        if args.output is not None and args.output.resolve() == args.evidence.resolve():
            raise ValueError("The diagnostic output must not overwrite the source evidence")
        result = summarize(read_report(args.evidence), args.max_details)
        encoded = json.dumps(result, indent=2, sort_keys=True, allow_nan=False) + "\n"
        if args.output is None:
            print(encoded, end="")
        else:
            args.output.parent.mkdir(parents=True, exist_ok=True)
            args.output.write_text(encoded, encoding="utf-8")
        return 0
    except (OSError, ValueError, TypeError, KeyError) as error:
        print(json.dumps({"schema": 1, "status": "invalid_diagnostic_input", "city_audit_acceptance": False,
                          "error": str(error)}, sort_keys=True), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
