"""Verify a controlled native Void pursuit handoff, never earned Authority."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
from uuid import UUID
import xml.etree.ElementTree as ET

TEST = "huntersgates:monarch_npc_void_native_pursuit_handoff"
WORLD = "gametest-monarch-npc-void-pursuit"
EVIDENCE = "monarch-npc-void-pursuit-evidence.json"
MANIFEST = "monarch-npc-trial-prefix-source.json"
SCOPE = "native_void_pursuit_handoff_only"
INTENTS = {"CHASE", "ENGAGE"}
FLAGS = {
    "supplied_partial_and_first_two_complete_objectives": True,
    "native_intent_stale_after_offer": True,
    "offer_preserved_position_payment_and_journal": True,
    "complete_earned": False,
}
IDS = ("fresh_world_run", "original_body", "instance", "attempt", "old_target", "selected_target")
TIMES = ("old_deadline", "offered_at", "new_deadline")
FIELDS = {"schema", "scope", "status", "test", "identity", "holder", "old_intent", "new_intent",
          *FLAGS, *IDS, *TIMES}
REQUIRED_CLASSES = (
    "test/NativeSocietyMonarchNpcTrialPrefixGameTests",
    "test/NativeSocietyMonarchNpcTrialPrefixGameTests$VoidPursuitFixture",
    "monarch/MonarchAuthorityTrials", "monarch/MonarchAuthorityProof$NpcCastPlan",
    "monarch/VoidTrialTravelRules", "society/NativeSocietyPowerBridge",
    "society/mixin/HunterCombatMovementManagerMixin",
)
PREFIX = "com/huntersandgates/"


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def bounded(path: Path, maximum: int) -> bytes:
    require(path.is_file() and not path.is_symlink() and 0 < path.stat().st_size <= maximum,
            f"Missing or oversized evidence: {path.name}")
    data = path.read_bytes()
    require(0 < len(data) <= maximum, f"Invalid evidence length: {path.name}")
    return data


def unique(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, f"Duplicate JSON key: {key}")
        result[key] = value
    return result


def document(path: Path, maximum: int) -> dict:
    value = json.loads(bounded(path, maximum), object_pairs_hook=unique)
    require(type(value) is dict, f"Expected JSON object: {path.name}")
    return value


def identity(value) -> str:
    require(type(value) is str, "Expected UUID string")
    parsed = UUID(value)
    require(parsed.int != 0 and str(parsed) == value, "Invalid canonical UUID")
    return value


def verify_report(path: Path) -> None:
    raw = bounded(path, 2 * 1024 * 1024)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected XML declaration")
    root = ET.fromstring(raw)
    cases = list(root.iter("testcase"))
    require(len(cases) == 1, "Exactly one native movement case required")
    case = cases[0]
    require(case.get("name") == TEST and case.get("classname") == "huntersgates:empty"
            and case.get("status", "run") in {"run", "pass", "passed"}, "Wrong or unexecuted native case")
    require(not any(list(root.iter(name)) for name in ("failure", "error", "skipped", "disabled")),
            "Native report contains a failed or skipped case")
    suites = list(root.iter("testsuite"))
    require(bool(suites), "Missing native test suite")
    for suite in suites:
        require(all(suite.get(name, "0") == "0" for name in ("failures", "errors", "skipped", "disabled")),
                "Native suite contains a failure or skip")


def verify_evidence(row: dict, marker: str) -> None:
    require(set(row) == FIELDS and type(row["schema"]) is int and row["schema"] == 1,
            "Wrong or unexpected evidence fields")
    require((row["scope"], row["status"], row["test"], row["identity"]) == (SCOPE, "pass", TEST, "void"),
            "Wrong diagnostic scope, result or identity")
    require(all(row[key] is value for key, value in FLAGS.items()), "Diagnostic scope or limitations changed")
    require(row["fresh_world_run"] == identity(marker), "Evidence belongs to another world")
    ids = [identity(row[key]) for key in IDS]
    holder = row["holder"]
    require(type(holder) is str and holder.startswith("NATIVE_HUNTER:"), "Wrong holder type")
    ids.append(identity(holder.split(":", 1)[1]))
    require(len(set(ids)) == len(ids), "Aliased native identity or target")
    require(row["old_intent"] in INTENTS and row["new_intent"] in INTENTS, "Wrong native pursuit intent")
    for key in TIMES:
        require(type(row[key]) is int and 0 < row[key] < 2**63, "Invalid native or world tick")
    # The offer timestamp is an overworld tick, while intent deadlines use
    # the dungeon clock. Do not infer cross-dimension clock equivalence.


def verify_manifest(row: dict, marker: str, repository: Path) -> None:
    require(type(row.get("schema")) is int and row["schema"] == 1 and row.get("fresh_world_run") == marker,
            "Wrong or stale source manifest")
    repository = repository.resolve(strict=True)
    inventories = []
    for kind in ("source_files", "compiled_files"):
        records = row.get(kind)
        require(type(records) is dict and 0 < len(records) <= 200_000, "Missing source or class inventory")
        for name, digest in records.items():
            require(type(name) is str and len(name) <= 1024 and "\\" not in name, "Invalid inventory path")
            relative = PurePosixPath(name)
            require(not relative.is_absolute() and relative.as_posix() == name and ".." not in relative.parts,
                    "Inventory path escapes repository")
            path = repository.joinpath(*relative.parts)
            require(path.resolve(strict=True).is_relative_to(repository) and not path.is_symlink(), "Unsafe inventory path")
            require(type(digest) is str and re.fullmatch(r"[0-9a-f]{64}", digest) is not None,
                    "Invalid inventory digest")
            require(path.is_file() and path.stat().st_size <= 64 * 1024 * 1024,
                    f"Missing or oversized source/class: {name}")
            with path.open("rb") as handle:
                require(hashlib.file_digest(handle, "sha256").hexdigest() == digest,
                        f"Source/class changed: {name}")
        inventories.append(records)
    sources, classes = inventories
    for name in REQUIRED_CLASSES:
        outer = name.split("$", 1)[0]
        source_set = "gameTest" if name.startswith("test/") else "main"
        source = f"addon/src/{source_set}/java/{PREFIX}{outer}.java"
        require(source in sources, f"Missing source: {source}")
        suffix = f"/{PREFIX}{name}.class"
        require(any(key.endswith(suffix) for key in classes), f"Missing compiled class: {name}")
    require("addon/src/main/resources/huntersgates.society.mixins.json" in sources, "Missing movement mixin configuration")
    require("addon/build.gradle" in sources, "Missing build configuration")


def verify(world: Path, repository: Path) -> None:
    require(world.name == WORLD and not world.is_symlink(), "Wrong disposable world directory")
    marker = identity(bounded(world / "fresh-world.marker", 128).decode().strip())
    verify_report(world / "gametest-results.xml")
    verify_evidence(document(world / EVIDENCE, 2 * 1024 * 1024), marker)
    verify_manifest(document(world / MANIFEST, 32 * 1024 * 1024), marker, repository)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("--repository", type=Path, default=Path(__file__).resolve().parents[1])
    args = parser.parse_args()
    verify(args.world, args.repository)
    print("Verified controlled native Void pursuit handoff only; no earned Authority or paid evasion accepted.")
