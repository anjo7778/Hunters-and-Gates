"""Require one genuine fresh-world native God acquisition and its retained original evidence."""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import shutil
import subprocess
import uuid
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
TEST = "huntersgates:god_native_acquisition"
WORLD = "gametest-god-acquisition"
SOURCE_PATHS = ("addon", "tools", "tests", ".github/workflows", "pack.lock.json", "manifest.json", "overrides")
LEDGERS = (
    "huntersgates_unique_aegis",
    "huntersgates_exceptional_crystals",
    "huntersgates_exceptional_treasure",
    "huntersgates_gate_deposits",
)
FLAGS = (
    "live_discovery", "controlled_entrant", "entrant_invulnerable", "native_admission", "native_generation",
    "automatic_deposit_receipt", "boss_health_unmodified", "boss_ai_unmodified", "core_drop_joined", "core_picked_up",
    "compressed_inventory_reloaded", "production_ledgers_reloaded_from_disk", "reloaded_authority_installed",
    "negative_original_event_redelivery", "retry_no_duplicate",
    "fixture_weapon_preprovisioned", "ordinary_melee_refused", "native_god_protection_unchanged",
    "original_native_spawn_observed",
)
MANIFEST_SOURCES = (
    "addon/build.gradle", "addon/dependencies.lock.json", "pack.lock.json",
    "addon/src/main/java/com/huntersandgates/equipment/NativeAegisDiscovery.java",
    "addon/src/main/java/com/huntersandgates/equipment/UniqueAegisLedger.java",
    "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyGodAcquisitionGameTests.java",
    "addon/src/gameTest/java/com/huntersandgates/test/mixin/DiagnosticGameTestFilterMixin.java",
)


def require(value: bool, message: str) -> None:
    if not value:
        raise ValueError(message)


def bounded_bytes(path: Path, maximum: int = 2 * 1024 * 1024) -> bytes:
    require(path.is_file() and not path.is_symlink(), "Missing or linked original evidence: " + path.name)
    require(0 < path.stat().st_size <= maximum, "Empty or oversized original evidence: " + path.name)
    return path.read_bytes()


def verify_report(path: Path) -> dict:
    raw = bounded_bytes(path)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected XML declarations")
    document = ET.fromstring(raw)
    cases = list(document.iter("testcase"))
    require(len(cases) == 1, "God acquisition must run exactly one native test; empty, duplicate and extra cases fail")
    case = cases[0]
    require(case.get("name") == TEST and case.get("classname") == "huntersgates:empty",
            "Wrong native God acquisition test identity or structure")
    require(case.get("status", "run") in {"run", "pass", "passed"}
            and all(case.find(tag) is None for tag in ("failure", "error", "skipped")),
            "The required genuine God acquisition test did not pass")
    for suite in document.iter("testsuite"):
        for field in ("errors", "failures", "skipped", "disabled"):
            require(suite.get(field, "0") == "0", "The native suite records " + field)
    require(not any(list(document.iter(tag)) for tag in ("failure", "error", "skipped")),
            "The native report contains a failed or skipped case")
    return {"test": TEST, "expected": 1, "passed": 1, "xml_sha256": hashlib.sha256(raw).hexdigest()}


def integer(row: dict, name: str, minimum: int, maximum: int) -> int:
    value = row.get(name)
    require(type(value) is int and minimum <= value <= maximum, "Invalid native acquisition integer: " + name)
    return value


def positive(row: dict, name: str) -> float:
    value = row.get(name)
    require(type(value) in (float, int) and math.isfinite(value) and value > 0,
            "Missing actual positive native observation: " + name)
    return value


def exact_uuid(value: object, name: str) -> str:
    require(type(value) is str, "Missing native identity: " + name)
    try:
        parsed = uuid.UUID(value)
    except ValueError as exc:
        raise ValueError("Invalid native identity: " + name) from exc
    require(str(parsed) == value and parsed.int != 0, "Invalid canonical native identity: " + name)
    return value


