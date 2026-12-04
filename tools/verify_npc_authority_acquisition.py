"""Verify genuine native NPC fragment discovery and custody, without claiming completed Authority trials."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parent))
import verify_god_acquisition as shared

ROOT = Path(__file__).resolve().parents[1]
TEST = "huntersgates:npc_authority_native_acquisition"
WORLD = "gametest-npc-authority-acquisition"
SCOPE = "native_npc_authority_fragment_acquisition"
FLAGS = (
    "controlled_mastery_prerequisite", "controlled_native_survival_and_navigation",
    "live_discovery", "native_admission", "native_generation", "original_gate_unloaded",
    "native_god_protection_unchanged", "original_npc_pickup", "native_return",
    "copied_drop_denied", "missing_roster_denied", "replay_denied",
    "save_load_round_trip", "original_fragment_consumed", "post_attunement_trials_pending",
    "divine_receipt_round_trip", "divine_replay_denied",
)


def verify_evidence(row: dict) -> dict:
    require = shared.require
    require(type(row) is dict and type(row.get("schema")) is int and row["schema"] == 1
            and row.get("test") == TEST and row.get("world_directory") == WORLD
            and row.get("scope") == SCOPE and row.get("status") == "pass",
            "Wrong native Authority acquisition evidence identity")
    for name in FLAGS:
        require(row.get(name) is True, "Missing actual native acquisition observation: " + name)
    require(row.get("synthetic_fragment_receipt") is False,
            "The original discovery and pickup cannot be replaced by a seeded fragment")
    require(row.get("family") == "gravity" and row.get("earned_authority") == "NONE",
            "Attunement proves custody and a trial prerequisite; it must not certify Partial or Complete Authority")
    require(row.get("divine_stage") == "OMEGA_QUALIFIED", "One native victory must not certify God or Ascension")
    shared.integer(row, "divine_victories", 1, 1)
    shared.integer(row, "real_deaths", 1, 1)
    shared.integer(row, "real_drops", 1, 1)
    attempts = shared.integer(row, "native_attacks", 1, 400)
    shared.integer(row, "native_melee_hits", 1, attempts)
    shared.positive(row, "native_damage")
    shared.integer(row, "attuned_at", 0, 2**63 - 1)
    identities = [shared.exact_uuid(row.get(name), name) for name in (
        "fresh_world_run", "gate", "instance", "native_hunter", "original_body", "fragment", "original_fragment_drop")]
    require(len(set(identities)) == len(identities), "Distinct native actors, source, original drop and receipt identities are required")
    for name in ("encounter", "marker"):
        value = row.get(name)
        require(type(value) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,192}", value) is not None,
                "Missing exact original native encounter identity: " + name)
    return row


def verify_report(path: Path) -> str:
    raw = shared.bounded_bytes(path)
    shared.require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected native XML declaration")
    document = ET.fromstring(raw)
    cases = list(document.iter("testcase"))
    shared.require(len(cases) == 1 and cases[0].get("name") == TEST and cases[0].get("classname") == "huntersgates:empty",
                   "Exactly one genuine native NPC Authority acquisition case must run")
    shared.require(cases[0].get("status", "run") in {"run", "pass", "passed"}
                   and not any(list(document.iter(tag)) for tag in ("failure", "error", "skipped")),
                   "The native Authority acquisition did not pass")
    for suite in document.iter("testsuite"):
        shared.require(all(suite.get(key, "0") == "0" for key in ("errors", "failures", "skipped", "disabled")),
                       "The native Authority suite contains a rejected case")
    return hashlib.sha256(raw).hexdigest()


def verify_run(directory: Path, source_root: Path | None = None) -> tuple[dict, dict[str, Path]]:
    xml_hash = verify_report(directory / "gametest-results.xml")
    row = verify_evidence(json.loads(shared.bounded_bytes(directory / "npc-authority-acquisition-evidence.json")))
    marker = shared.bounded_bytes(directory / "fresh-world.marker", 128).decode("utf-8").strip()
    shared.require(marker == row["fresh_world_run"], "Authority evidence belongs to another disposable world")
    manifest_path = directory / "npc-authority-acquisition-source.json"
    source = shared.verify_source_manifest(manifest_path, marker, source_root, additional_sources=("addon/gradle.properties",))
    manifest = json.loads(shared.bounded_bytes(manifest_path, 8 * 1024 * 1024))
    main = "addon/src/main/java/com/huntersandgates/"
    test = "addon/src/gameTest/java/com/huntersandgates/test/"
    shared.require({
        main + "equipment/NativeAuthorityDiscovery.java", main + "equipment/NativeAegisDiscovery.java",
        main + "equipment/ExceptionalCrystalLedger.java", main + "evolution/divine/DivineProgression.java",
        main + "policy/AuthorityLedger.java", main + "policy/AuthorityLedgerNbt.java",
        main + "policy/PowerPolicySavedData.java", main + "society/NativeNpcAuthorityBridge.java",
        main + "society/commerce/NpcAuthorityEscrow.java", main + "society/mixin/AegisNativePartyWitnessMixin.java",
        main + "progression/NpcAuthorityTrials.java", test + "NativeNpcAuthorityAcquisitionGameTests.java",
        test + "NativeSocietyNpcAegisAcquisitionGameTests.java",
        "addon/src/main/resources/data/huntersgates/powers/npc_authority_trials.json",
    }.issubset(manifest["source_files"]), "Native Authority source, custody and acceptance hashes are absent")
    prefix = "addon/build/classes/java/"
    shared.require({
        prefix + "main/com/huntersandgates/equipment/NativeAuthorityDiscovery.class",
        prefix + "main/com/huntersandgates/equipment/ExceptionalCrystalLedger.class",
        prefix + "main/com/huntersandgates/evolution/divine/DivineProgression.class",
        prefix + "main/com/huntersandgates/society/commerce/NpcAuthorityEscrow.class",
        prefix + "main/com/huntersandgates/society/mixin/AegisNativePartyWitnessMixin.class",
        prefix + "gameTest-" + source["runtime_profile"] + "/com/huntersandgates/test/NativeNpcAuthorityAcquisitionGameTests.class",
    }.issubset(manifest["compiled_files"]), "Actual compiled Authority acquisition classes are absent")
    files = {
        "native.xml": directory / "gametest-results.xml",
        "evidence.json": directory / "npc-authority-acquisition-evidence.json",
        "fresh-world.marker": directory / "fresh-world.marker",
        "source-manifest.json": manifest_path,
    }
    hashes = {name: hashlib.sha256(shared.bounded_bytes(path, 8 * 1024 * 1024)).hexdigest() for name, path in files.items()}
    return {"schema": 1, "scope": SCOPE, "status": "pass", "test": TEST, "expected": 1, "passed": 1,
            "fresh_world_run": marker, "xml_sha256": xml_hash, "artifact_sha256": hashes,
            "earned_authority": "NONE", "post_attunement_trials_pending": True,
            "divine_stage": "OMEGA_QUALIFIED", "divine_victories": 1,
            "divine_receipt_round_trip": True, "divine_replay_denied": True,
            "controlled_mastery_prerequisite": True, "controlled_native_survival_and_navigation": True,
            "production_codec_round_trip": True, "disk_reopen_claimed": False, **source}, files


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run-dir", type=Path, default=ROOT / "addon/build" / WORLD)
    parser.add_argument("--source", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    commit = shared.assert_clean_source(ROOT, args.source)
    result, files = verify_run(args.run_dir, ROOT)
    result.update(source_commit=commit, committed_source_clean=True)
    for name, path in files.items():
        destination = args.output / name
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(path, destination)
    (args.output / "result.json").write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
