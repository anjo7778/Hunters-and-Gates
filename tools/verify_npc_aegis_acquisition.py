"""Require one fresh native NPC first-discovery, custody, use and resale journey."""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import shutil
import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parent))
import verify_god_acquisition as shared

ROOT = Path(__file__).resolve().parents[1]
TEST = "huntersgates:npc_aegis_native_acquisition"
WORLD = "gametest-npc-aegis-acquisition"
CHECKPOINT_FILE_LIMIT = 8 * 1024 * 1024
CHECKPOINT_NBT_BUDGET = 64 * 1024 * 1024
CHECKPOINTS = ("npc-aegis-funded-escrow.nbt", "npc-aegis-restored-escrow.nbt")
FLAGS = (
    "native_public_party_admission", "native_helper_spawn_observed", "controlled_entrant_and_helpers",
    "nonwinning_helpers_ai_paused", "boss_health_unmodified", "boss_ai_unmodified", "native_god_protection_unchanged",
    "core_collected_before_player", "copied_drop_denied", "missing_native_body_membership_denied", "native_return",
    "prerequisite_stock_preprovisioned", "original_core_and_frame_consumed", "npc_first_owner", "actual_npc_ward",
    "native_seven_day_resale", "stale_bearer_denied", "cooldown_preserved", "production_ledger_reloaded_from_disk",
    "inventory_reloaded_from_disk", "original_event_replay_denied", "sole_final_original", "controlled_native_simulation_cycles",
    "original_helper_preserved_during_navigation",
    "native_spawn_admission_witness", "original_gate_chunk_unloaded", "gate_unloaded_through_original_pickup",
    "loaded_gate_contradiction_denied", "missing_private_body_witness_denied", "copied_native_body_tags_denied",
    "discarded_body_uuid_replacement_denied", "dead_native_body_row_denied", "duplicate_native_body_row_denied",
    "missing_native_player_participant_denied", "stale_native_session_witness_denied", "retired_original_body_denied",
    "funded_npc_escrow_reloaded", "restored_npc_escrow_reloaded", "npc_ledger_reloaded_before_use",
    "conditional_native_return_recovery", "original_frame_held_until_recovery",
)


def verify_melee_geometry(row: dict) -> None:
    require = shared.require
    require(row.get("npc_melee_geometry_policy") == "recheck_native_geometry_within_original_combat_budget",
            "Unavailable native melee geometry must use ordinary rechecks inside the original combat budget")
    shared.integer(row, "native_combat_tick_limit", 10_000, 10_000)
    shared.integer(row, "native_npc_attack_limit", 400, 400)
    observations = shared.integer(row, "npc_melee_geometry_unavailable_observations", 0, 10_000)
    recoveries = shared.integer(row, "npc_melee_geometry_recoveries", 0, observations)
    first = row.get("first_unavailable_melee_geometry")
    require(type(first) is dict, "Missing first unavailable native melee geometry observation")
    if observations == 0:
        require(first == {} and recoveries == 0, "Unobserved native geometry waits must not be invented")
        shared.integer(row, "first_melee_geometry_recovery_elapsed_ticks", -1, -1)
        return
    first_tick = shared.integer(first, "elapsed_ticks", row["gate_unload_elapsed_ticks"], row["native_elapsed_ticks"])
    shared.integer(first, "combat_elapsed_ticks", 0, min(9_999, first_tick))
    require(first.get("npc_body") == row["npc_raid_body"] and first.get("boss") == row["boss"],
            "Native geometry waits must retain the exact original helper and boss bodies")
    require(first.get("boss_alive") is True and first.get("boss_no_ai") is False and first.get("npc_body_loaded") is True,
            "Unavailable geometry must not replace or immobilize the original live encounter")
    require(type(first.get("altar_open")) is bool and type(first.get("native_protected")) is bool,
            "The actual native protection state must be disclosed separately from geometry")
    for key in ("npc_position", "player_position", "boss_position", "boss_eye", "lair_min", "lair_max"):
        value = first.get(key)
        require(type(value) is list and len(value) == 3
                and all(type(component) in (int, float) and math.isfinite(component) for component in value),
                "Missing finite original native geometry: " + key)
    require(all(type(component) is int for key in ("lair_min", "lair_max") for component in first[key])
            and all(low <= high for low, high in zip(first["lair_min"], first["lair_max"])),
            "Original native boss-room bounds must retain their observed block coordinates")
    for key in ("npc_eye_height", "player_eye_height"):
        shared.positive(first, key)
    counts = first.get("candidates")
    require(type(counts) is dict, "Missing bounded candidate rejection counts")
    shared.integer(counts, "npc_positions", 24, 24)
    shared.integer(counts, "candidate_pairs", 0, 0)
    npc_counts = [shared.integer(counts, key, 0, 24) for key in
                  ("npc_outside_room", "npc_outside_reach", "npc_collision", "npc_eye_ray_blocked", "npc_positions_clear")]
    player_counts = [shared.integer(counts, key, 0, 192) for key in ("player_outside_room", "player_collision")]
    require(sum(npc_counts) == 24 and sum(player_counts) == 8 * npc_counts[-1],
            "An empty native search must account for the unchanged 24 by 8 candidate geometry")
    if recoveries:
        shared.integer(row, "first_melee_geometry_recovery_elapsed_ticks", first_tick + 1, row["native_elapsed_ticks"])
    else:
        # Native winning AI can finish an encounter during a wait. Passing the
        # full original death/drop/custody route does not invent a search recovery.
        shared.integer(row, "first_melee_geometry_recovery_elapsed_ticks", -1, -1)