def verify_evidence(row: dict) -> dict:
    require(type(row) is dict and type(row.get("schema")) is int and row.get("schema") == 1 and row.get("status") == "pass"
            and row.get("scope") == "native_god_acquisition" and row.get("test") == TEST
            and row.get("world_directory") == WORLD, "Wrong genuine acquisition evidence identity")
    for flag in FLAGS:
        require(row.get(flag) is True, "Missing actual native acquisition observation: " + flag)
    require(row.get("forced_rng") is False, "A forced rare reward is not genuine native acquisition evidence")
    expected = {
        "fixture_level": 350, "fixture_stats": 3000, "native_licence": 6, "native_threat": 9,
        "actual_death_events": 1, "actual_drop_events": 1, "core_count": 1, "crystal_receipts": 1, "treasure_receipts": 1,
    }
    for key, value in expected.items():
        integer(row, key, value, value)
    require(row.get("fixture_weapon") == "slrdungeons:divine_blade",
            "The acquisition must disclose its exact native Divine Blade prerequisite")
    power = integer(row, "native_solo_power", 1, 2**63 - 1)
    requirement = integer(row, "native_solo_requirement", 1, 2**63 - 1)
    # SLHS 1.0.11 uses the team rating times the national/ordinary ratio
    # for the GOD branch. The snapshot switch is a byte, never a rating.
    target = integer(row, "native_team_target", 90_000, 90_000)
    national = row.get("native_national_level")
    require(type(national) is bool and row.get("native_power_rule_enabled") is True
            and row.get("native_solo_state") == "BEYOND_S_SOLO", "Missing original restricted solo decision")
    expected = (target * (155 if national else 210) + 50) // 100
    require(requirement == expected, "Incorrect pinned God solo assessment threshold")
    require(power >= requirement, "Native solo qualification did not meet its real power requirement")
    identity_keys = ("fresh_world_run", "gate", "instance", "finder", "boss", "core_identity")
    identities = [exact_uuid(row.get(name), name) for name in identity_keys]
    require(len(set(identities)) == len(identities), "Native acquisition identities must remain distinct")
    require(row.get("dungeon") == "slrdungeons:the_absolute_being"
            and row.get("dimension") == "sololeveling:dungeon_dimension_s"
            and row.get("room") == "slrdungeons:the_absolute_being_lair"
            and row.get("boss_type") == "slrdungeons:that_which_made_them",
            "Wrong native God dungeon, carrier, room or boss")
    for name in ("encounter", "marker"):
        require(type(row.get(name)) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", row[name]) is not None,
                "Missing original native provenance: " + name)
    require(row.get("native_activation") in {"player_entered_bounds", "loaded_marker_chunks"},
            "Missing actual native encounter activation condition")
    health = positive(row, "boss_initial_health")
    require(health > 20 and positive(row, "boss_initial_max_health") == health,
            "The generated boss must begin at its original full native health")
    attacks = integer(row, "native_player_attacks", 2, 400)
    integer(row, "native_damage_hits", 1, attacks - 1)
    attack_events = integer(row, "native_attack_events", attacks, attacks + 1)
    incoming_events = integer(row, "native_incoming_events", 1, attacks - 1)
    integer(row, "native_attack_cancellations", 0, attack_events)
    integer(row, "native_incoming_cancellations", 0, incoming_events)
    positive(row, "native_damage")
    positive(row, "native_attack_attribute")
    integer(row, "native_elapsed_ticks", 1, 12_000)
    integer(row, "fixture_loaded_chunks", 1, 16)
    require(row.get("crystal_outcome") in {"NONE", "OMEGA", "GOD"}, "Missing honest exceptional crystal outcome")
    treasure = row.get("treasure_outcome")
    require(treasure == "NONE" or type(treasure) is str and re.fullmatch(r"huntersgates:[a-z0-9_]{1,100}", treasure) is not None,
            "Missing honest independent exceptional treasure outcome")
    require(type(row.get("inventory_sha256")) is str and re.fullmatch(r"[0-9a-f]{64}", row["inventory_sha256"]) is not None,
            "Missing original compressed inventory hash")
    hashes = row.get("saved_data_sha256")
    require(type(hashes) is dict and set(hashes) == set(LEDGERS)
            and all(type(value) is str and re.fullmatch(r"[0-9a-f]{64}", value) is not None for value in hashes.values()),
            "Missing original production SavedData hashes")
    return row


def assert_clean_source(root: Path, expected: str) -> str:
    """An exact committed-source receipt must not hide staged, unstaged or new code."""
    actual = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip()
    require(re.fullmatch(r"[0-9a-f]{40}", expected) is not None and actual == expected,
            "Genuine acquisition checkout is not the requested exact source commit")
    changed = subprocess.run(["git", "diff", "--quiet", "HEAD", "--", *SOURCE_PATHS], cwd=root,
                             capture_output=True, text=True)
    require(changed.returncode == 0,
            "Exact acquisition source has staged or unstaged changes; use verify_run for an uncommitted local diagnostic")
    untracked = subprocess.check_output(["git", "ls-files", "--others", "--exclude-standard", "--", *SOURCE_PATHS],
                                       cwd=root, text=True)
    require(not untracked.strip(), "Exact acquisition source has untracked code or acceptance inputs")
    return actual


