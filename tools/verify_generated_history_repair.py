"""Exact-source evidence gate for the isolated generated workshop history diagnostic.

The controlled stimulus is a native Minecraft explosion. Native repair work,
historical publication, and world reopen must proceed without injected jobs,
manual restoration, or simulation-clock advancement.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import uuid

from verify_city_smoke import (
    _capture, _invalid_constant, _read_file, _unique_object,
    integer, mapping, require,
)
from verify_modern_smoke import identities

ROOT = Path(__file__).resolve().parents[1]
EVIDENCE = ROOT / "addon/build/modern-test-world/modern-evidence"
CHECKS = (
    "create the real modern world",
    "fresh world joined",
    "verify the automatic full-world activation",
    "native society initialization ready for owner history opt-in",
    "enable history through the actual owner command",
    "select the naturally generated workshop",
    "explore only the reserved workshop chunks",
    "verify actual completed workshop",
    "wait for native public property and repair provider registration",
    "identify untouched original workshop wall and place observer",
    "freeze natural next society repair boundary",
    *(f"observe natural repair day checkpoint {offset}" for offset in range(1200,23400,1200)),
    "observe natural repair day checkpoint 23400",
    "history_repair_before screenshot captured",
    "native explosion records real destroyed original block",
    "history_repair_damaged screenshot captured",
    "observe autonomous city reconstruction and causal archive",
    "history_repair_restored screenshot captured",
    "save generated workshop and original archived receipts",
    "generated history integrated server stopped",
    "generated history closed-world interval",
    "reopen same generated history world",
    "generated history world rejoined",
    "reselect saved workshop with unchanged world identity",
    "explore saved workshop through normal chunk requests",
    "verify actual repaired block and causal receipts after reopen",
    "history_repair_reopened screenshot captured",
    "generated history final native shutdown completed",
)
FRAMES = ("creation", "history_repair_before", "history_repair_damaged",
          "history_repair_restored", "history_repair_reopened")


def canonical_uuid(value, label):
    require(type(value) is str and re.fullmatch(
        r"[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", value),
        label + " must be a canonical UUID.")
    return value


def named(value):
    return str(uuid.UUID(bytes=hashlib.md5(value.encode("utf-8")).digest(), version=3))


def validate(result, source, seed):
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source),
            "Expected full source commit is required.")
    require(type(result.get("schema")) is int and result["schema"] == 1
            and result.get("fixture") == "generated_history_repair"
            and result.get("status") == "passed" and result.get("error") is None
            and result.get("source_commit") == source
            and result.get("current_step") == "startup"
            and result.get("screen") == "net.minecraft.client.gui.screens.TitleScreen",
            "The exact-source generated-history diagnostic did not finish normally.")
    checks = result.get("checks")
    require(type(checks) is list and len(checks) <= 1000
            and all(type(c) is str and len(c) <= 256 for c in checks),
            "Missing or unbounded checks.")
    require(all(checks.count(c) == 1 for c in CHECKS)
            and all(checks.index(a) < checks.index(b) for a, b in zip(CHECKS, CHECKS[1:])),
            "The native damage, repair, archive and reopen checks are absent or out of order.")
    integer(result.get("explicit_chunk_requests"), 1, 2048, "Explicit exploration")
    world = mapping(result.get("world"), "World")
    require(type(world.get("seed")) is int and world["seed"] == seed, "Incorrect world seed.")
    frozen = identities(world.get("identities"), "Generated world plans")
    service = mapping(result.get("services"), "Native repair")
    reload = mapping(result.get("reload"), "Native reopen")
    facility_id = service.get("facility")
    require(type(facility_id) is str and 0 < len(facility_id) <= 256, "Missing workshop identity.")
    facilities = mapping(result.get("facilities"), "Generated facilities")
    facility = mapping(facilities.get(facility_id), "Generated workshop")
    require(facility.get("kind") == "WORKSHOP" and facility.get("complete") is True,
            "Repair must belong to a completed generated workshop.")
    point = service.get("position")
    bounds = facility.get("bounds")
    require(type(point) is list and len(point) == 3 and all(type(v) is int for v in point)
            and type(bounds) is list and len(bounds) == 6 and all(type(v) is int for v in bounds)
            and all(bounds[i] <= point[i] <= bounds[i+3] for i in range(3))
            and point[0] == bounds[0]+8 and point[2] == bounds[2]+2,
            "Damaged block is not the selected original workshop wall.")
    original = service.get("original")
    require(original == "Block{minecraft:light_blue_stained_glass}"
            and service.get("damaged") == "minecraft:air"
            and service.get("restored_block") == original
            and reload.get("restored_block") == original,
            "Original block, actual destruction and exact restoration must agree.")
    total = integer(service.get("original_blocks"), 1, 128, "Recorded original blocks")
    restored = integer(service.get("restored"), 1, total, "Actually restored blocks")
    require(type(service.get("cursor")) is int and service["cursor"] == total,
            "The native job did not reach the end of its original block list.")
    observed = integer(service.get("observed_cycle"), 0, 2**63-1, "Damage cycle")
    started = integer(service.get("started_cycle"), 0, 2**63-1, "Repair start cycle")
    ended = integer(service.get("final_cycle"), 0, 2**63-1, "Repair final cycle")
    require(observed < started <= ended, "Repair evidence predates the real native damage.")
    clock = mapping(service.get("repair_clock"), "Frozen native society clock")
    require(type(clock.get("interval")) is int and clock["interval"] == 24000,
            "The original native society day interval must remain 24000 game ticks.")
    native_cycle = integer(clock.get("initial_cycle"), 0, 2**63-1, "Initial native society cycle")
    last = integer(clock.get("last_simulation_tick"), 0, 2**63-1, "Native last simulation tick")
    entry = integer(clock.get("entry_tick"), 0, 2**63-1, "Natural-day entry tick")
    boundary = integer(clock.get("boundary_tick"), 0, 2**63-1, "Frozen next native society boundary")
    require(boundary == last+24000 and native_cycle == observed and last <= entry < boundary-600,
            "The damaged block must belong to the original frozen native day.")
    thresholds = [*range(1200,23400,1200),23400]
    samples = clock.get("checkpoints")
    require(type(samples) is list and len(samples) == len(thresholds)
            and all(type(tick) is int and max(entry,last+offset) <= tick < boundary
                    for offset,tick in zip(thresholds,samples))
            and all(a <= b for a,b in zip(samples,samples[1:])),
            "Natural game ticks must reach every original pre-damage checkpoint monotonically.")
    damage_tick = integer(service.get("damage_game_tick"), 0, 2**63-1, "Actual damage game tick")
    finish_tick = integer(service.get("repair_finish_tick"), 0, 2**63-1, "Actual completion game tick")
    finish_cycle = integer(service.get("repair_finish_cycle"), 0, 2**63-1, "Native completion cycle")
    finish_last = integer(service.get("repair_finish_last_simulation_tick"), 0, 2**63-1, "Actual next native simulation tick")
    require(samples[-1] <= damage_tick < boundary <= finish_last <= finish_tick
            and observed < started <= ended <= finish_cycle,
            "Damage and reconstruction must straddle the frozen native day, not an artificial clock advance.")
    job = canonical_uuid(service.get("repair_job"), "Native repair job")
    country = integer(service.get("country"), 0, 31, "Native country")
    city = integer(service.get("city"), 0, 255, "Native city")
    require(re.fullmatch(rf"f/{country}/{city}/workshop/[0-9]+", facility_id) is not None,
            "Repair country and city must match the original workshop identity.")
    player = canonical_uuid(service.get("player"), "Original observer")
    country_seed = service.get("history_seed")
    require(type(country_seed) is str and re.fullmatch(r"-?(0|[1-9][0-9]{0,18})", country_seed)
            and -(2**63) <= int(country_seed) < 2**63, "Invalid native chronology seed.")
    require(service.get("region") == named(f"huntersgates:history:country:v1:{country_seed}:{country}"),
            "Repair region does not match the native history country.")
    kind = "CITY_REPAIR_COMPLETED" if restored == total else "CITY_REPAIR_PARTIAL"
    start_id = named(f"huntersgates:history:city:v1:{job}:CITY_REPAIR_STARTED")
    end_id = named(f"huntersgates:history:city:v1:{job}:{kind}")
    require(service.get("started_id") == start_id and service.get("final_id") == end_id
            and service.get("final_kind") == kind and service.get("final_cause") == start_id,
            "Historical receipts are not derived from the actual native repair.")
    require(identities(reload.get("identities"), "Reopened world plans") == frozen
            and reload.get("repair_job") == job and reload.get("started_id") == start_id
            and reload.get("final_id") == end_id,
            "Reopen did not retain the exact world, repair and causal event identities.")
    require(canonical_uuid(reload.get("player"), "Reopened player") == player,
            "Reopen changed the original observer identity.")
    return {"source_commit": source, "seed": seed, "repair_job": job,
            "restored_blocks": restored, "original_blocks": total, "final_kind": kind,
            "same_world_reopen": True, "checks": len(checks)}


def verify(evidence, source, seed):
    evidence = Path(evidence)
    result = mapping(json.loads(_read_file(evidence / "result.json", 64, 2_000_000),
                                object_pairs_hook=_unique_object,
                                parse_constant=_invalid_constant), "Native generated-history report")
    facts = validate(result, source, seed)
    screenshots = mapping(result.get("screenshots"), "Original framebuffer captures")
    require(set(screenshots) == set(FRAMES), "Expected five exact original screenshots.")
    captures = [_capture(evidence, screenshots[name], name) for name in FRAMES]
    require(all(c["width"] >= 960 and c["height"] >= 540 for c in captures),
            "Original captures are below the native fixture resolution.")
    require(all(c.get("view") == "native gameplay" for c in captures[1:]),
            "Damage and repair images must be actual gameplay frames.")
    require(captures[1]["sha256"] != captures[2]["sha256"]
            and captures[2]["sha256"] != captures[3]["sha256"],
            "Damage evidence cannot reuse the original/restored framebuffer.")
    facts["screenshots"] = len(captures)
    return facts


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=EVIDENCE)
    parser.add_argument("--expected-source", default=os.environ.get("GITHUB_SHA"))
    parser.add_argument("--expected-seed", type=int, default=24)
    args = parser.parse_args()
    print(json.dumps(verify(args.evidence, args.expected_source, args.expected_seed), indent=2))
