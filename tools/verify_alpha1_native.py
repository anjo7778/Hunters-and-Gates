"""Verify original Alpha 1 native component outputs; never grant release acceptance."""
from __future__ import annotations

import argparse
from collections import Counter
from datetime import datetime
import hashlib
import json
from pathlib import Path
import re
import uuid
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
INVENTORY = ROOT / "addon/src/alpha1Test/resources/alpha1-native-inventory.json"
PROFILE = "alpha1-awakening-v1"
PREPARATION_DEADLINE_MS = 180_000
PREPARATION_FIELDS = frozenset({
    "columns", "requested", "ready", "pending", "real_ticks", "elapsed_ms", "retained_tickets",
    "runner_started", "arena_columns", "citylife_support_columns", "deadline_ms", "deadline_scope",
    "requests_per_tick_limit", "pending_limit", "stage", "groups",
})
# Independent receipt contract for the original nine-facility geometry. The
# runner itself derives these columns from the actual fixture owner.
CITY_LIFE_FOOTPRINTS = (
    (18538, 18539, 18539), (18542, 18544, 18540), (18547, 18548, 18539),
    (18551, 18552, 18539), (18554, 18554, 18538), (18557, 18558, 18540),
    (18561, 18562, 18539), (18564, 18565, 18539), (18567, 18568, 18539),
)
CITY_LIFE_SUPPORT_COLUMNS = frozenset(
    (x, z) for left, right, far in CITY_LIFE_FOOTPRINTS
    for x in range(left, right + 1) for z in range(18538, far + 1)
) | frozenset((x, 18537) for x in (18538, 18543, 18547, 18551, 18554, 18557, 18561, 18564, 18567))


def require(condition: bool, reason: str) -> None:
    if not condition:
        raise ValueError(reason)


def document(path: Path) -> dict:
    require(path.is_file() and not path.is_symlink(), f"Missing original evidence: {path}")
    require(path.stat().st_size <= 8 * 1024 * 1024, f"Oversized evidence: {path}")
    value = json.loads(path.read_text(encoding="utf-8"))
    require(isinstance(value, dict), f"Expected one evidence object: {path}")
    return value


def digest(path: Path) -> dict:
    raw = path.read_bytes()
    return {"file": path.name, "size": len(raw), "sha256": hashlib.sha256(raw).hexdigest()}