def verify_source_manifest(path: Path, run: str, source_root: Path | None = None, *,
                           additional_sources: tuple[str, ...] = ()) -> dict:
    raw = bounded_bytes(path, 8 * 1024 * 1024)
    manifest = json.loads(raw)
    require(type(manifest) is dict and type(manifest.get("schema")) is int and manifest["schema"] == 1
            and manifest.get("fresh_world_run") == run, "Compiled/source manifest belongs to another fresh native run")
    profile = manifest.get("runtime_profile")
    require(type(profile) is str and re.fullmatch(r"pack-(?:cities|no-cities)-(?:transport|no-transport)-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz", profile) is not None,
            "God acquisition source manifest has the wrong pinned runtime profile")
    source_files, compiled_files = manifest.get("source_files"), manifest.get("compiled_files")
    for name, files in (("source", source_files), ("compiled", compiled_files)):
        require(type(files) is dict and 1 <= len(files) <= 20_000, "Missing or oversized " + name + " hash manifest")
        for relative, digest in files.items():
            require(type(relative) is str and 1 <= len(relative) <= 512 and not Path(relative).is_absolute()
                    and ".." not in Path(relative).parts and "\\" not in relative and ":" not in relative
                    and type(digest) is str and re.fullmatch(r"[0-9a-f]{64}", digest) is not None,
                    "Invalid native " + name + " manifest path/hash")
            if name == "compiled":
                require(relative.endswith(".class") and (relative.startswith("addon/build/classes/java/main/")
                        or relative.startswith("addon/build/classes/java/gameTest-" + profile + "/")),
                        "Compiled manifest mixes native runtime profiles")
            else:
                require(relative.startswith("addon/src/") or relative in (*MANIFEST_SOURCES[:3], *additional_sources),
                        "Unexpected native source/resource manifest path")
            if source_root is not None:
                current = source_root / relative
                require(current.is_file() and not current.is_symlink() and current.stat().st_size <= 512 * 1024 * 1024,
                        "Missing original native " + name + " file: " + relative)
                with current.open("rb") as stream:
                    actual = hashlib.file_digest(stream, "sha256").hexdigest()
                require(actual == digest, "Native " + name + " bytes changed after compilation: " + relative)
    require(set(MANIFEST_SOURCES).union(additional_sources).issubset(source_files), "Required production and GameTest source hashes are absent")
    compiled_prefix = "addon/build/classes/java/gameTest-" + profile + "/com/huntersandgates/test/"
    require({"addon/build/classes/java/main/com/huntersandgates/equipment/NativeAegisDiscovery.class",
             compiled_prefix + "NativeSocietyGodAcquisitionGameTests.class",
             compiled_prefix + "mixin/DiagnosticGameTestFilterMixin.class"}.issubset(compiled_files),
            "Required actual discovery/test/filter class hashes are absent")
    return {"source_manifest_sha256": hashlib.sha256(raw).hexdigest(), "runtime_profile": profile,
            "source_files": len(source_files), "compiled_files": len(compiled_files),
            "workspace_bytes_verified": source_root is not None}


def verify_run(directory: Path, source_root: Path | None = None) -> tuple[dict, dict[str, Path]]:
    require(directory.name == WORLD and directory.is_dir() and not directory.is_symlink(),
            "Use the dedicated always-fresh native God run directory")
    report = verify_report(directory / "gametest-results.xml")
    evidence_raw = bounded_bytes(directory / "god-acquisition-evidence.json")
    row = verify_evidence(json.loads(evidence_raw))
    marker = bounded_bytes(directory / "fresh-world.marker", 128).decode("utf-8").strip()
    require(marker == row["fresh_world_run"], "Evidence belongs to another disposable world preparation")
    source = verify_source_manifest(directory / "god-acquisition-source.json", marker, source_root)
    files = {
        "native.xml": directory / "gametest-results.xml",
        "evidence.json": directory / "god-acquisition-evidence.json",
        "fresh-world.marker": directory / "fresh-world.marker",
        "source-manifest.json": directory / "god-acquisition-source.json",
        "native-data/god-acquired-inventory.nbt": directory / "god-acquired-inventory.nbt",
    }
    require(hashlib.sha256(bounded_bytes(directory / "god-acquired-inventory.nbt")).hexdigest() == row["inventory_sha256"],
            "Original acquired inventory bytes do not match the native observation")
    for name in LEDGERS:
        path = directory / "world" / "data" / (name + ".dat")
        require(hashlib.sha256(bounded_bytes(path)).hexdigest() == row["saved_data_sha256"][name],
                "Original production SavedData bytes do not match the native observation: " + name)
        files["native-data/" + name + ".dat"] = path
    return {**report, **source, "schema": 1, "scope": "native_god_acquisition", "status": "pass",
            "live_discovery": True, "fresh_world_run": row["fresh_world_run"],
            "crystal_outcome": row["crystal_outcome"], "treasure_outcome": row["treasure_outcome"],
            "evidence_sha256": hashlib.sha256(evidence_raw).hexdigest()}, files


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run-dir", type=Path, default=ROOT / "addon/build" / WORLD)
    parser.add_argument("--source", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    actual = assert_clean_source(ROOT, args.source)
    result, files = verify_run(args.run_dir, ROOT)
    result["source_commit"] = actual
    result["committed_source_clean"] = True
    # Copy only these bounded original receipts, never a world or dependency JAR.
    for name, source in files.items():
        destination = args.output / name
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, destination)
    (args.output / "result.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