def verify_altar_geometry(row: dict) -> None:
    require = shared.require
    require(row.get("npc_altar_geometry_policy") == "recheck_native_geometry_within_original_combat_budget",
            "Unavailable native altar geometry must use ordinary rechecks inside the original combat budget")
    shared.integer(row, "native_combat_tick_limit", 10_000, 10_000)
    shared.integer(row, "native_npc_attack_limit", 400, 400)
    observations = shared.integer(row, "npc_altar_geometry_unavailable_observations", 0, 5_000)
    recoveries = shared.integer(row, "npc_altar_geometry_recoveries", 0, observations)
    first = row.get("first_unavailable_altar_geometry")
    require(type(first) is dict, "Missing first unavailable native altar geometry observation")
    if observations == 0:
        require(first == {} and recoveries == 0, "Unobserved native altar waits must not be invented")
        shared.integer(row, "first_altar_geometry_recovery_elapsed_ticks", -1, -1)
        return
    last_tick = min(row["native_elapsed_ticks"], row["core_pickup_elapsed_ticks"] - 1)
    first_tick = shared.integer(first, "elapsed_ticks", row["gate_unload_elapsed_ticks"], last_tick)
    combat_tick = shared.integer(first, "combat_elapsed_ticks", 0, min(9_999, first_tick))
    # The original fight searches at most once on each even native tick. A
    # recovery requires its own later successful search, in the same budget.
    remaining_searches = min((10_000 - combat_tick + 1) // 2, (last_tick - first_tick + 2) // 2)
    require(observations + recoveries <= remaining_searches,
            "Native altar search counts exceed their actual remaining combat/runtime window")
    for observed, original in (("instance", "instance"), ("npc_body", "npc_raid_body"),
                               ("player", "native_player_participant"), ("boss", "boss")):
        require(first.get(observed) == row[original],
                "Native altar waits must retain the exact original instance and participant: " + observed)
    altar = shared.exact_uuid(first.get("altar"), "first unavailable native altar")
    require(altar not in {row[key] for key in ("instance", "npc_profile", "npc_raid_body", "native_player_participant", "boss")},
            "The original native altar cannot be substituted with another participant")
    # The pinned native altar owner attempts exactly four authored offsets.
    altar_count = shared.integer(first, "altar_count", 1, 4)
    shared.integer(first, "altar_index", 0, altar_count - 1)
    require(first.get("original_altar") is True and first.get("altar_loaded") is True
            and first.get("altar_removed") is False,
            "The observed altar must be the original live body returned by the native altar owner")
    require(first.get("boss_alive") is True and first.get("boss_no_ai") is False
            and first.get("npc_body_loaded") is True,
            "An altar wait cannot replace or immobilize the original native encounter")
    require(first.get("altar_open") is False,
            "An altar approach wait must disclose the actual closed native window")
    shared.integer(first, "native_window_ticks_left", 0, 0)
    for key in ("npc_position", "player_position", "boss_position", "altar_position",
                "npc_eye", "player_eye", "boss_eye", "altar_eye", "lair_min", "lair_max"):
        value = first.get(key)
        require(type(value) is list and len(value) == 3
                and all(type(component) in (int, float) and math.isfinite(component) for component in value),
                "Missing finite original native altar geometry: " + key)
    require(all(type(component) is int for key in ("lair_min", "lair_max") for component in first[key])
            and all(low <= high for low, high in zip(first["lair_min"], first["lair_max"])),
            "The original native altar room must retain its observed block coordinates")
    for key in ("npc_bounds", "player_bounds", "boss_bounds", "altar_bounds"):
        value = first.get(key)
        require(type(value) is list and len(value) == 6
                and all(type(component) in (int, float) and math.isfinite(component) for component in value)
                and all(low < high for low, high in zip(value[:3], value[3:])),
                "Missing finite nonempty original native body bounds: " + key)
    require(type(first.get("player_pose")) is str and re.fullmatch(r"[A-Z_]{1,32}", first["player_pose"]) is not None,
            "The original player pose must be recorded separately from candidate geometry")
    for key in ("npc_eye_height", "player_eye_height"):
        shared.positive(first, key)
    counts = first.get("candidates")
    buckets = ("outside_room", "outside_eye_reach", "player_collision", "eye_ray_blocked", "clear")
    require(type(counts) is dict and set(counts) == {"positions", *buckets},
            "Missing exact mutually exclusive native altar candidate rejection counts")
    shared.integer(counts, "positions", 27, 27)
    require(sum(shared.integer(counts, key, 0, 27) for key in buckets) == 27,
            "An empty native altar search must account for all unchanged 27 positions")
    shared.integer(counts, "clear", 0, 0)
    if recoveries:
        recovery_tick = shared.integer(row, "first_altar_geometry_recovery_elapsed_ticks", first_tick + 2, last_tick)
        require((recovery_tick - first_tick) % 2 == 0 and combat_tick + recovery_tick - first_tick < 10_000,
                "Native altar recovery must be a later ordinary search inside the unchanged combat budget")
    else:
        # A native window/phase can progress while geometry is unavailable. The
        # complete death/drop/custody route does not invent a search recovery or
        # claim that one altar object persisted across native phase transitions.
        shared.integer(row, "first_altar_geometry_recovery_elapsed_ticks", -1, -1)


def verify_helper_ai_restoration(row: dict) -> None:
    require = shared.require
    observed = row.get("nonwinning_helper_ai")
    require(type(observed) is dict and observed.get("pause_scope") == "original_boss_combat"
            and observed.get("restoration_policy") == "captured_original_state_after_attributed_death_and_authority_controls",
            "Helper boss isolation and later captured-state restoration must have explicit separate scopes")
    captured = shared.integer(observed, "captured_elapsed_ticks", 0, row["gate_unload_elapsed_ticks"])
    death = shared.integer(observed, "verified_death_elapsed_ticks", max(captured + 1, row["gate_unload_elapsed_ticks"] + 1),
                           row["core_pickup_elapsed_ticks"] - 1)
    shared.integer(observed, "restored_elapsed_ticks", death + 1, min(death + 3_999, row["core_pickup_elapsed_ticks"]))
    party = shared.exact_uuid(observed.get("original_party"), "original helper party")
    require(party not in {row["instance"], row["native_player_participant"], row["original_source_gate"]},
            "The unchanged original helper party must not substitute a player, gate or dungeon identity")
    retired = shared.exact_uuid(observed.get("retired_control_body"), "retired original helper")
    records = observed.get("records")
    require(type(records) is list and len(records) == 7,
            "All seven original nonwinning bodies need their captured and final AI observations")
    bodies, profiles = set(), set()
    other_identities = {row[key] for key in ("fresh_world_run", "native_player_participant", "npc_profile", "npc_raid_body",
        "native_returning_presence", "instance", "boss", "original_source_gate", "original_core_drop", "original_frame_lot",
        "actual_replacement_original", "unique_identity")}
    restored = 0
    for item in records:
        require(type(item) is dict, "Invalid original helper AI observation")
        body = shared.exact_uuid(item.get("body"), "original helper body")
        profile = shared.exact_uuid(item.get("profile"), "original helper profile")
        require(body not in bodies and profile not in profiles and body not in other_identities
                and profile not in other_identities, "Restoration must exclude the finder, other original actors and duplicate identities")
        bodies.add(body)
        profiles.add(profile)
        for key in ("profile_created_by_fixture", "prior_no_ai", "before_restore_no_ai", "after_restore_no_ai", "alive", "same_loaded_original",
                    "canonical_profile", "original_party", "unique_original_roster_row"):
            require(type(item.get(key)) is bool, "Missing actual original helper predicate: " + key)
        expected = ("retired_original" if not item["alive"] else
                    "original_unavailable" if not item["same_loaded_original"] else
                    "canonical_identity_changed" if not all(item[key] for key in
                        ("canonical_profile", "original_party", "unique_original_roster_row")) else
                    "restored_original_state")
        require(item.get("result") == expected, "Original helper restoration must follow its observed identity/lifetime guards")
        require(not item["alive"] or item["before_restore_no_ai"],
                "Surviving original helpers must retain boss isolation until its declared restoration boundary")
        if expected == "restored_original_state":
            restored += 1
            require(item["after_restore_no_ai"] == item["prior_no_ai"],
                    "Restoration must preserve the exact captured AI value, including an originally disabled helper")
        else:
            require(item["after_restore_no_ai"] == item["before_restore_no_ai"],
                    "Removed, unloaded or identity-changed originals must receive no AI write")
        require(body != retired or expected == "retired_original",
                "The original lifetime-control body must remain retired, without restoration or replacement")
    require(retired in bodies and bodies.isdisjoint(profiles) and party not in bodies | profiles and restored > 0,
            "The seven-body observation must retain the discarded original and witness an actual surviving-state restoration")


def verify_evidence(row: dict) -> dict:
    require = shared.require
    require(type(row) is dict and type(row.get("schema")) is int and row["schema"] == 1
            and row.get("test") == TEST and row.get("world_directory") == WORLD
            and row.get("scope") == "native_npc_first_aegis_acquisition" and row.get("status") == "pass",
            "Wrong native NPC acquisition evidence identity")
    for flag in FLAGS:
        require(row.get(flag) is True, "Missing actual NPC acquisition observation: " + flag)
    require(row.get("npc_system_or_god_access_granted") is False,
            "The native helper must not receive invented System or God entry privileges")
    require(row.get("seven_elapsed_gameplay_days") is False
            and row.get("cycle_control") == "HunterSocietySavedData.nextSimulationCycle + existing CommerceService.advance",
            "The fixture must disclose its controlled native simulation clock and actual work processing")
    shared.integer(row, "native_resale_cycle_threshold", 7, 7)
    require(row.get("helper_survival_control") == "exact_native_body_incoming_damage_cancellation",
            "The native NPC fixture must disclose its exact helper survival control")
    shared.integer(row, "helper_survival_interventions", 1, 1_000_000)
    damage_types = row.get("helper_survival_damage_types")
    require(type(damage_types) is list and 1 <= len(damage_types) <= 64
            and all(type(value) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", value) for value in damage_types)
            and len(set(damage_types)) == len(damage_types), "Missing actual controlled helper damage observations")
    current_chunks = shared.integer(row, "fixture_loaded_chunks", 1, 16)
    shared.integer(row, "peak_fixture_loaded_chunks", current_chunks, 16)
    shared.integer(row, "original_helper_entry_chunks", 1, 4)
    shared.integer(row, "navigation_tickets_released", 0, 16_000)
    shared.integer(row, "controlled_navigation_steps", 1, 16_000)
    require(shared.positive(row, "maximum_player_navigation_step") <= 4,
            "Controlled navigation must preserve the original native party through bounded per-tick movement")
    unloaded = shared.integer(row, "gate_unload_elapsed_ticks", 1, 16_000)
    shared.integer(row, "core_pickup_elapsed_ticks", unloaded + 1, 16_000)
    before = shared.integer(row, "native_cycle_before", 0, 2**63 - 1)
    after = shared.integer(row, "native_cycle_after", before + 7, 2**63 - 1)
    injured = row.get("native_return_injured")
    require(type(injured) is bool and row.get("native_return_recovery_owner") == "IndependentHunterPopulation.advanceDay",
            "Conditional return recovery must use the actual independent native population owner")
    injury_days = shared.integer(row, "native_return_injury_days", 0, 7)
    recovery_cycles = shared.integer(row, "native_return_recovery_cycles", 0, 7)
    require(recovery_cycles == (max(1, injury_days) if injured else 0) and (injured or injury_days == 0),
            "Only the actually injured native return may receive its bounded original recovery cycles")
    recovery_before = shared.integer(row, "native_recovery_cycle_before", before, after)
    shared.integer(row, "native_recovery_cycle_after", recovery_before + recovery_cycles, recovery_before + recovery_cycles)
    shared.integer(row, "native_frame_listing_cycle", recovery_before + recovery_cycles, after)
    shared.integer(row, "native_checkpoint_file_limit", CHECKPOINT_FILE_LIMIT, CHECKPOINT_FILE_LIMIT)
    shared.integer(row, "native_checkpoint_nbt_budget", CHECKPOINT_NBT_BUDGET, CHECKPOINT_NBT_BUDGET)
    checkpoint_reads = row.get("native_checkpoint_reads")
    require(type(checkpoint_reads) is dict and set(checkpoint_reads) == set(CHECKPOINTS),
            "Both complete native Society checkpoint read observations are required")
    for name in CHECKPOINTS:
        observed = checkpoint_reads[name]
        require(type(observed) is dict, "Missing native checkpoint reader observation: " + name)
        shared.integer(observed, "compressed_bytes", 1, CHECKPOINT_FILE_LIMIT)
        shared.integer(observed, "nbt_accounted_bytes", 1, CHECKPOINT_NBT_BUDGET)
        shared.integer(observed, "native_hunter_profiles", 8, 1_000_000)
    require(row.get("npc_rank") == "S", "The controlled native helper must retain its human S licence")
    for key in ("actual_death_events", "actual_drop_events", "native_npc_refusals"):
        shared.integer(row, key, 1, 1)
    for key in ("npc_power", "actual_player_altar_strikes", "native_npc_attacks", "native_npc_damage_hits",
                "actual_funded_frame_price", "final_revision", "native_elapsed_ticks"):
        shared.integer(row, key, 1, 2**63 - 1)
    require(row["native_npc_attacks"] <= 400 and row["native_elapsed_ticks"] <= 16_000,
            "Native NPC journey exceeds its finite combat/runtime bounds")
    require(row["actual_funded_frame_price"] >= 20 and row["final_revision"] >= 4,
            "Native paid precursor and use/list/settle/claim transitions are incomplete")
    require(shared.positive(row, "boss_initial_health") > 20, "The original boss must begin at genuine native health")
    shared.positive(row, "native_npc_damage")
    identities = ("fresh_world_run", "native_player_participant", "npc_profile", "npc_raid_body", "native_returning_presence",
                  "instance", "boss", "original_source_gate", "original_core_drop", "original_frame_lot", "actual_replacement_original", "unique_identity")
    values = [shared.exact_uuid(row.get(key), key) for key in identities]
    require(len(set(values)) == len(values), "Distinct native actors, originals and world identity were conflated")
    verify_helper_ai_restoration(row)
    verify_melee_geometry(row)
    verify_altar_geometry(row)
    require(row.get("discovery_finder") == row["npc_profile"]
            and row.get("final_owner") == row["native_player_participant"],
            "The original NPC discoverer and final funded owner lineage do not agree")
    for key in ("encounter", "marker"):
        require(type(row.get(key)) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", row[key]) is not None,
                "Missing exact native encounter provenance: " + key)
    for key in ("inventory_sha256", "unique_ledger_sha256", "funded_escrow_sha256", "restored_escrow_sha256", "npc_ledger_checkpoint_sha256"):
        require(type(row.get(key)) is str and re.fullmatch(r"[0-9a-f]{64}", row[key]) is not None,
                "Missing actual native original file hash: " + key)
    return row


def verify_run(directory: Path, source_root: Path | None = None) -> tuple[dict, dict[str, Path]]:
    require = shared.require
    require(directory.name == WORLD and directory.is_dir() and not directory.is_symlink(),
            "Use the dedicated fresh native NPC acquisition world")
    raw = shared.bounded_bytes(directory / "gametest-results.xml")
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected native XML declaration")
    document = ET.fromstring(raw)
    cases = list(document.iter("testcase"))
    require(len(cases) == 1 and cases[0].get("name") == TEST and cases[0].get("classname") == "huntersgates:empty",
            "Exactly one native NPC acquisition case must run")
    require(cases[0].get("status", "run") in {"run", "pass", "passed"}
            and not any(list(document.iter(tag)) for tag in ("failure", "error", "skipped")),
            "Native NPC acquisition did not pass")
    for suite in document.iter("testsuite"):
        require(all(suite.get(key, "0") == "0" for key in ("errors", "failures", "skipped", "disabled")),
                "Native NPC acquisition suite contains a rejected case")
    evidence_raw = shared.bounded_bytes(directory / "npc-aegis-acquisition-evidence.json")
    row = verify_evidence(json.loads(evidence_raw))
    marker = shared.bounded_bytes(directory / "fresh-world.marker", 128).decode().strip()
    require(marker == row["fresh_world_run"], "NPC evidence belongs to another fresh world")
    manifest_path = directory / "npc-aegis-acquisition-source.json"
    source = shared.verify_source_manifest(manifest_path, marker, source_root, additional_sources=("addon/gradle.properties",))
    manifest = json.loads(shared.bounded_bytes(manifest_path, 8 * 1024 * 1024))
    prefix = "addon/src/main/java/com/huntersandgates/"
    required_sources = {
        prefix + "equipment/UniqueAegisService.java", prefix + "society/commerce/NpcAegisEscrow.java",
        prefix + "society/commerce/CommerceService.java",
        prefix + "equipment/NativeAegisDiscovery.java", prefix + "society/mixin/AegisNativePartyWitnessMixin.java",
        "addon/src/main/resources/huntersgates.society.mixins.json",
        "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java",
    }
    require(required_sources.issubset(manifest["source_files"]), "NPC production/acceptance source hashes are absent")
    test_class = ("addon/build/classes/java/gameTest-" + source["runtime_profile"]
                  + "/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.class")
    require({test_class,
             "addon/build/classes/java/main/com/huntersandgates/society/mixin/AegisNativePartyWitnessMixin.class"}
            .issubset(manifest["compiled_files"]), "Actual compiled NPC acceptance/admission classes are absent")
    files = {
        "native.xml": directory / "gametest-results.xml",
        "evidence.json": directory / "npc-aegis-acquisition-evidence.json",
        "fresh-world.marker": directory / "fresh-world.marker",
        "source-manifest.json": manifest_path,
        "native-data/npc-aegis-acquired-inventory.nbt": directory / "npc-aegis-acquired-inventory.nbt",
        "native-data/huntersgates_unique_aegis.dat": directory / "world/data/huntersgates_unique_aegis.dat",
        "native-data/npc-aegis-funded-escrow.nbt": directory / "npc-aegis-funded-escrow.nbt",
        "native-data/npc-aegis-restored-escrow.nbt": directory / "npc-aegis-restored-escrow.nbt",
        "native-data/npc-aegis-restored-ledger.dat": directory / "npc-aegis-restored-ledger.dat",
    }
    hashes, sizes = {}, {}
    for name, path in files.items():
        raw = shared.bounded_bytes(path, CHECKPOINT_FILE_LIMIT) if path.name in CHECKPOINTS else shared.bounded_bytes(path)
        hashes[name], sizes[name] = hashlib.sha256(raw).hexdigest(), len(raw)
    require(hashes["native-data/npc-aegis-acquired-inventory.nbt"] == row["inventory_sha256"]
            and hashes["native-data/huntersgates_unique_aegis.dat"] == row["unique_ledger_sha256"],
            "Retained original native inventory/ledger bytes changed after the actual observation")
    for name, key in (("npc-aegis-funded-escrow.nbt", "funded_escrow_sha256"),
                      ("npc-aegis-restored-escrow.nbt", "restored_escrow_sha256"),
                      ("npc-aegis-restored-ledger.dat", "npc_ledger_checkpoint_sha256")):
        require(hashes["native-data/" + name] == row[key], "Retained original NPC checkpoint bytes changed: " + name)
    for name in CHECKPOINTS:
        require(sizes["native-data/" + name] == row["native_checkpoint_reads"][name]["compressed_bytes"],
                "Native checkpoint input size disagrees with the actual original file: " + name)
    return {"schema": 1, "scope": "native_npc_first_aegis_acquisition", "status": "pass", "test": TEST,
            "expected": 1, "passed": 1, "fresh_world_run": marker, "npc_first_owner": True,
            "original_use_and_resale": True, "artifact_sha256": hashes, **source}, files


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