def preparation(summary: dict) -> dict:
    observed = summary.get("preparation")
    require(isinstance(observed, dict) and set(observed) == PREPARATION_FIELDS,
            "Complete original terrain preparation and both exact stage bounds are required")
    fixed = {"columns": 65, "requested": 65, "ready": 65, "pending": 0, "retained_tickets": 0,
             "arena_columns": 16, "citylife_support_columns": 49, "deadline_ms": PREPARATION_DEADLINE_MS,
             "requests_per_tick_limit": 2, "pending_limit": 4}
    for key, expected in fixed.items():
        require(type(observed[key]) is int and observed[key] == expected,
                "Native preparation must retain its completed original bound: " + key)
    require(observed["runner_started"] is True
            and observed["stage"] == "complete"
            and observed["deadline_scope"] == "each_preparation_stage_before_first_case",
            "Native cases must follow both completed preparation stages within their original bounds")
    elapsed, ticks = observed["elapsed_ms"], observed["real_ticks"]
    require(type(elapsed) is int and 0 < elapsed < 2 * PREPARATION_DEADLINE_MS,
            "Original preparation must finish within the combined two three-minute bounds")
    groups = observed["groups"]
    require(isinstance(groups, list) and len(groups) == 2,
            "Both original preparation stages must be recorded once")
    for group, (name, columns) in zip(groups, (("arena", 16), ("original_city_life", 49))):
        require(isinstance(group, dict)
                and set(group) == {"name", "columns", "deadline_seconds", "elapsed_ms"}
                and group["name"] == name
                and type(group["columns"]) is int and group["columns"] == columns
                and type(group["deadline_seconds"]) is int and group["deadline_seconds"] == 180,
                "Original preparation stage identity or three-minute bound changed: " + name)
        require(type(group["elapsed_ms"]) is int and 0 < group["elapsed_ms"] < PREPARATION_DEADLINE_MS,
                "Each original preparation stage must finish strictly within three minutes: " + name)
    require(sum(group["elapsed_ms"] for group in groups) <= elapsed,
            "Original stage durations cannot exceed the observed total preparation time")
    # Sixteen arena requests need eight ticks and one later observation tick.
    # The second stage needs 25 request ticks plus its final observation tick.
    require(type(ticks) is int and 35 <= ticks <= 2_147_483_647,
            "Original preparation lacks enough genuine ticks for its bounded requests")
    support = summary.get("citylife_support")
    require(isinstance(support, dict) and set(support) == {"owner", "fixture_origin", "columns"}
            and support["owner"] == "com.huntersandgates.test.NativeSocietyCityLifeGameTests",
            "Original city-life fixture owner is required")
    origin, columns = support["fixture_origin"], support["columns"]
    require(isinstance(origin, list) and len(origin) == 3 and all(type(value) is int for value in origin)
            and origin == [16384, 199, 16384], "Original city-life fixture origin changed")
    require(isinstance(columns, list) and len(columns) == 49
            and all(isinstance(pair, list) and len(pair) == 2 and all(type(value) is int for value in pair)
                    for pair in columns)
            and len({tuple(pair) for pair in columns}) == 49,
            "Every original city-life support column must be recorded once")
    require({tuple(pair) for pair in columns} == CITY_LIFE_SUPPORT_COLUMNS,
            "Original city-life support coordinates changed from the exact reviewed fixture geometry")
    return dict(observed)


def verify(directory: Path, source: str, inventory_path: Path = INVENTORY) -> dict:
    require(bool(re.fullmatch(r"[a-f0-9]{40}", source)), "Exact expected source commit is required")
    inventory = document(inventory_path)
    require(inventory.get("schema") == 1 and inventory.get("profile") == PROFILE
            and inventory.get("component_only") is True, "Unsupported component inventory")
    cases = inventory.get("cases", [])
    require(isinstance(cases, list) and len(cases) == inventory.get("expected_count") and len(cases) > 0,
            "The complete nonempty versioned inventory is required")
    names = [case["name"] for case in cases]
    require(len(set(names)) == len(names) and all(re.fullmatch(r"[a-z0-9]+", name) for name in names),
            "Inventory must contain unique original native names")
    require(all(case["method"].lower() == case["name"] for case in cases), "Original method identity changed")
    marker = directory / "alpha1-native.marker"
    require(marker.is_file() and not marker.is_symlink(), "Missing original native run marker")
    run = marker.read_text(encoding="utf-8").strip()
    require(str(uuid.UUID(run)) == run and directory.name == run, "Run marker and isolated directory must agree")
    summary_path = directory / "alpha1-native-summary.json"
    report_path = directory / "gametest-results.xml"
    runtime_path = directory / "alpha1-runtime-inputs.json"
    summary, runtime = document(summary_path), document(runtime_path)
    require(summary.get("schema") == 1 and summary.get("status") == "passed"
            and summary.get("component_only") is True, "Native component did not finish successfully within its declared scope")
    require(summary.get("profile") == PROFILE and summary.get("source") == source and summary.get("run") == run,
            "Native component belongs to a different profile, source or run")
    require(summary.get("seed") == 9 and summary.get("generator") == "net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator",
            "Native component did not retain the reviewed normal Overworld")
    require(summary.get("expected_count") == len(names) and summary.get("batches") == len(names)
            and summary.get("finished_batches") == len(names), "Every original native batch must complete")
    require(not summary.get("failure"), "The native runner recorded an inventory or batch failure")
    prepared = preparation(summary)
    require(isinstance(summary.get("pid"), int) and summary["pid"] > 0, "Missing original native process identity")
    start = datetime.fromisoformat(summary["started_utc"].replace("Z", "+00:00"))
    end = datetime.fromisoformat(summary["updated_utc"].replace("Z", "+00:00"))
    require(start.tzinfo is not None and end.tzinfo is not None and end >= start, "Invalid native run timestamps")
    selected = summary.get("selected", [])
    require(len(selected) == len(cases), "Native selection omitted an original case")
    for declared, observed in zip(cases, selected):
        require(all(observed.get(key) == declared[key] for key in ("holder", "method", "name")),
                "Native selection differs from the versioned original inventory")
        require(observed.get("template", "").startswith("huntersgates:")
                and isinstance(observed.get("timeout_ticks"), int) and observed["timeout_ticks"] > 0,
                "Native selection lacks its original template and timeout")
    outcomes = summary.get("outcomes", [])
    require(Counter(row.get("name") for row in outcomes) == Counter(names), "Missing, repeated or foreign native outcomes")
    for row in outcomes:
        require(all(row.get(key) is True for key in ("required", "started", "done", "passed"))
                and row.get("failed") is False and not row.get("error"), "A native case failed or did not run to completion")
        require(isinstance(row.get("runtime_ms"), (int, float)) and row["runtime_ms"] >= 0, "Missing original case duration")
    require(report_path.is_file() and not report_path.is_symlink() and report_path.stat().st_size <= 8 * 1024 * 1024,
            "Original native XML is missing or invalid")
    raw_xml = report_path.read_bytes()
    require(b"<!DOCTYPE" not in raw_xml.upper() and b"<!ENTITY" not in raw_xml.upper(), "External XML entities are unsupported")
    root = ET.fromstring(raw_xml)
    original_cases = root.findall(".//testcase")
    require(Counter(case.get("name") for case in original_cases) == Counter(names),
            "Original XML must contain every exact native case once")
    require(not any(root.findall(".//" + kind) for kind in ("failure", "error", "skipped")),
            "Original XML reports a failure, error or skipped case")
    for element in root.iter():
        for key in ("failures", "errors", "skipped", "disabled"):
            if key in element.attrib:
                require(element.attrib[key] == "0", f"Original XML reports {key}")
    require(runtime.get("profile") == PROFILE and runtime.get("source_commit") == source,
            "Runtime manifest differs from the original native source or profile")
    # Match every loaded third-party input to the candidate definition, including
    # exact unchanged ordinary pins and the two authenticated Waystones providers.
    import alpha1_profile
    expected_pins = alpha1_profile.runtime_pins(ROOT)
    expected = {pin["filename"]: (pin["sha256"], pin["size"]) for pin in expected_pins}
    actual_rows = runtime.get("third_party", [])
    actual = {row["filename"]: (row["sha256"], row["size"]) for row in actual_rows}
    require(len(actual) == len(actual_rows) and actual == expected, "Runtime dependency inventory changed")
    require(Counter(runtime.get("runtime_artifacts", [])) == Counter(expected.keys()), "Runtime files contain an omission or duplicate")
    return {
        "schema": 1, "status": "passed", "qualification": False, "profile": PROFILE,
        "source_commit": source, "run": run, "original_cases": len(names),
        "preparation": prepared,
        "scope": "Native component fixtures only; natural survival, process reopen, rendered and Windows acceptance remain separate",
        "original_evidence": [digest(path) for path in (summary_path, report_path, runtime_path, marker, inventory_path)],
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--root", type=Path, default=ROOT / "addon/build/alpha1-native")
    parser.add_argument("--directory", type=Path)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if args.directory is not None:
        directory = args.directory
    else:
        directories = [p.parent for p in args.root.glob("*/alpha1-native.marker")]
        require(len(directories) == 1, "Choose exactly one original run; retained prior failures cannot be silently ignored")
        directory = directories[0]
    result = verify(directory, args.source)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    require(not args.output.exists(), "Preserve the previous verification receipt")
    args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"status": result["status"], "original_cases": result["original_cases"], "qualification": False}))


if __name__ == "__main__":
    main()
