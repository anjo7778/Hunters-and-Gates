#!/usr/bin/env python3
"""Verify actual same-Hunter Divine evidence and independently decode its original native saves.

The short entry gate proves a paid invalidation/abandon path only. The full gate additionally
requires original consumed fragments, earned trial facts, terminal receipts and conserved wards.
Neither JSON success flags nor a rehashed archive can replace those cross-owner relationships.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import shutil
import struct
import sys
import uuid
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parent))
import verify_god_acquisition as shared
from verify_offline_calendar_restart import NbtReader

ROOT = Path(__file__).resolve().parents[1]
FAMILY = "divine_energy"
KEY = "huntersgates_divine_evolution"
EXTRA_SOURCES = ("addon/gradle.properties", "tools/verify_npc_divine_journey.py",
                 "tests/test_npc_divine_journey_evidence.py", ".github/workflows/npc-divine-journey.yml")
ENTRY_CONTROLS = ("unrelated", "settings", "holder", "gate")
TEMPLATES = {
    "ABSOLUTE_BEING": ("slrdungeons:the_absolute_being", "slrdungeons:the_absolute_being_lair", "slrdungeons:that_which_made_them"),
    "RULERS_VIGIL": ("slrdungeons:the_rulers_vigil", "slrdungeons:the_rulers_vigil_lair", "slrdungeons:ashkariel_last_of_the_rulers"),
}
CAST = dict(identity="uuid", body="uuid", session="uuid", ability="str", catalogue_fingerprint="sha", policy_revision=4, paid_at=4, paid_fatigue=3)
ADMISSION = {**{k: "uuid" for k in ("hunter", "body", "cast_session", "player", "party", "gate", "instance", "boss")},
             **{k: "str" for k in ("dimension", "template", "dungeon", "room", "boss_type", "encounter", "marker")},
             "admitted_at": 4, "catalogue_fingerprint": "sha", "power_policy_revision": 4, "evolution_revision": 4}
DAMAGE = dict(cast=CAST, target="uuid", tick=4, health_before=6, health_after=6, altar_window_ticks=4)
SUPPORT = dict(cast=CAST, kind="str", recipient="uuid", aggressor="uuid", native_event="uuid", tick=4, available=6, contributed=6)
RECEIPT = dict(admission=ADMISSION, damage=[DAMAGE], support=SUPPORT, death_tick=4, drops_tick=4)
AUTHORITY = {**{k: "uuid" for k in ("partial_fragment", "complete_fragment")},
             **{k: 4 for k in ("partial_attuned_at", "partial_certified_at", "complete_attuned_at", "complete_certified_at")}}
TERMINAL = dict(schema=3, route_version=3, family="str", hunter="uuid", world_seed=4, authority=AUTHORITY,
                qualification=RECEIPT, ascension=RECEIPT)
require = shared.require


def identity(value) -> str:
    result = shared.exact_uuid(value, "native identity")
    require(uuid.UUID(result).int != 0, "Zero native identity")
    return result


def integer(value, minimum=0, maximum=2**63 - 1) -> int:
    require(type(value) is int and minimum <= value <= maximum, "Invalid native integer")
    return value


def finite(value, minimum=0.0) -> float:
    require(type(value) in (int, float) and math.isfinite(value) and value >= minimum, "Invalid native finite quantity")
    return float(value)


def bounded_list(value, low, high):
    require(type(value) is list and low <= len(value) <= high, "Missing or oversized native evidence list")
    return value


def exact(value, keys):
    require(type(value) is dict and set(value) == set(keys), "Unknown or missing native fields")


def json_read(path: Path) -> dict:
    def pairs(rows):
        result = {}
        for key, value in rows:
            require(key not in result, "Duplicate evidence JSON key")
            result[key] = value
        return result
    return json.loads(shared.bounded_bytes(path, 8 * 1024 * 1024), object_pairs_hook=pairs)


def typed(value, schema, types: dict, path=()):
    if type(schema) is dict:
        exact(value, schema); require(types.get(path) == 10, "Expected original compound tag")
        for key, child in schema.items(): typed(value[key], child, types, (*path, key))
    elif type(schema) is list:
        require(types.get(path) == 9, "Expected original list tag")
        for i, child in enumerate(bounded_list(value, 3, 3)): typed(child, schema[0], types, (*path, str(i)))
    elif type(schema) is str:
        require(types.get(path) == 8 and type(value) is str and 1 <= len(value) <= 160, "Expected bounded original string tag")
        if schema == "uuid": identity(value)
        if schema == "sha": require(re.fullmatch("[a-f0-9]{64}", value) is not None, "Invalid catalogue digest")
    else:
        require(types.get(path) == schema, "Native numeric tag type changed")
        if schema in (3, 4): integer(value, -(2**63) if path[-1] == "world_seed" else 0)
        else: finite(value)


def verify_terminal(value: dict, types: dict, path: tuple, hunter: str) -> dict:
    typed(value, TERMINAL, types, path)
    require(value["schema"] == value["route_version"] == 1 and value["family"] == FAMILY and value["hunter"] == hunter,
            "Unknown/foreign original Divine terminal record")
    prior = value["authority"]
    require(prior["partial_fragment"] != prior["complete_fragment"] and
            0 <= prior["partial_attuned_at"] < prior["partial_certified_at"] < prior["complete_attuned_at"] < prior["complete_certified_at"],
            "Original Complete Authority chronology or source custody is invalid")
    casts, wounds, instances, bosses = set(), set(), set(), set()
    earliest = prior["complete_certified_at"]; previous_revision = 0
    for name, template in (("qualification", "ABSOLUTE_BEING"), ("ascension", "RULERS_VIGIL")):
        receipt = value[name]; entry = receipt["admission"]; support = receipt["support"]
        require(entry["hunter"] == hunter and entry["template"] == template
                and (entry["dungeon"], entry["room"], entry["boss_type"]) == TEMPLATES[template]
                and entry["dimension"] == "sololeveling:dungeon_dimension_s"
                and earliest < entry["admitted_at"] < receipt["death_tick"] == receipt["drops_tick"]
                and receipt["death_tick"] - entry["admitted_at"] <= 24_000,
                "A terminal receipt is not a distinct later admitted original God encounter")
        require(entry["power_policy_revision"] >= previous_revision,
                "Later native admission precedes an earlier original payment revision")
        require(len({entry[k] for k in ("body", "player", "boss")}) == 3 and entry["instance"] not in instances and entry["boss"] not in bosses,
                "Terminal encounter reuses an original body/instance")
        for k in ("encounter", "marker"):
            require(re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", entry[k]) is not None, "Invalid native encounter/marker")
        instances.add(entry["instance"]); bosses.add(entry["boss"])
        previous = entry["admitted_at"]
        for hit in receipt["damage"]:
            require(hit["target"] == entry["boss"] and previous <= hit["tick"] <= receipt["death_tick"]
                    and hit["health_before"] > hit["health_after"] >= 0 and hit["altar_window_ticks"] > 0
                    and hit["cast"]["ability"] in ("divine_energy_1", "divine_energy_authority"),
                    "A paid offense is not actual positive current-boss HP loss inside its native altar window")
            previous = hit["tick"]
        require(support["kind"] == "HEAL" and support["cast"]["ability"] == "divine_energy_2"
                and support["recipient"] in (entry["body"], entry["player"]) and support["aggressor"] == entry["boss"]
                and 0 < support["contributed"] <= min(2, support["available"]) <= 8
                and support["native_event"] not in wounds,
                "Support is foreign, replayed or exceeds the original actual wound/heal budget")
        wounds.add(support["native_event"])
        for outcome in [*receipt["damage"], support]:
            cast = outcome["cast"]
            require(cast["identity"] not in casts and cast["body"] == entry["body"] and cast["session"] == entry["cast_session"]
                    and cast["catalogue_fingerprint"] == entry["catalogue_fingerprint"] and cast["policy_revision"] >= entry["power_policy_revision"]
                    and entry["admitted_at"] <= cast["paid_at"] <= outcome["tick"] <= receipt["death_tick"] and cast["paid_fatigue"] > 0,
                    "Missing distinct original payment, exact admission/session or useful outcome chronology")
            casts.add(cast["identity"])
        payments = [outcome["cast"] for outcome in [*receipt["damage"], support]]
        require(all(earlier_cast["paid_at"] >= later_cast["paid_at"]
                    or earlier_cast["policy_revision"] <= later_cast["policy_revision"]
                    for earlier_cast in payments for later_cast in payments),
                "Original policy revisions go backwards across distinct native payment ticks")
        previous_revision = max(cast["policy_revision"] for cast in payments)
        earliest = receipt["drops_tick"]
    return value


def payment(row: dict, hunter: str, seen: set[str], ability=None, body=None) -> dict:
    exact(row, ("id", "ability", "tick", "body", "holder", "paid", "kind", "policy_revision"))
    key = identity(row["id"]); identity(row["body"]); integer(row["tick"]); integer(row["paid"], 1, 2**31 - 1); integer(row["policy_revision"])
    require(key not in seen and row["holder"] == "NATIVE_HUNTER:" + hunter and row["kind"] == "MANAGED_FATIGUE"
            and row["ability"] in ("divine_energy_1", "divine_energy_2", "divine_energy_authority")
            and (ability is None or row["ability"] == ability) and (body is None or row["body"] == body),
            "Payment was replayed, foreign, borrowed or used the wrong original technique")
    seen.add(key); return row


def verify_ward(row: dict, hunter: str, seen: set[str], after: int) -> dict:
    for key in ("original_absorption_preserved", "exhausted_no_refresh", "friendly_denied", "zero_denied",
                "wrong_roster_denied", "disabled_no_bank", "observed_invalid_identity_cannot_revive"):
        require(row.get(key) is True, "Missing real native ward rejection/conservation control: " + key)
    payments = bounded_list(row.get("actual_paid_casts"), 3, 3)
    for cast in payments:
        payment(cast, hunter, seen, "divine_energy_authority")
        require(cast["tick"] > after, "Ward payment precedes earned native Ascension/reopen")
        after = cast["tick"]
    require(len({p["body"] for p in payments}) == 1, "Ward crosses an original current body without a new proof")
    rows = bounded_list(row.get("native_attacks"), 9, 16); total = 0.; purposes = set(); original = set(); full = partial = False
    for hit in rows:
        exact(hit, ("purpose", "tick", "patient", "original_attacker", "post_armor", "absorption_before", "absorption_after",
                    "actual_hp_loss", "ward_before", "ward_after", "extra_blocked"))
        identity(hit["patient"]); original.add(identity(hit["original_attacker"])); integer(hit["tick"])
        damage, absorption, left, hp, before, remaining, blocked = (finite(hit[k]) for k in (
            "post_armor", "absorption_before", "absorption_after", "actual_hp_loss", "ward_before", "ward_after", "extra_blocked"))
        require(damage > 0 and before <= 8 and remaining <= before and abs(before - remaining - blocked) < .0001
                and blocked <= max(0, damage - absorption) + .0001
                and abs(absorption - left - min(absorption, damage)) < .0001
                and abs(hp - max(0, damage - absorption - blocked)) < .0001, "Original native HP/absorption and finite ward debit do not conserve damage")
        purposes.add(hit["purpose"])
        if hit["purpose"] == "conserved_native_absorption_and_ward":
            require(payments[0]["tick"] <= hit["tick"] < payments[0]["tick"] + 160, "Ward outlives original payment")
            total += blocked; full |= absorption >= damage and blocked == 0; partial |= 0 < absorption < damage and blocked > 0
        else: require(blocked == 0 and hp > 0, "Negative native custody/disable/exhaustion attempt received a ward")
    require(purposes == {"conserved_native_absorption_and_ward", "exhausted_original_payment", "wrong_native_roster", "observed_disabled",
                         "restored_option_without_new_payment", "observed_companion_profile_replacement", "restored_same_id_without_new_payment"}
            and len(original) == 1 and full and partial and abs(total - 8) < .0001
            and abs(finite(row.get("aggregate_extra_hp_blocked")) - total) < .0001, "Incomplete or duplicated native ward acceptance")
    return row


def verify_transit(row: dict):
    """Check exact geometry, controlled placement, and separately witnessed native movement/landing."""
    value = row.get("native_transit")
    exact(value, {"schema", "instance", "player", "body", "rooms", "connections", "steps", "corridor_checks", "native_path_steps", "paths",
                  "connection_cells", "connection_only_cells", "reachable_connection_only", "native_connection_only_proved"})
    require(type(value["schema"]) is int and value["schema"] == 13 and value["instance"] == row["instance"]
            and value["body"] == row["body"], "Transit belongs to another native admission")
    require(identity(value["player"]) != identity(value["body"]), "The actual player and helper bodies must differ")

    def bounds(raw):
        bounded_list(raw, 6, 6)
        result = [integer(n, -30_000_000, 30_000_000) for n in raw]
        require(all(result[i] <= result[i + 3] for i in range(3)), "Inverted original transit volume")
        return result
    rooms = []
    for room in bounded_list(value["rooms"], 1, 512):
        exact(room, {"room", "structure", "bounds"})
        require(all(isinstance(room[k], str) and re.fullmatch(r"[a-z0-9_.:/-]{1,160}", room[k]) for k in ("room", "structure")),
                "Missing original placed room identity")
        rooms.append(bounds(room["bounds"]))
    connections = [bounds(b) for b in bounded_list(value["connections"], 1, 1024)]
    require(len(rooms) + len(connections) <= 128, "Reviewed native navigation exceeded its volume limit")

    def point(raw):
        bounded_list(raw, 3, 3)
        require(all(type(n) in (int, float) and math.isfinite(n) and -30_000_000 <= n <= 30_000_000 for n in raw),
                "Invalid native navigation coordinate")
        return raw
    def inside(p, boxes): return any(all(b[i] <= p[i] < b[i + 3] + 1 for i in range(3)) for b in boxes)
    cells = set()
    for box in connections:
        require(math.prod(box[i + 3] - box[i] + 1 for i in range(3)) <= 65_536, "Native connection coverage exceeded its cell bound")
        for x in range(box[0], box[3] + 1):
            for y in range(box[1], box[4] + 1):
                for z in range(box[2], box[5] + 1):
                    cells.add((x, y, z))
                    require(len(cells) <= 65_536, "Native connection union exceeded its cell bound")
    only_cells = sum(not inside([coordinate + .5 for coordinate in cell], rooms) for cell in cells)
    require(integer(value["connection_cells"], 1, 65_536) == len(cells)
            and integer(value["connection_only_cells"], 0, 65_536) == only_cells,
            "Reported native connection overlap differs from the original bounds")
    require(type(value["reachable_connection_only"]) is bool and type(value["native_connection_only_proved"]) is bool,
            "Missing explicit connection-only proof scope")

    def covered(a, b):
        intervals = []
        for volume in rooms + connections:
            low, high = 0.0, 1.0
            for axis in range(3):
                delta = b[axis] - a[axis]
                if delta == 0:
                    if not volume[axis] <= a[axis] < volume[axis + 3] + 1: break
                else:
                    enter, leave = sorted(((volume[axis] - a[axis]) / delta, (volume[axis + 3] + 1 - a[axis]) / delta))
                    low, high = max(low, enter), min(high, leave)
                    if low >= high: break
            else: intervals.append((low, high))
        through = 0.0
        for low, high in sorted(intervals):
            if low > through: return False
            through = max(through, high)
            if through >= 1: return True
        return False

    def equal(a, b): return all(abs(a[i] - b[i]) <= 1.0e-7 for i in range(len(a)))
    readiness_keys = {"tick", "chunk", "block_loaded", "forced", "entities_loaded", "position_ticking"}
    def readiness(observed, target, tick, *, movement=False, loaded=True, extra=()):
        exact(observed, readiness_keys | set(extra))
        require(integer(observed["tick"]) == tick and type(observed["chunk"]) is list and len(observed["chunk"]) == 2
                and [integer(n, -1_875_000, 1_875_000) for n in observed["chunk"]]
                    == [math.floor(target[axis]) // 16 for axis in (0, 2)],
                "Native chunk readiness belongs to another position or tick")
        require(all(type(observed[key]) is bool for key in ("block_loaded", "forced", "entities_loaded", "position_ticking")),
                "Missing actual native chunk readiness predicates")
        if loaded: require(observed["block_loaded"] and observed["forced"], "The original requested block chunk was not loaded and retained")
        if movement: require(observed["entities_loaded"] and observed["position_ticking"],
                             "A future path query was substituted for actual movement-node readiness")
    def shape_boxes(raw):
        result = bounded_list(raw, 0, 128)
        for box in result:
            bounded_list(box, 6, 6)
            point(box[:3]); point(box[3:])
            require(all(box[i] < box[i + 3] for i in range(3)), "Invalid native collision-shape box")
        return result
    def supports(body, allowed, box):
        support = body["support"]
        base = {"owner", "entity", "context", "probe", "present", "intersects_probe"}
        require(type(support) is dict and type(support.get("present")) is bool and type(support.get("intersects_probe")) is bool,
                "Missing actual original support outcome")
        exact(support, base | ({"block_position", "block", "block_state", "collision_shape"} if support["present"] else set()))
        require(support["owner"] == "net.minecraft.world.level.CollisionGetter.findSupportingBlock"
                and identity(support["entity"]) == body["id"]
                and support["context"] == "net.minecraft.world.phys.shapes.CollisionContext.of(entity)",
                "The original candidate supporting-block query found no actual support")
        probe = shape_boxes([support["probe"]])[0]
        moved = [box[index] + allowed[index % 3] for index in range(6)]
        expected_probe = [moved[0], moved[1] - 1.0e-6, moved[2], moved[3], moved[1], moved[5]]
        require(all(abs(probe[i] - expected_probe[i]) <= 1.0e-8 for i in range(6)),
                "Supporting-block probe is not the original slab beneath the actual resolved box")
        if not support["present"]:
            require(not support["intersects_probe"], "Absent original support cannot intersect the feet slab")
            return False
        position = bounded_list(support["block_position"], 3, 3)
        for coordinate in position: integer(coordinate, -30_000_000, 30_000_000)
        block = support["block"]; state = support["block_state"]
        require(type(block) is str and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", block)
                and block not in ("minecraft:air", "minecraft:cave_air", "minecraft:void_air")
                and type(state) is str and len(state) <= 512 and (state == "Block{" + block + "}"
                    or state.startswith("Block{" + block + "}[") and state.endswith("]")),
                "Missing actual original support block and state")
        support_shapes = shape_boxes(support["collision_shape"])
        intersects = any(all(probe[i] < shape[i + 3] and shape[i] < probe[i + 3] for i in range(3)) for shape in support_shapes)
        require(support["intersects_probe"] is intersects,
                "Recorded native support shape does not intersect the exact feet slab")
        return intersects

    def ground(observed, coarse):
        exact(observed, {"owner", "floor_owner", "body", "navigation_class", "coarse_node", "cell", "below", "block", "block_state",
                         "below_air", "collision_shape", "shape_context", "returned_y", "target", "read_only"})
        require(observed["owner"] == "net.minecraft.world.entity.ai.navigation.PathNavigation.getGroundY"
                and observed["floor_owner"] == "net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getFloorLevel"
                and observed["body"] == value["body"] and observed["coarse_node"] == coarse and observed["read_only"] is True
                and observed["shape_context"] == "BlockState.getCollisionShape(BlockGetter,BlockPos)",
                "Physical floor was not returned by the original navigation owner for this native node")
        require(type(observed["navigation_class"]) is str and re.fullmatch(r"[A-Za-z0-9_.$]{1,256}", observed["navigation_class"]),
                "Missing original native navigation class")
        cell = [math.floor(v) for v in coarse]; below = [cell[0], cell[1] - 1, cell[2]]
        require(observed["cell"] == cell and observed["below"] == below, "Original ground query substituted another block cell")
        block, block_state = observed["block"], observed["block_state"]
        require(type(block) is str and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", block)
                and type(block_state) is str and len(block_state) <= 512 and (block_state == "Block{" + block + "}"
                    or block_state.startswith("Block{" + block + "}[") and block_state.endswith("]")),
                "Missing original navigation floor block/state")
        boxes = shape_boxes(observed["collision_shape"])
        air = block in ("minecraft:air", "minecraft:cave_air", "minecraft:void_air")
        require(type(observed["below_air"]) is bool and observed["below_air"] is air and (not air or not boxes),
                "Native air fallback contradicts the original floor block and shape")
        expected_y = coarse[1] if air else max((box[4] for box in boxes), default=below[1])
        y = finite(observed["returned_y"], -30_000_000); target = point(observed["target"])
        require(abs(y - expected_y) <= 1.0e-8 and abs(y - coarse[1]) < 1
                and equal(target, [coarse[0], y, coarse[2]]),
                "Physical target invented a Y adjustment instead of the original native ground-height result")
        require(inside(target, rooms + connections), "Original physical floor leaves the recorded native instance")
        return target

    def request_for(body, before, coarse, target, *, horizontal=False):
        climb = target[1] > before[1] + 1.0e-7
        basis = "horizontal_original_input" if horizontal else "horizontal_original_step" if climb else "native_ground_target"
        expected = [target[i] - before[i] for i in range(3)]
        if climb or horizontal: expected[1] = 0
        require(body["request_basis"] == basis and equal(point(body["request"]), expected),
                "Native requested/resolved displacement does not follow the original physical target/input basis")
        return expected

    def motion(step):
        observed = step["motion"]
        if observed.get("movement_scope") == "native_movement_then_tick_settlement":
            settlement(step); return
        exact(observed, {"owner", "coarse_node", "ground", "player", "body", "same_horizontal_node", "same_resolved_feet",
                         "within_original_step", "original_sturdy_floor", "original_supported", "movement_scope", "refusal"})
        coarse = point(step["coarse_node"]); target = ground(observed["ground"], coarse)
        require(observed["owner"] == "net.minecraft.world.entity.Entity.collide" and observed["coarse_node"] == coarse
                and observed["movement_scope"] == "controlled_placement_after_native_collision"
                and type(observed["original_sturdy_floor"]) is bool and observed["original_sturdy_floor"] is step["native_sturdy_floor"]
                and observed["refusal"] == "none" and all(observed[key] is True for key in
                    ("same_horizontal_node", "same_resolved_feet", "within_original_step", "original_supported")),
                "Movement lacks an accepted original collision calculation")
        for key in ("player", "body"):
            body = observed[key]
            exact(body, {"id", "before", "box", "request", "request_basis", "on_ground", "max_up_step", "calculated", "allowed", "resolved",
                         "raw_block_shapes", "raw_entity_shapes", "resolved_block_shapes", "resolved_entity_shapes",
                         "sweep_block_shapes", "sweep_entity_shapes", "raw_no_collision", "resolved_no_collision",
                         "raw_block_clear", "raw_entity_clear", "resolved_block_clear", "resolved_entity_clear", "read_only",
                         "coarse_vertical_delta", "physical_vertical_delta", "additional_step_height", "support"})
            require(identity(body["id"]) == value[key], "Native movement observation substituted another body")
            before, request, allowed, resolved = (point(body[name]) for name in ("before", "request", "allowed", "resolved"))
            if key == "player": require(before == step["from"], "Player collision input differs from the actual measured start")
            require(body["calculated"] is True and body["read_only"] is True and type(body["on_ground"]) is bool,
                    "Native movement state was changed or its actual grounded state was omitted")
            height = finite(body["max_up_step"])
            request_for(body, before, coarse, target)
            require(height <= 4
                    and equal(resolved, [before[i] + allowed[i] for i in range(3)]) and equal(resolved, step["to"])
                    and sum(n * n for n in request) <= 16.000001 and sum(n * n for n in allowed) <= 16.000001,
                    "Native requested/resolved displacement is inconsistent or exceeds the original finite fixture bound")
            require(abs(resolved[0] - coarse[0]) <= 1.0e-7 and abs(resolved[2] - coarse[2]) <= 1.0e-7
                    and resolved[1] + 1.0e-7 >= target[1]
                    and (allowed[1] <= max(0, request[1]) + 1.0e-7 or allowed[1] <= height + 1.0e-7),
                    "Resolved feet do not belong to the exact coarse node and actual step limit")
            require(resolved[1] - target[1] <= max(0, allowed[1]) + 1.0e-7
                    or 1.0e-7 < allowed[1] <= height + 1.0e-7,
                    "A supported higher endpoint cannot consume a lower original physical target without an actual upward step")
            require(abs(finite(body["coarse_vertical_delta"], -4) - (coarse[1] - before[1])) <= 1.0e-7
                    and abs(finite(body["physical_vertical_delta"], -4) - (target[1] - before[1])) <= 1.0e-7
                    and abs(finite(body["additional_step_height"], -1.0e-7) - (resolved[1] - target[1])) <= 1.0e-7,
                    "Coarse path elevation was confused with an extra native collision step")
            box = shape_boxes([body["box"]])[0]
            require(abs(box[1] - before[1]) <= 1.0e-7 and box[0] <= before[0] <= box[3] and box[2] <= before[2] <= box[5],
                    "Native collision box is detached from the actual body position")
            shapes = {name: shape_boxes(body[name]) for name in
                      ("raw_block_shapes", "raw_entity_shapes", "resolved_block_shapes", "resolved_entity_shapes",
                       "sweep_block_shapes", "sweep_entity_shapes")}
            for position in ("raw", "resolved"):
                for kind in ("block", "entity"):
                    require(body[position + "_" + kind + "_clear"] is (not shapes[position + "_" + kind + "_shapes"]),
                            "Native collider predicates disagree with the diagnostic shape queries")
                require(type(body[position + "_no_collision"]) is bool,
                        "Missing original block/entity/world-border collision decision")
                if body[position + "_no_collision"]:
                    require(not shapes[position + "_block_shapes"] and not shapes[position + "_entity_shapes"],
                            "Original noCollision contradicts its actual local colliders")
            require(body["resolved_no_collision"] is True, "Resolved placement still collides under the original native owner")
            require(supports(body, allowed, box), "The original candidate supporting-block query found no actual support")
            if allowed[1] > max(0.0, request[1]) + 1.0e-7:
                require(height > 0 and (body["on_ground"] or request[1] < 0 and abs(allowed[1] - request[1]) > 1.0e-7),
                        "Step-up lacks the original grounded or actual clipped-downward prerequisite")
                require(any(abs(shape[4] - resolved[1]) <= 1.0e-7 for shape in
                            shapes["sweep_block_shapes"] + shapes["sweep_entity_shapes"]),
                        "Raised feet have no corresponding observed native collision-shape surface")

    def collision_body(body, key, before, coarse, target, *, horizontal=False):
        initial = {"id", "before", "box", "request", "request_basis", "on_ground", "max_up_step", "calculated"}
        calculated = {"allowed", "resolved", "coarse_vertical_delta", "physical_vertical_delta", "additional_step_height", "support", "read_only",
                      "raw_block_shapes", "raw_entity_shapes", "resolved_block_shapes", "resolved_entity_shapes",
                      "sweep_block_shapes", "sweep_entity_shapes", "raw_no_collision", "resolved_no_collision",
                      "raw_block_clear", "raw_entity_clear", "resolved_block_clear", "resolved_entity_clear"}
        require(type(body) is dict and type(body.get("calculated")) is bool, "Missing rejected native calculation outcome")
        exact(body, initial | (calculated if body["calculated"] else set()))
        require(identity(body["id"]) == value[key] and point(body["before"]) == before
                and type(body["on_ground"]) is bool, "Candidate search changed an original body between queries")
        request = point(body["request"]); height = finite(body["max_up_step"])
        request_for(body, before, coarse, target, horizontal=horizontal)
        require(body["calculated"] is (height <= 4 and sum(v * v for v in request) <= 16.000001),
                "Rejected candidate bypassed the original collision calculation bound")
        box = shape_boxes([body["box"]])[0]
        require(abs(box[1] - before[1]) <= 1.0e-7 and box[0] <= before[0] <= box[3]
                and box[2] <= before[2] <= box[5], "Rejected candidate box is detached from its actual body")
        if not body["calculated"]:
            return dict(bounded=False, clear=False, supported=False, height=height)
        allowed, resolved = point(body["allowed"]), point(body["resolved"])
        require(body["read_only"] is True and equal(resolved, [before[i] + allowed[i] for i in range(3)])
                and abs(finite(body["coarse_vertical_delta"], -4) - (coarse[1] - before[1])) <= 1.0e-7
                and abs(finite(body["physical_vertical_delta"], -4) - (target[1] - before[1])) <= 1.0e-7
                and abs(finite(body["additional_step_height"], -4) - (resolved[1] - target[1])) <= 1.0e-7,
                "Rejected candidate changed state or its actual native displacement")
        shapes = {name: shape_boxes(body[name]) for name in
                  ("raw_block_shapes", "raw_entity_shapes", "resolved_block_shapes", "resolved_entity_shapes",
                   "sweep_block_shapes", "sweep_entity_shapes")}
        for position in ("raw", "resolved"):
            require(type(body[position + "_no_collision"]) is bool, "Missing rejected native collision decision")
            for kind in ("block", "entity"):
                require(body[position + "_" + kind + "_clear"] is (not shapes[position + "_" + kind + "_shapes"]),
                        "Rejected candidate collider predicates disagree with their observations")
            if body[position + "_no_collision"]:
                require(not shapes[position + "_block_shapes"] and not shapes[position + "_entity_shapes"],
                        "Rejected candidate noCollision contradicts its actual colliders")
        return dict(bounded=sum(v * v for v in allowed) <= 16.000001, clear=body["resolved_no_collision"],
                         supported=supports(body, allowed, box), height=height, resolved=resolved, allowed=allowed,
                         step_fits=allowed[1] <= max(0, request[1]) + 1.0e-7 or allowed[1] <= height + 1.0e-7)

    def rejected_motion(observed, coarse, starts):
        exact(observed, {"owner", "coarse_node", "ground", "player", "body", "same_horizontal_node", "same_resolved_feet",
                         "within_original_step", "original_sturdy_floor", "original_supported", "movement_scope", "refusal"})
        require(observed["owner"] == "net.minecraft.world.entity.Entity.collide" and observed["coarse_node"] == coarse
                and observed["movement_scope"] == "controlled_placement_after_native_collision"
                and type(observed["original_sturdy_floor"]) is bool, "Rejected candidate lost its actual collision owner")
        target = ground(observed["ground"], coarse)
        data = {key: collision_body(observed[key], key, starts[key], coarse, target) for key in ("player", "body")}
        bounded = all(v["bounded"] for v in data.values())
        horizontal = bounded and all(abs(v["resolved"][i] - coarse[i]) < 1.0e-7 for v in data.values() for i in (0, 2))
        same = bounded and sum((data["player"]["resolved"][i] - data["body"]["resolved"][i]) ** 2 for i in range(3)) < 1.0e-14
        within = bounded and all(v["resolved"][1] + 1.0e-7 >= target[1] and v["step_fits"] for v in data.values())
        supported_height = bounded and all(v["resolved"][1] - target[1] <= max(0, v["allowed"][1]) + 1.0e-7
                                           or 1.0e-7 < v["allowed"][1] <= v["height"] + 1.0e-7
                                           for v in data.values())
        supported = all(v["supported"] for v in data.values()); clear = all(v["clear"] for v in data.values())
        expected = ("native_motion_bound" if not bounded else "native_motion_short_of_node" if not horizontal
                    else "native_bodies_resolve_different_feet" if not same else "native_feet_exceed_original_step" if not within
                    else "original_support_absent" if not supported else "resolved_native_collision" if not clear
                    else "native_supported_feet_above_target" if not supported_height else "none")
        require(all(observed[key] is actual for key, actual in (("same_horizontal_node", horizontal), ("same_resolved_feet", same),
                    ("within_original_step", within), ("original_supported", supported)))
                and observed["refusal"] == expected, "Rejected candidate reason contradicts its original native calculation")
        return expected, data

    def support_covers_footprint(item):
        support = item["support"]
        if item["supported"] is not True: return False
        remaining = [shape_boxes([support["probe"]])[0]]
        for cover in shape_boxes(support["collision_shape"]):
            next_remaining = []
            for box in remaining:
                lo = [max(box[i], cover[i]) for i in range(3)]
                hi = [min(box[i + 3], cover[i + 3]) for i in range(3)]
                if any(lo[i] >= hi[i] for i in range(3)):
                    next_remaining.append(box); continue
                core = list(box)
                for axis in range(3):
                    if core[axis] < lo[axis]:
                        piece = list(core); piece[axis + 3] = lo[axis]; next_remaining.append(piece); core[axis] = lo[axis]
                    if core[axis + 3] > hi[axis]:
                        piece = list(core); piece[axis] = hi[axis]; next_remaining.append(piece); core[axis + 3] = hi[axis]
            require(len(next_remaining) <= 4096, "Native supporting-shape coverage exceeded the bounded independent geometry check")
            remaining = next_remaining
            if not remaining: return True
        return not remaining

    def settlement(step):
        observed = step["motion"]; coarse = point(step["coarse_node"])
        mode = observed.get("mode"); hopping = mode == "obstacle_hop"
        exact(observed, {"movement_scope", "coarse_node", "physical_target", "mode", "body_modes", "max_jump_inputs_per_body", "jump_input_counts",
                         "started_tick", "started_server_tick", "max_ticks", "initial_collision", "initial",
                         "frames", "terminal", "complete", "waiting", "refusal"} | ({"obstacle_hop"} if hopping else set()))
        started = integer(observed["started_tick"])
        require(observed["movement_scope"] == "native_movement_then_tick_settlement" and observed["coarse_node"] == coarse
                and observed["max_ticks"] == 32 and observed["complete"] is True and observed["waiting"] == "landed"
                and observed["refusal"] == ""
                and started < step["tick"] <= started + 32, "An in-flight or timed-out operation cannot complete a native node")
        require(type(observed["max_jump_inputs_per_body"]) is int and observed["max_jump_inputs_per_body"] == 3,
                "The per-body original jump input cap cannot be extended")
        collision = observed["initial_collision"]
        starts = {"player": step["from"], "body": collision["body"]["before"]}
        reason, calculations = rejected_motion(collision, coarse, starts)
        target = ground(collision["ground"], coarse); mode = observed["mode"]
        require(mode in ("ascent", "descent", "obstacle_hop") and observed["physical_target"] == target
                and collision["original_sturdy_floor"] is step["native_sturdy_floor"],
                "Native settlement changed its original physical target or movement mode")
        require(reason != "none", "Native settlement silently replaced an already successful original step")
        require(reason in ("original_support_absent", "native_bodies_resolve_different_feet", "native_motion_short_of_node"),
                "Native settlement cannot bypass a hard original collision or bounds refusal")
        modes = observed["body_modes"]; exact(modes, {"player", "body"})
        for key in ("player", "body"):
            direction = "ascent" if target[1] > starts[key][1] + 1.0e-7 else "descent" if target[1] < starts[key][1] - 1.0e-7 else "level"
            require(modes[key] == ("hop" if hopping else direction) and (not hopping or direction == "level"),
                    "A body borrowed another body's initial height or directional obligation")
            item = collision[key]; resolved = calculations[key]["resolved"]
            require(item["resolved_no_collision"] is True, "Settlement bypassed a blocked original destination")
            if hopping:
                require(item["on_ground"] is True and item["request_basis"] == "native_ground_target" and item["raw_no_collision"] is True,
                        "Obstacle hop lost its genuinely grounded same-height takeoff or clear landing")
            elif direction == "ascent":
                require(item["on_ground"] is True and item["request_basis"] == "horizontal_original_step",
                        "A native ascent requires its own genuine grounded start and original horizontal step")
            else:
                require(item["request_basis"] == "native_ground_target" and item["raw_no_collision"] is True
                        and all(abs(resolved[i] - target[i]) < 1.0e-7 for i in (0, 2))
                        and item["allowed"][1] <= 1.0e-7 and resolved[1] + 1.0e-7 >= target[1]
                        and (direction != "level" or equal(resolved, target)),
                        "Settlement invented a vertical nudge or bypassed a blocked original destination")
        require(hopping and all(v == "hop" for v in modes.values())
                or mode in modes.values() and all(v in (mode, "level") for v in modes.values()),
                "Opposite-direction or level-only observations cannot invent a pending native leg")

        def leg(a, b):
            require(sum((a[i] - b[i]) ** 2 for i in range(3)) <= 16.000001 and inside(a, rooms + connections)
                    and inside(b, rooms + connections) and covered(a, b),
                    "Native movement/physics escaped its original loaded four-block geometry leg")
        def state(item, key, *, actual=True):
            exact(item, {"id", "dimension", "origin", "position", "box", "velocity", "on_ground", "entity_tick", "max_up_step",
                         "block_shapes", "entity_shapes", "no_collision", "supported", "support", "block_loaded", "position_ticking", "entities_loaded"})
            require(identity(item["id"]) == value[key] and item["dimension"] == "sololeveling:dungeon_dimension_s",
                    "Native physics observation substituted another body or dimension")
            origin, position = point(item["origin"]), point(item["position"]); point(item["velocity"])
            require(not actual or equal(origin, position), "A hypothetical placement was presented as actual native physics")
            require(inside(position, rooms + connections) and type(item["on_ground"]) is bool
                    and integer(item["entity_tick"]) >= 0 and finite(item["max_up_step"]) <= 4,
                    "Native physics lost its actual state or original instance membership")
            require(all(item[key] is True for key in ("block_loaded", "position_ticking", "entities_loaded")),
                    "An in-flight native movement relied on an unticking or unloaded position")
            box = shape_boxes([item["box"]])[0]
            require(abs(box[1] - position[1]) <= 1.0e-7 and box[0] <= position[0] <= box[3]
                    and box[2] <= position[2] <= box[5], "Native landing box is detached from its actual feet")
            blocks, entities = shape_boxes(item["block_shapes"]), shape_boxes(item["entity_shapes"])
            require(item["no_collision"] is True and not blocks and not entities,
                    "An actual native movement position collides with its recorded shapes")
            supported = supports(item, [0, 0, 0], box)
            require(item["supported"] is supported, "Native landing support flag contradicts its actual supporting shape")
            return position
        def packet(item, expected_start, expected_end, expected_ground, basis, teleport):
            exact(item, {"owner", "basis", "before", "position", "on_ground", "teleport", "called", "returned", "accepted", "after"})
            require(item["owner"] == "net.minecraft.server.network.ServerGamePacketListenerImpl.handleMovePlayer"
                    and item["basis"] == basis and all(item[key] is True for key in ("called", "returned", "accepted"))
                    and integer(item["teleport"]) == teleport and item["on_ground"] is expected_ground,
                    "Native movement lacks its exact accepted original packet or observed grounded source")
            before, after = state(item["before"], "player"), state(item["after"], "player")
            require(equal(before, expected_start) and equal(point(item["position"]), expected_end)
                    and equal(after, expected_end) and item["after"]["on_ground"] is expected_ground,
                    "A correction/rejected packet was relabeled as the observed native result")
            leg(before, after)
        def player_alignment(item, prior, native_post, teleport, just_jumped=False):
            exact(item, {"before", "desired", "collision", "deferred_vertical_step", "deferred_after_jump", "target", "request", "on_ground", "called", "packet", "after"})
            before, after = state(item["before"], "player"), state(item["after"], "player")
            desired = point(item["desired"])
            require(equal(desired, [target[0], before[1], target[2]]),
                    "Player horizontal input names a different original native column or height")
            calculation = item["collision"]
            result = collision_body(calculation, "player", before, desired, desired, horizontal=True)
            require(result["bounded"] and result["clear"] and equal(calculation["box"], item["before"]["box"])
                    and calculation["on_ground"] is item["before"]["on_ground"]
                    and calculation["max_up_step"] == item["before"]["max_up_step"],
                    "Horizontal packet input lost its actual original collision context")
            deferred = abs(calculation["allowed"][1]) > 1.0e-7
            require(type(item["deferred_after_jump"]) is bool and item["deferred_after_jump"] is just_jumped,
                    "Player alignment invented or omitted the separately witnessed post-jump wait")
            chosen = before if deferred or just_jumped else result["resolved"]
            require(type(item["deferred_vertical_step"]) is bool and item["deferred_vertical_step"] is deferred
                    and (modes["player"] in ("ascent", "hop") or not deferred and equal(chosen, desired)),
                    "A native horizontal step was converted into artificial vertical input")
            query = item["target"]; destination = state(query, "player", actual=False); request = point(item["request"])
            require(item["before"] == prior and equal(query["origin"], before),
                    "Player alignment lost the actually accepted native result or its supporting context")
            require(equal(destination, chosen) and destination[1] == before[1]
                    and equal(request, [destination[i] - before[i] for i in range(3)]) and request[1] == 0,
                    "Player alignment invented a vertical correction or left the selected native column")
            translated = [item["before"]["box"][i] + destination[i % 3] - before[i % 3] for i in range(6)]
            require(equal(query["box"], translated), "Player alignment changed the actual native support footprint")
            grounded = native_post["on_ground"] and query["supported"]
            require(type(item["on_ground"]) is bool and item["on_ground"] is grounded,
                    "Player alignment promoted airborne physics or absent support into grounded input")
            called = before != destination
            require(type(item["called"]) is bool and item["called"] is called,
                    "Player alignment omitted its genuine nonzero original movement packet")
            if called:
                packet(item["packet"], before, destination, grounded, "bounded_horizontal_input_after_native_tick", teleport)
                require(item["packet"]["before"] == item["before"] and item["packet"]["after"] == item["after"],
                        "Player alignment snapshot differs from its actually accepted packet")
            else:
                require(item["packet"] == {} and item["before"] == item["after"],
                        "Uncalled player alignment changed native state or invented input")
            require(equal(after, destination) and after[1] == before[1],
                    "The horizontal player input did not retain the exact measured fall height")
            leg(before, after)
            return before, after

        def body_move(item, just_jumped=False):
            exact(item, {"owner", "mover", "deferred_after_jump", "before", "request", "called", "after", "reached_column"})
            require(item["owner"] == "net.minecraft.world.entity.Entity.move" and item["mover"] == "SELF",
                    "Helper movement bypassed its original native owner")
            before, after = state(item["before"], "body"), state(item["after"], "body"); request = point(item["request"])
            require(type(item["deferred_after_jump"]) is bool and item["deferred_after_jump"] is just_jumped,
                    "Helper alignment invented or omitted the separately witnessed post-jump wait")
            expected_request = [0, 0, 0] if just_jumped else [target[0] - before[0], 0, target[2] - before[2]]
            require(equal(request, expected_request)
                    and item["called"] is (sum(v * v for v in request) > 1.0e-14)
                    and all(min(before[i], target[i]) - 1.0e-7 <= after[i] <= max(before[i], target[i]) + 1.0e-7 for i in (0, 2))
                    and -1.0e-7 <= after[1] - before[1] <= item["before"]["max_up_step"] + 1.0e-7,
                    "Helper alignment invented a vertical displacement or omitted the actual native move")
            reached = all(abs(after[i] - target[i]) < 1.0e-7 for i in (0, 2))
            require(type(item["reached_column"]) is bool and item["reached_column"] is reached and (modes["body"] in ("ascent", "hop") or reached),
                    "Helper alignment falsely claimed the selected original column")
            if not item["called"]: require(item["before"] == item["after"], "Uncalled native movement changed its body")
            leg(before, after); return before, after

        def native_jump(jump, key, before, number):
            extra = {"jump_stat_before", "jump_stat_after", "exhaustion_before", "exhaustion_after"} if key == "player" else {"control_class"}
            exact(jump, {"owner", "input_number", "before", "called", "after", "native_jump_delay_before", "native_jump_delay_after",
                         "native_jumping_before", "native_jumping_after"} | extra)
            owner = "net.minecraft.world.entity.player.Player.jumpFromGround" if key == "player" else "net.minecraft.world.entity.ai.control.JumpControl.jump"
            require(jump["owner"] == owner and jump["called"] is True and jump["before"] == before
                    and integer(jump["input_number"], 1, 3) == number
                    and jump["before"]["on_ground"] is True and jump["before"]["supported"] is True
                    and equal(state(jump["after"], key), before["position"]) and jump["after"]["on_ground"] is True
                    and jump["before"]["entity_tick"] == jump["after"]["entity_tick"],
                    "Native ascent lacks one original grounded jump input without a feet adjustment")
            for phase in ("before", "after"):
                integer(jump["native_jump_delay_" + phase], 0, 2**31 - 1)
                require(type(jump["native_jumping_" + phase]) is bool, "Original jump state lost its native boolean type")
            if key == "player":
                require(integer(jump["jump_stat_after"], 1, 2**31 - 1) == integer(jump["jump_stat_before"], 0, 2**31 - 2) + 1
                        and finite(jump["after"]["velocity"][1]) > 0,
                        "Original player jump did not own its statistic and positive motion")
                require(0 <= finite(jump["exhaustion_before"]) <= finite(jump["exhaustion_after"]) <= 40,
                        "Original jump exhaustion was reset or fabricated")
            else:
                require(type(jump["control_class"]) is str and re.fullmatch(r"[A-Za-z0-9_.$]{1,256}", jump["control_class"])
                        and jump["after"] == jump["before"], "Helper jump request invented physics before its native tick")
            return jump["after"]

        def new_arc(jump, tick, server_tick):
            return dict(input_number=jump["input_number"], tick=tick, server_tick=server_tick,
                        entity_tick=jump["before"]["entity_tick"], origin=list(jump["before"]["position"]), rise=None, landing=None)

        initial = observed["initial"]
        fields = {"tick", "server_tick", "teleport", "player_before", "body_before", "target_player", "target_body", "player_after", "body_after"}
        for key in ("player", "body"):
            fields |= {key + "_jump"} if modes[key] in ("ascent", "hop") else {"horizontal_" + key, "horizontal_collision_" + key}
        if modes["player"] not in ("ascent", "hop"): fields |= {"packet", "player_initial_called"}
        if modes["body"] not in ("ascent", "hop"): fields |= {"body_move"}
        exact(initial, fields)
        started_server = integer(observed["started_server_tick"])
        require(integer(initial["tick"]) == started and integer(initial["server_tick"]) == started_server,
                "Pending native movement changed its original admission tick")
        teleport = integer(initial["teleport"])
        for key in ("player", "body"):
            original = initial[key + "_before"]
            require(equal(state(original, key), starts[key]) and original["supported"] is True,
                    "Native descent did not begin on actual original support")
            require(equal(original["box"], collision[key]["box"]) and original["on_ground"] is collision[key]["on_ground"]
                    and original["max_up_step"] == collision[key]["max_up_step"],
                    "Initial native body state differs from the unchanged original collision observation")
            require(equal(state(initial["target_" + key], key, actual=False), target)
                    and initial["target_" + key]["supported"] is True,
                    "The selected original physical node has no actual supporting shape")
            labels = ("target_",) if modes[key] in ("ascent", "hop") else ("target_", "horizontal_")
            for label in labels:
                query = initial[label + key]
                state(query, key, actual=False)
                translated = [original["box"][index] + query["position"][index % 3] - starts[key][index % 3] for index in range(6)]
                require(equal(query["origin"], starts[key]) and equal(query["box"], translated),
                        "Hypothetical support query changed the actual native body context or footprint")
            leg(starts[key], target)
            after = initial[key + "_after"]; state(after, key)
            if modes[key] in ("ascent", "hop"):
                jump = initial[key + "_jump"]
                native_jump(jump, key, original, 1)
                require(after == jump["after"], "Native ascent lacks one original grounded jump input without a feet adjustment")
            else:
                desired = [target[0], starts[key][1], target[2]]
                query = initial["horizontal_" + key]; calculation = initial["horizontal_collision_" + key]
                original_result = collision_body(calculation, key, starts[key], desired, desired, horizontal=True)
                require(original_result["bounded"] and original_result["clear"] and abs(original_result["allowed"][1]) <= 1.0e-7
                        and equal(original_result["resolved"], desired) and equal(query["position"], desired)
                        and equal(calculation["box"], original["box"]) and calculation["on_ground"] is original["on_ground"]
                        and calculation["max_up_step"] == original["max_up_step"],
                        "Each initial horizontal input must preserve its own body height and original collision context")
                leg(starts[key], desired)
                if key == "player":
                    called = starts[key] != desired
                    require(type(initial["player_initial_called"]) is bool and initial["player_initial_called"] is called,
                            "An initially arrived player invented input or omitted an actual horizontal input")
                    if called:
                        packet(initial["packet"], starts[key], desired, original["on_ground"] and query["supported"],
                               "own_unchanged_height_initial_input", teleport)
                        require(initial["packet"]["before"] == original and initial["packet"]["after"] == after,
                                "Initial player state differs from its actual original packet")
                    else:
                        require(initial["packet"] == {} and after == original,
                                "An initially arrived player changed state without an actual native input")
                else:
                    before_body, after_body = body_move(initial["body_move"])
                    require(initial["body_move"]["before"] == original and initial["body_move"]["after"] == after
                            and equal(before_body, starts[key]) and equal(after_body, desired),
                            "The exact helper did not reach its own unchanged-height initial input")
        if hopping:
            hop = observed["obstacle_hop"]
            exact(hop, {"path", "window_cursor", "max_candidates", "intermediate_node", "landing_node",
                        "intermediate_coarse", "intermediate_collision", "intermediate_targets", "landing_targets"})
            path = paths[step["path"]]; search = step["candidate_search"]
            cursor = integer(hop["window_cursor"]); intermediate = integer(hop["intermediate_node"])
            require(integer(hop["path"]) == step["path"] and hop["max_candidates"] == 4
                    and type(hop["max_candidates"]) is int and cursor == search["cursor"]
                    and cursor <= intermediate < integer(hop["landing_node"]) == step["node"] < cursor + 4,
                    "Obstacle hop changed its immutable path, node order or four-candidate window")
            raised = point(hop["intermediate_coarse"])
            require(raised == path["nodes"][intermediate] and coarse == path["nodes"][step["node"]],
                    "Obstacle hop substituted an invented intermediate or landing node")
            precursor = hop["intermediate_collision"]
            require(precursor == search["candidates"][intermediate - cursor].get("motion"),
                    "Obstacle hop borrowed a different node's original collision admission")
            raised_reason, raised_calculations = rejected_motion(precursor, raised, starts)
            raised_target = ground(precursor["ground"], raised)
            require(raised_reason in ("original_support_absent", "native_bodies_resolve_different_feet", "native_motion_short_of_node"),
                    "Obstacle hop cannot invent an obstruction or bypass a hard original refusal")
            for key in ("intermediate_targets", "landing_targets"): exact(hop[key], {"player", "body"})
            narrow = False
            for key in ("player", "body"):
                original = initial[key + "_before"]; high = hop["intermediate_targets"][key]; landing = hop["landing_targets"][key]
                item = precursor[key]
                require(item["on_ground"] is True and item["request_basis"] == "horizontal_original_step"
                        and item["resolved_no_collision"] is True and raised_target[1] > starts[key][1] + 1.0e-7,
                        "Obstacle hop lacks that body's genuine native ascent prerequisite")
                require(equal(item["box"], original["box"]) and item["max_up_step"] == original["max_up_step"],
                        "Obstacle hop borrowed another collision footprint or step allowance")
                for query, expected in ((high, raised_target), (landing, target)):
                    require(equal(state(query, key, actual=False), expected) and query["supported"] is True
                            and equal(query["origin"], starts[key]) and query["entity_tick"] == original["entity_tick"]
                            and query["on_ground"] is original["on_ground"]
                            and query["max_up_step"] == original["max_up_step"] and query["velocity"] == original["velocity"],
                            "Obstacle hop used stale or foreign supporting-shape evidence")
                    translated = [original["box"][i] + expected[i % 3] - starts[key][i % 3] for i in range(6)]
                    require(equal(query["box"], translated), "Obstacle hop changed the original full body footprint")
                    leg(starts[key], expected)
                require(landing == initial["target_" + key] and support_covers_footprint(landing),
                        "Obstacle hop landing lacks actual whole-footprint original support")
                narrow |= not support_covers_footprint(high)
            require(narrow, "An ordinary full-surface ascent was relabeled as a decoration obstacle hop")
            leg(raised_target, target)
        previous_player = list(initial["player_after"]["position"]); previous_body = list(initial["body_after"]["position"])
        last_tick = started; last_server = started_server - 1; last_frame_server = started_server - 1
        sequences = {"player": 0, "body": 0}; latest = None
        entity_ticks = {key: integer(initial[key + "_before"]["entity_tick"]) for key in ("player", "body")}
        arcs = {key: new_arc(initial[key + "_jump"], started, started_server) if modes[key] in ("ascent", "hop") else None
                for key in ("player", "body")}
        ever_arrived = {"player": False, "body": False}
        last_player_jump_stat = initial["player_jump"]["jump_stat_after"] if modes["player"] in ("ascent", "hop") else None
        for frame in bounded_list(observed["frames"], 1, 32):
            exact(frame, {"tick", "server_tick", "player_physics", "body_physics", "packet", "player_alignment", "body_move", "player", "body", "terminal",
                          "player_arrived", "body_arrived", "jump_retries",
                          "player_tick_distance", "body_tick_distance", "ground_current"})
            tick = integer(frame["tick"]); require(last_tick < tick <= started + 32, "Repeated or unbounded native settlement tick")
            last_tick = tick
            server_tick = integer(frame["server_tick"])
            require(last_frame_server < server_tick <= started_server + 32, "Repeated or unbounded native server settlement tick")
            last_frame_server = server_tick
            require(frame["ground_current"] == collision["ground"], "Pending native movement changed its captured original floor")
            ground(frame["ground_current"], coarse)
            for key in ("player", "body"):
                physics = frame[key + "_physics"]
                exact(physics, {"tick", "server_tick", "event_owner", "sequence", "teleport", "before", "after"})
                require(started <= integer(physics["tick"]) <= tick and tick - physics["tick"] <= 1
                        and sequences[key] < integer(physics["sequence"], 1, 32)
                        and integer(physics["teleport"]) == teleport,
                        "Settlement reused a stale native tick or a replaced connection teleport")
                event_owner = "net.neoforged.neoforge.event.tick." + ("PlayerTickEvent.Post" if key == "player" else "EntityTickEvent.Post")
                require(physics["event_owner"] == event_owner,
                        "Native settlement borrowed another body's event owner")
                observed_server_tick = integer(physics["server_tick"])
                require(started_server <= observed_server_tick <= server_tick and server_tick - observed_server_tick <= 1
                        and observed_server_tick > last_server,
                        "Settlement reused a stale or future native server observation")
                leg(state(physics["before"], key), state(physics["after"], key))
                entity_before = integer(physics["before"]["entity_tick"]); entity_after = integer(physics["after"]["entity_tick"])
                require(entity_before == entity_after and entity_after > entity_ticks[key],
                        "A body's native event did not advance beyond its own previous physical observation")
                entity_ticks[key] = entity_after
                sequences[key] = physics["sequence"]
            native_player, native_body = frame["player_physics"], frame["body_physics"]
            require(native_player["server_tick"] == native_body["server_tick"],
                    "Joint native arrival cannot pair observations from different server ticks")
            last_server = native_player["server_tick"]
            require(equal(native_player["before"]["position"], previous_player),
                    "Native player physics did not start at the preceding actually accepted position")
            packet(frame["packet"], native_player["before"]["position"], native_player["after"]["position"],
                   native_player["after"]["on_ground"], "observed_native_player_tick", teleport)
            retries = frame["jump_retries"]
            require(type(retries) is dict and set(retries) <= {"player", "body"}, "Unknown or missing per-body original retry map")
            for key in ("player", "body"):
                arc = arcs[key]; physics = frame[key + "_physics"]; post = physics["after"]
                if (arc is not None and not ever_arrived[key] and physics["server_tick"] >= arc["server_tick"]
                        and post["entity_tick"] > arc["entity_tick"]):
                    if arc["rise"] is None and post["position"][1] > arc["origin"][1] + 1.0e-7:
                        arc["rise"] = dict(sequence=physics["sequence"], server_tick=physics["server_tick"])
                    if (arc["landing"] is None and arc["rise"] is not None and physics["sequence"] > arc["rise"]["sequence"]
                            and physics["server_tick"] > arc["rise"]["server_tick"] and post["position"][1] < target[1] - 1.0e-7
                            and post["on_ground"] and post["supported"]):
                        arc["landing"] = dict(sequence=physics["sequence"], server_tick=physics["server_tick"])
                if key not in retries: continue
                retry = retries[key]
                exact(retry, {"previous_arc", "current_physics_sequence", "before", "native_jump_delay", "native_jumping", "jump_delay_owner", "jump"})
                require(not ever_arrived[key], "An already-arrived body cannot receive another fixture jump")
                require(arc is not None and modes[key] == "ascent" and arc["input_number"] < 3
                        and arc["rise"] is not None and arc["landing"] is not None,
                        "A retry lacks its own unconsumed actual rise and later failed landing or exceeds the input cap")
                expected = {name: arc[name] for name in ("input_number", "tick", "server_tick", "entity_tick", "origin")}
                expected.update(rise_sequence=arc["rise"]["sequence"], rise_server_tick=arc["rise"]["server_tick"],
                                landing_sequence=arc["landing"]["sequence"], landing_server_tick=arc["landing"]["server_tick"])
                exact(retry["previous_arc"], set(expected))
                require(retry["previous_arc"] == expected and integer(retry["current_physics_sequence"]) == physics["sequence"],
                        "A retry borrowed, replayed or replaced its original body's native arc")
                before = retry["before"]; origin = state(before, key)
                require(post["on_ground"] and post["supported"] and post["position"][1] < target[1] - 1.0e-7
                        and before["on_ground"] and before["supported"] and origin[1] < target[1] - 1.0e-7
                        and before["entity_tick"] == post["entity_tick"],
                        "A retry is not at its own current genuine supported landing below the unchanged target")
                require(retry["jump_delay_owner"] == "net.minecraft.world.entity.LivingEntity.noJumpDelay"
                        and integer(retry["native_jump_delay"], 0, 2**31 - 1) == 0 and type(retry["native_jumping"]) is bool,
                        "A retry replaced or reset the native jump-delay admission")
                if key == "player":
                    require(before == frame["packet"]["after"], "Player retry preceded or replaced the unchanged original native-result packet")
                leg(origin, target)
                jump = retry["jump"]
                native_jump(jump, key, before, arc["input_number"] + 1)
                require(jump["native_jump_delay_before"] == retry["native_jump_delay"]
                        and jump["native_jumping_before"] is retry["native_jumping"],
                        "The original jump call did not retain its actually observed native delay and state")
                if key == "player":
                    require(jump["jump_stat_before"] >= last_player_jump_stat, "An original retry reset the player's native jump history")
                    last_player_jump_stat = jump["jump_stat_after"]
                arcs[key] = new_arc(jump, tick, server_tick)
            player_prior = retries["player"]["jump"]["after"] if "player" in retries else frame["packet"]["after"]
            before_player, after_player = player_alignment(frame["player_alignment"], player_prior, native_player["after"], teleport, "player" in retries)
            player_distance = math.dist(native_player["before"]["position"], native_player["after"]["position"]) + math.dist(before_player, after_player)
            require(abs(finite(frame["player_tick_distance"]) - player_distance) <= 1.0e-7 and player_distance <= 4.000001,
                    "Native player tick and horizontal input exceeded the original total four-block bound")
            before_body, after_body = body_move(frame["body_move"], "body" in retries)
            if "body" in retries:
                require(frame["body_move"]["before"] == retries["body"]["jump"]["after"],
                        "Helper alignment lost its own actually issued retry input")
            leg(previous_body, native_body["before"]["position"])
            leg(native_body["after"]["position"], before_body)
            body_points = [previous_body, native_body["before"]["position"], native_body["after"]["position"], before_body, after_body]
            body_distance = sum(math.dist(a, b) for a, b in zip(body_points, body_points[1:]))
            require(abs(finite(frame["body_tick_distance"]) - body_distance) <= 1.0e-7 and body_distance <= 4.000001,
                    "Native helper tick and alignment exceeded the original total four-block bound")
            require(frame["player"] == frame["player_alignment"]["after"] and frame["body"] == frame["body_move"]["after"],
                    "Final landing snapshot does not belong to the actual movement results")
            player_end, body_end = state(frame["player"], "player"), state(frame["body"], "body")
            arrivals = {}
            for key, end in (("player", player_end), ("body", body_end)):
                native_post = frame[key + "_physics"]["after"]; native_y = native_post["position"][1]
                progressed = (arcs[key] is not None and arcs[key]["rise"] is not None
                              and frame[key + "_physics"]["sequence"] > arcs[key]["rise"]["sequence"]
                              and frame[key + "_physics"]["server_tick"] > arcs[key]["rise"]["server_tick"]
                              and abs(native_y - starts[key][1]) <= 1.0e-7 if modes[key] == "hop"
                              else abs(native_y - starts[key][1]) <= 1.0e-7 if modes[key] == "level"
                              else native_y > starts[key][1] + 1.0e-7 if modes[key] == "ascent"
                              else native_y < starts[key][1] - 1.0e-7)
                arrived = (equal(end, target) and frame[key]["supported"] and native_post["on_ground"] and native_post["supported"]
                           and abs(native_y - target[1]) <= 1.0e-7 and progressed
                           and (key != "player" or frame[key]["on_ground"]))
                require(type(frame[key + "_arrived"]) is bool and frame[key + "_arrived"] is arrived,
                        "A body's arrival is unsupported, stale or not-yet-landed in its own current native event")
                arrivals[key] = arrived; ever_arrived[key] |= arrived
            landed = all(arrivals.values())
            require(type(frame["terminal"]) is bool and frame["terminal"] is landed,
                    "An unsupported or not-yet-landed native result advanced the path")
            require(latest is None or not latest["terminal"], "Native input continued after this node already completed")
            latest = frame
            previous_player, previous_body = player_end, body_end
        counts = observed["jump_input_counts"]; exact(counts, {"player", "body"})
        require(all(integer(counts[key], 0, 3) == (arcs[key]["input_number"] if arcs[key] is not None else 0) for key in ("player", "body")),
                "Recorded original jump counts omit or duplicate a separately witnessed input")
        terminal = observed["terminal"]; exact(terminal, {"tick", "server_tick", "physics_server_tick", "player", "body"})
        require(latest["terminal"] is True and integer(terminal["tick"]) == step["tick"] == last_tick
                and integer(terminal["server_tick"]) == last_frame_server and integer(terminal["physics_server_tick"]) == last_server
                and terminal["player"] == latest["player"] and terminal["body"] == latest["body"]
                and equal(step["to"], target), "Native path completion lacks both original bodies' later supported landing")

    def collision_start(step):
        return step["motion"].get("initial_collision", step["motion"])

    def input_tick(step):
        return step["motion"].get("started_tick", step["tick"])

    def candidate_search(step, path, minimum_cursor):
        search = step["candidate_search"]
        exact(search, {"tick", "path", "cursor", "selected", "candidates"})
        require(integer(search["tick"]) == input_tick(step) and integer(search["path"]) == step["path"]
                and integer(search["selected"]) == step["node"], "Candidate search belongs to another measured step")
        cursor = integer(search["cursor"], minimum_cursor, step["node"])
        starts = {"player": step["from"], "body": collision_start(step)["body"]["before"]}
        for index in range(minimum_cursor, cursor):
            skipped = point(path["nodes"][index])
            current_occupancy = all(sum((skipped[i] - start[i]) ** 2 for i in range(3)) < .01 for start in starts.values())
            # The first node may already have been consumed when this exact path was
            # captured, before a later native chunk-readiness wait. Only that one
            # initial cursor position can use the path's captured two-body witness.
            captured_initial_occupancy = (index == minimum_cursor == path["native_next_node"]
                and cursor == minimum_cursor + 1 and path["path"] == search["path"]
                and path["tick"] < search["tick"] and inside(skipped, rooms + connections)
                and all(inside(path[key], rooms + connections) and covered(path[key], skipped)
                        and sum((skipped[i] - path[key][i]) ** 2 for i in range(3)) < .01 for key in ("player", "body")))
            require(current_occupancy or captured_initial_occupancy,
                    "Candidate search advanced past unconsumed original nodes without both bodies occupying them")
        candidates = bounded_list(search["candidates"], 1, 4)
        require(step["node"] - cursor < 4 and len(candidates) == step["node"] - cursor + 1,
                "Candidate search exceeded four consecutive original nodes or omitted a refusal")
        base = {"node", "coarse_node", "player", "body", "reason"}
        for offset, candidate in enumerate(candidates):
            require(type(candidate) is dict, "Missing actual native candidate record")
            index = cursor + offset; coarse = path["nodes"][index]; reason = candidate.get("reason")
            require(integer(candidate.get("node"), 0, len(path["nodes"]) - 1) == index and candidate.get("coarse_node") == coarse,
                    "Candidate search substituted or reordered an actual captured node")
            require(all(point(candidate.get(key)) == starts[key] for key in ("player", "body")),
                    "Candidate search changed an original body between queries")
            leg = all(sum((coarse[i] - start[i]) ** 2 for i in range(3)) <= 16 and inside(start, rooms + connections)
                      and inside(coarse, rooms + connections) and covered(start, coarse) for start in starts.values())
            if index == step["node"]:
                exact(candidate, base)
                require(reason == "none" and leg, "Chosen original node lacks the bounded collision-admitted candidate")
                continue
            if reason == "native_node_occupied_by_player":
                exact(candidate, base)
                require(sum((coarse[i] - starts["player"][i]) ** 2 for i in range(3)) < .01,
                        "Candidate search fabricated an already occupied original node")
                continue
            if reason == "native_path_outside_original_leg":
                exact(candidate, base); require(not leg, "Candidate search falsely rejected a bounded original leg"); continue
            require(leg, "Queried candidate left the original four-block geometry bound")
            if reason == "native_node_chunk":
                exact(candidate, base | {"node_readiness"}); readiness(candidate["node_readiness"], coarse, input_tick(step), loaded=False)
                require(not all(candidate["node_readiness"][key] for key in ("block_loaded", "entities_loaded", "position_ticking")),
                        "Candidate search fabricated an original chunk-readiness refusal")
                continue
            exact(candidate, base | {"node_readiness", "motion"}); readiness(candidate["node_readiness"], coarse, input_tick(step), movement=True)
            refusal, bodies = rejected_motion(candidate["motion"], coarse, starts)
            if refusal != "none": require(reason == refusal, "Candidate search changed the actual collision refusal"); continue
            resolved = bodies["player"]["resolved"]
            if reason == "native_resolved_motion_outside_original_leg":
                require(not covered(starts["player"], resolved) or not covered(starts["body"], resolved)
                        or sum((starts["player"][i] - resolved[i]) ** 2 for i in range(3)) > 16.000001,
                        "Candidate search fabricated a resolved geometry refusal")
            elif reason in ("native_resolved_node_already_occupied", "native_resolved_player_position"):
                player_here = sum((starts["player"][i] - resolved[i]) ** 2 for i in range(3)) < .01
                body_here = sum((starts["body"][i] - resolved[i]) ** 2 for i in range(3)) < .01
                require(player_here and body_here is (reason == "native_resolved_node_already_occupied"),
                        "Candidate search fabricated an unmoving original placement")
            else: require(False, "Unknown or successful candidate was silently skipped")

    paths = bounded_list(value["paths"], 1, 128); path_tick = -1
    for index, path in enumerate(paths):
        exact(path, {"path", "tick", "player", "body", "target", "native_target", "native_next_node", "can_reach", "nodes", "chunk_readiness"})
        require(integer(path["path"], 0, 127) == index and integer(path["tick"]) >= path_tick,
                "Original path observations are out of order")
        path_tick = path["tick"]
        for key in ("player", "body", "target", "native_target"): point(path[key])
        for coordinate in path["native_target"]: integer(coordinate, -30_000_000, 30_000_000)
        require(path["native_target"] == [math.floor(coordinate) for coordinate in path["target"]],
                "An original path targets a different block from the actual requested waypoint")
        require(inside(path["target"], rooms + connections), "A requested route waypoint is outside the original footprint")
        requested = path["chunk_readiness"]
        readiness(requested, path["target"], path_tick, extra=("prefetch", "ticket_count"))
        ticket_count = integer(requested["ticket_count"], 1, 16)
        prefetched = requested["prefetch"]
        require(type(prefetched) is dict, "Missing bounded original prefetch observation")
        if prefetched.get("status") == "no_later_chunk": exact(prefetched, {"status"})
        else:
            require(prefetched.get("status") in ("already_retained", "requested", "ticket_bound"), "Unknown original prefetch result")
            later = point(prefetched.get("waypoint"))
            require(inside(later, rooms + connections), "Early chunk request leaves the original route geometry")
            readiness(prefetched, later, path_tick, loaded=prefetched["status"] != "ticket_bound", extra=("status", "waypoint"))
            require(prefetched["chunk"] != requested["chunk"] and (prefetched["status"] != "ticket_bound" or ticket_count == 16),
                    "Prefetch repeats the current chunk or invents a relaxed native ticket bound")
        require(type(path["can_reach"]) is bool, "Missing native partial-path outcome")
        nodes = bounded_list(path["nodes"], 1, 512)
        for node in nodes: point(node)
        integer(path["native_next_node"], 0, len(nodes))

    steps = bounded_list(value["steps"], 1, 1800); by_tick = {}; last = -1; last_path = -1; last_node = -1
    selected_connection_only = False
    require(integer(value["native_path_steps"], 1, 1800) == len(steps), "Travel was not selected from actual native path nodes")
    for step in steps:
        exact(step, {"tick", "from", "to", "floor", "feet", "head", "native_path_selected", "native_collision_clear", "native_sturdy_floor", "native_supported",
                     "coarse_node", "motion", "node_readiness", "candidate_search", "retained_route_chunks", "ticket_count", "path", "node"})
        tick = integer(step["tick"]); require(tick > last, "More than one controlled entry step occurred in one native tick")
        last = tick; by_tick[tick] = step
        a, b = point(step["from"]), point(step["to"])
        path_id = integer(step["path"], 0, len(paths) - 1); path = paths[path_id]
        node = integer(step["node"], path["native_next_node"], len(path["nodes"]) - 1)
        require(path_id >= last_path and (path_id > last_path or node > last_node),
                "A consumed original path node was selected again")
        require(path["tick"] <= tick and point(step["coarse_node"]) == path["nodes"][node],
                "Movement did not select the exact observed coarse native path point")
        minimum_cursor = last_node + 1 if path_id == last_path else path["native_next_node"]
        last_path, last_node = path_id, node
        readiness(step["node_readiness"], step["coarse_node"], tick, movement=True)
        prefetched = path["chunk_readiness"]["prefetch"]
        has_lookahead = prefetched["status"] in ("requested", "already_retained")
        retained = step["retained_route_chunks"]
        exact(retained, {"target", "lookahead"} if has_lookahead else {"target"})
        integer(step["ticket_count"], len(retained), 16)
        # These are sampled after the original controlled movement owner has
        # released stale tickets. Future chunks need not already be ticking.
        readiness(retained["target"], path["target"], tick)
        if has_lookahead: readiness(retained["lookahead"], prefetched["waypoint"], tick)
        motion(step)
        body_start = collision_start(step)["body"]["before"]
        player_distance_squared = sum((a[i] - b[i]) ** 2 for i in range(3))
        helper_only = (step["motion"]["movement_scope"] == "native_movement_then_tick_settlement"
                       and step["motion"]["body_modes"]["player"] == "level" and equal(a, b)
                       and sum((body_start[i] - b[i]) ** 2 for i in range(3)) > 1.0e-14)
        require((player_distance_squared > 0 or helper_only) and player_distance_squared <= 16.000001 and inside(a, rooms + connections)
                and inside(b, rooms + connections) and covered(a, b) and inside(body_start, rooms + connections) and covered(body_start, b),
                "Native navigation crossed shell or space outside its exact recorded union")
        selected_connection_only |= inside(b, connections) and not inside(b, rooms)
        for key in ("floor", "feet", "head"):
            require(isinstance(step[key], str) and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", step[key]), "Missing original block state identity")
        require(step["feet"] not in ("minecraft:bedrock", "minecraft:barrier")
                and step["head"] not in ("minecraft:bedrock", "minecraft:barrier"), "Solid shell was mislabeled as a walkable native path")
        require(all(step[k] is True for k in ("native_path_selected", "native_collision_clear", "native_supported")),
                "Travel omitted actual native path, collision or support observations")
        candidate_search(step, path, minimum_cursor)
    exclusive_checks = []; last_check = -1
    for check in bounded_list(value["corridor_checks"], 1, 2):
        exact(check, {"entered_tick", "checked_tick", "position", "player", "body", "same_attempt", "connection_only"})
        entered, checked = integer(check["entered_tick"]), integer(check["checked_tick"])
        require(entered in by_tick and checked > entered and check["same_attempt"] is True
                and check["position"] == by_tick[entered]["to"] and entered > last_check,
                "No later actual native tick preserved this corridor admission")
        last_check = checked
        for key in ("position", "player", "body"):
            require(inside(point(check[key]), connections), "A point outside the original carved connections was presented as transit")
        outside = all(not inside(check[key], rooms) for key in ("position", "player", "body"))
        require(check["connection_only"] is outside, "Overlapping room geometry was mislabeled as connection-only native proof")
        exclusive_checks.append(outside)
        require(checked < row["paid_casts"][0]["tick"], "Corridor lifetime was not observed before the first controlled boss measurement")
    require(last < row["paid_casts"][0]["tick"], "Entry travel occurred after its first controlled boss payment")
    proved = any(exclusive_checks)
    require(value["native_connection_only_proved"] is proved
            and (not value["reachable_connection_only"] or proved)
            and (not selected_connection_only or value["reachable_connection_only"])
            and (only_cells > 0 or not value["reachable_connection_only"] and not proved),
            "The claimed native connection-only scope exceeds the actual geometry and later-tick witness")
    settled = sum(step["motion"]["movement_scope"] == "native_movement_then_tick_settlement" for step in steps)
    asynchronous = sum(step["motion"]["movement_scope"] == "native_movement_then_tick_settlement"
                       and (len(set(step["motion"]["body_modes"].values())) > 1
                            or not equal(step["motion"]["initial_collision"]["player"]["resolved"],
                                         step["motion"]["initial_collision"]["body"]["resolved"])
                            or any(frame["player_arrived"] != frame["body_arrived"] for frame in step["motion"]["frames"])) for step in steps)
    helper_only = sum(step["motion"]["movement_scope"] == "native_movement_then_tick_settlement"
                      and equal(step["from"], step["to"]) for step in steps)
    retried = [step for step in steps if step["motion"]["movement_scope"] == "native_movement_then_tick_settlement"
               and any(frame["jump_retries"] for frame in step["motion"]["frames"])]
    retries = sum(len(frame["jump_retries"]) for step in retried for frame in step["motion"]["frames"])
    return dict(connection_cells=len(cells), connection_only_cells=only_cells, native_connection_only_proved=proved,
                native_connection_checks=len(exclusive_checks), measured_collide_steps=len(steps) - settled,
                measured_native_settlements=settled,
                measured_native_ascent_settlements=sum(step["motion"].get("mode") == "ascent" for step in steps),
                measured_native_descent_settlements=sum(step["motion"].get("mode") == "descent" for step in steps),
                measured_native_obstacle_hops=sum(step["motion"].get("mode") == "obstacle_hop" for step in steps),
                measured_asymmetric_native_settlements=asynchronous,
                measured_helper_only_native_settlements=helper_only, measured_native_jump_retries=retries,
                measured_native_retry_settlements=len(retried))


def verify_evidence(row: dict, mode="journey") -> dict:
    require(type(row) is dict and row.get("schema") == 1 and type(row["schema"]) is int and row.get("status") == "pass"
            and row.get("test") == ("huntersgates:npc_divine_earned_journey" if mode == "journey" else "huntersgates:npc_divine_native_entry"),
            "Wrong Divine native evidence identity")
    identity(row.get("fresh_world_run")); hunter = identity(row.get("hunter")); seen = set()
    if mode == "entry":
        require(row.get("scope") == "native_entry_paid_invalidity_and_abandon_only" and row.get("earned_divine_certificate") is False,
                "Entry denial cannot claim earned Divine qualification")
        for flag in ("controlled_prior_authority", "native_closed_window_refused", "unrelated_candidate_harmless",
                     "observed_bound_marker_invalidity_retired", "actual_native_disconnect_abandoned"):
            require(row.get(flag) is True, "Missing actual native entry lifetime control")
        for key in ("body", "gate", "instance", "boss"): identity(row.get(key))
        paid = [payment(value, hunter, seen, "divine_energy_1", row["body"]) for value in bounded_list(row.get("paid_casts"), 2, 2)]
        require(paid[0]["tick"] < paid[1]["tick"] and paid[0]["policy_revision"] <= paid[1]["policy_revision"],
                "The original entry control reordered or rewrote its actual native payments")
        require(re.fullmatch(r"[a-f0-9]{64}", row.get("own_ore_receipt", "")) is not None, "Missing exact original native ore receipt")
        verify_transit(row)
        verify_entry_combat(row, seen, "COMPLETE")
        integer(row.get("native_elapsed_ticks"), 1, 12_000); return row
    require(row.get("family") == FAMILY and row.get("authority_or_divine_state_seeded") is False, "Earned route was replaced with seeded progression")
    for flag in ("controlled_earlier_transcendent_mastery", "controlled_ordinary_party_endowment", "controlled_survival_and_navigation",
                 "controlled_initial_entrant_health", "invalid_native_attempt_cannot_revive", "direct_forged_hp_report_denied",
                 "actual_original_files_reopened", "old_terminal_replay_denied"):
        require(row.get(flag) is True, "Missing disclosed prerequisite or native rejection: " + flag)
    require(row.get("native_clock_jumps") == row.get("manual_recovery_cycles") == 0, "Earned route skipped original recovery or native ticks")
    integer(row.get("world_seed"), -(2**63)); integer(row.get("final_game_time")); integer(row.get("native_elapsed_ticks"), 1, 1_100_000)
    encounters = bounded_list(row.get("encounters"), 5, 5)
    for i, enc in enumerate(encounters):
        require(enc.get("leg") == i and enc.get("hunter") == hunter and enc.get("dungeon") == TEMPLATES["ABSOLUTE_BEING" if i < 3 else "RULERS_VIGIL"][0]
                and enc.get("closed_paid_beam_denied") is True, "Wrong same-Hunter native encounter order")
        for key in ("instance", "gate", "body", "boss"): identity(enc.get(key))
        integer(enc.get("actual_deaths"), 1, 1); integer(enc.get("actual_drops"), 1, 1)
        integer(enc.get("native_hits"), 1, 1_000); integer(enc.get("altar_strikes"), 1, 10_000); require(finite(enc.get("native_damage")) > 0, "No native boss damage")
        local = {}
        for cast in bounded_list(enc.get("paid_casts"), 4, 25):
            payment(cast, hunter, seen, body=enc["body"]); local[cast["id"]] = cast
        verify_entry_combat(enc, seen, "NONE" if i == 0 else "PARTIAL" if i == 1 else "COMPLETE")
        positive = set()
        for hit in bounded_list(enc.get("positive_beam_observations"), 3, 64):
            key = identity(hit.get("cast")); identity(hit.get("beam")); integer(hit.get("tick")); integer(hit.get("window_ticks"), 1)
            require(key in local and local[key]["ability"] == "divine_energy_1" and hit.get("target") == enc["boss"]
                    and local[key]["tick"] <= hit["tick"] and finite(hit.get("damage")) > 0, "Positive boss hit lacks its actual paid beam/window")
            finite(hit.get("health_after")); positive.add(key)
        require(len(positive) >= 3, "Fewer than three distinct actual paid positive boss beams")
    for key in ("instance", "gate", "body", "boss"): require(len({enc[key] for enc in encounters}) == 5, "Native route reuses an earlier encounter identity")
    pairs = bounded_list(row.get("paid_trial_pairs"), 36, 36)
    for stage, count, offset in (("PARTIAL", 12, 0), ("COMPLETE", 24, 12)):
        native_encounters, patients = set(), set(); previous = -1
        for i, pair in enumerate(pairs[offset:offset + count]):
            require(pair.get("stage") == stage and pair.get("round") == i and pair.get("control_outcomes") == pair.get("balance_outcomes") == i + 1,
                    "Authority trial facts omit or duplicate an original useful outcome")
            for k in ("body", "patient", "wounder", "target"): identity(pair.get(k))
            patients.add(pair["patient"]); native_encounters.add(identity(pair.get("native_mastery_encounter")))
            attuned, wound, outcome = (integer(pair.get(k)) for k in ("authority_attuned_at", "wound_tick", "native_outcome_tick"))
            beam = payment(pair["paid_beam"], hunter, seen, "divine_energy_1" if stage == "PARTIAL" else "divine_energy_authority", pair["body"])
            heal = payment(pair["paid_heal"], hunter, seen, "divine_energy_2", pair["body"])
            require(previous < wound <= beam["tick"] < heal["tick"] <= outcome and attuned < beam["tick"]
                    and finite(pair.get("native_wound")) > 0 and finite(pair.get("native_beam_hp_loss")) > 0, "Authority trial is not a real later paid damage/heal combination")
            previous = outcome
        require(len(patients) >= (6 if stage == "PARTIAL" else 10) and len(native_encounters) >= (6 if stage == "PARTIAL" else 10),
                "Authority trials farm one patient/encounter instead of their original variety requirements")
    recoveries = bounded_list(row.get("actual_native_recovery"), 5, 5)
    for i, recovery in enumerate(recoveries):
        require(recovery.get("leg") == i, "Native recovery belongs to another return")
        integer(recovery.get("native_ticks"), 0, 192_000)
        before, after = integer(recovery.get("cycle_before")), integer(recovery.get("cycle_after"))
        require(after >= before, "Native Society cycle rewound")
        injury = recovery.get("original_injury_days"); require(type(injury) is dict and len(injury) == 8 and hunter in injury, "Original returned party injuries are absent")
        for key, days in injury.items(): identity(key); integer(days, 0, 7)
        require(after - before >= max(injury.values()), "Measured original injury recovery has no actual native cycles")
    verify_ward(row.get("ward"), hunter, seen, max(c["tick"] for c in encounters[-1]["paid_casts"]))
    fragments = bounded_list(row.get("authority_fragment_ids"), 2, 2)
    require(identity(fragments[0]) != identity(fragments[1]), "Both actual source fragments must differ")
    return row


def verify_entry_combat(row: dict, seen: set, expected_authority: str) -> dict:
    """Separate prospective hall observations from the later controlled boss payments."""
    phase = row.get("native_entry_combat")
    exact(phase, ("schema", "scope", "instance", "gate", "party", "player", "selected_body", "started_tick",
                  "held_tick", "drained_tick", "actors", "payments", "outcomes", "residuals", "effects"))
    require(type(phase["schema"]) is int and phase["schema"] == 3 and
            phase["scope"] == "original_hall_combat_before_controlled_boss_measurement", "Unknown original hall phase")
    require(phase["instance"] == row["instance"] and phase["gate"] == row["gate"] and phase["selected_body"] == row["body"],
            "Hall evidence belongs to another native entry")
    identity(phase["party"]); identity(phase["player"])
    started, held, drained = (integer(phase[key]) for key in ("started_tick", "held_tick", "drained_tick"))
    first_measurement = min(integer(value["tick"]) for value in row["paid_casts"])
    require(started <= held <= drained <= first_measurement and drained - held < 400,
            "Earlier hall effects or payments crossed the unchanged boss-measurement boundary")
    if "native_transit" in row:
        transit = row["native_transit"]
        require(phase["player"] == transit["player"] and started <= min(p["tick"] for p in transit["paths"])
                and max(s["tick"] for s in transit["steps"]) <= held
                and max(p["tick"] for p in transit["paths"]) <= held,
                "The boss hold preceded actual native transit completion")
    actors, hunters, sessions, capacities = {}, set(), set(), set()
    state_keys = ("tick", "body", "hunter", "skills_used", "native_ready", "native_ready_type", "fatigue", "fatigue_type",
                  "last_skill", "last_skill_type", "power_present", "authority", "no_ai", "runtime", "observer_session")
    power_keys = ("power_hunter", "power_family", "power_families", "power_ready", "cooldowns")

    def state(value, actor, tick):
        require(type(value) is dict and type(value.get("power_present")) is bool, "Missing actual addon-power presence")
        exact(value, (*state_keys, *power_keys) if value["power_present"] else state_keys)
        require(value["body"] == actor["body"] and value["hunter"] == actor["hunter"] and integer(value["tick"]) == tick,
                "Copied or mistimed native hall owner state")
        integer(value["skills_used"]); integer(value["native_ready"]); integer(value["fatigue"], 0, 100)
        require(type(value["no_ai"]) is bool and value["authority"] in ("NONE", "PARTIAL", "COMPLETE"), "Invalid native hall actor state")
        for field, tag_type in (("native_ready", 4), ("fatigue", 3), ("last_skill", 8)):
            require(type(value[field + "_type"]) is int and value[field + "_type"] in (0, tag_type), "Malformed native hall state tag")
            if value[field + "_type"] == 0: require(value[field] == ("" if tag_type == 8 else 0), "Absent native tag was reinterpreted")
        require(type(value["last_skill"]) is str and len(value["last_skill"]) <= 160, "Unbounded native skill observation")
        if value["power_present"]:
            require(value["power_hunter"] == actor["hunter"], "Addon power belongs to another native companion")
            families = bounded_list(value["power_families"], 1, 64)
            require(all(type(f) is str and re.fullmatch(r"[a-z][a-z0-9_]{0,79}", f) for f in families)
                    and families == sorted(set(families)) and value["power_family"] in families, "Invalid actual native power portfolio")
            integer(value["power_ready"])
            require(type(value["cooldowns"]) is dict and len(value["cooldowns"]) <= 64, "Unbounded native cooldown owner")
            for ability, until in value["cooldowns"].items():
                require(re.fullmatch(r"[a-z][a-z0-9_]{0,79}", ability) is not None, "Unknown native cooldown identity"); integer(until)
        else:
            require(value["authority"] == "NONE", "Absent addon powers borrowed native Authority")
        runtime = value["runtime"]
        require(type(runtime) is dict and type(runtime.get("present")) is bool, "Missing actual native combat-runtime presence")
        exact(runtime, ("present", "session", "family", "hunter", "retiring", "current", "eligible") if runtime["present"] else ("present",))
        if runtime["present"]:
            identity(runtime["session"])
            require(type(runtime["family"]) is str and (runtime["family"] == "" or re.fullmatch(r"[a-z][a-z0-9_]{0,79}", runtime["family"]) is not None),
                    "Malformed original runtime family")
            if runtime["hunter"] != "": identity(runtime["hunter"])
            require(all(type(runtime[key]) is bool for key in ("retiring", "current", "eligible")), "Missing original runtime lifetime flags")
            if runtime["current"]:
                require(not runtime["retiring"] and runtime["hunter"] == actor["hunter"], "A retired or foreign original runtime is not current")
            if runtime["eligible"]:
                require(runtime["current"] and value["power_present"] and not value["no_ai"]
                        and runtime["family"] == value["power_family"] and runtime["hunter"] == value["power_hunter"],
                        "An absent, NoAI or foreign native owner cannot have an eligible runtime")
        observed_session = value["observer_session"]
        require(type(observed_session) is str and observed_session in ("", actor["cast_session"]), "Native state borrowed another observer session")
        if observed_session:
            require(actor["session_bound"] and runtime["present"] and runtime["session"] == observed_session
                    and runtime["current"] and runtime["eligible"], "An observed bound session lost its original eligible runtime")
        return value

    admission_keys = ("tick", "body", "hunter", "body_tick", "profile_present", "controlled_profile", "capacity_before",
                      "canonical_profile", "body_profile_same", "helper_join_seen", "live_loaded_body", "name", "profile_name",
                      "raid_helper", "raid_helper_type", "body_profile", "body_profile_type", "owner", "owner_uuid_present", "owner_type",
                      "gate", "gate_uuid_present", "gate_type", "party", "party_uuid_present", "party_type", "instance", "instance_type",
                      "roster_type", "roster_element_type", "roster_size", "body_rows", "live_profile_rows")
    for actor in bounded_list(phase["actors"], 8, 8):
        exact(actor, ("body", "hunter", "cast_session", "session_bound", "session_binding", "first_tick", "first_entity_tick", "admission", "watch_started_tick",
                      "watch_started_at", "initial", "at_hold", "at_drain"))
        body, hunter = (identity(actor[key]) for key in ("body", "hunter"))
        require(type(actor["session_bound"]) is bool, "Missing explicit observer-session binding")
        if actor["session_bound"]:
            session = identity(actor["cast_session"])
            require(session not in sessions, "Duplicate original hall actor/session"); sessions.add(session)
        else: require(actor["cast_session"] == "" and actor["session_binding"] == {}, "Unbound companion manufactured a combat session")
        require(body not in actors and hunter not in hunters, "Duplicate original hall actor/session")
        actors[body] = actor; hunters.add(hunter)
        tick = integer(actor["first_tick"]); integer(actor["first_entity_tick"], 0, 1)
        require(started <= tick <= held and ("native_transit" not in row or tick <= min(p["tick"] for p in row["native_transit"]["paths"])),
                "Hall observation was reconstructed after the original first AI tick")
        admission = actor["admission"]; exact(admission, admission_keys)
        require(admission["body"] == body and admission["hunter"] == hunter and integer(admission["tick"]) == tick
                and integer(admission["body_tick"], 0, 1) == actor["first_entity_tick"], "Copied or late native helper admission")
        capacity = integer(admission["capacity_before"], 0, 7)
        require(capacity not in capacities, "Reused native helper capture capacity"); capacities.add(capacity)
        require(all(admission[key] is True for key in ("profile_present", "canonical_profile", "body_profile_same",
                    "helper_join_seen", "live_loaded_body", "raid_helper")) and type(admission["controlled_profile"]) is bool,
                "Hall companion was not authenticated by its original current native roster")
        for key in ("name", "profile_name"):
            require(type(admission[key]) is str and len(admission[key]) <= 256, "Unbounded native helper name")
        require(type(admission["raid_helper_type"]) is int and admission["raid_helper_type"] == 1
                and type(admission["body_profile_type"]) is int and admission["body_profile_type"] == 8
                and admission["body_profile"] == hunter, "Copied or untyped native helper profile tag")
        for key, expected in (("owner", phase["player"]), ("gate", phase["gate"]), ("party", phase["party"])):
            require(admission[key] == expected and admission[key + "_uuid_present"] is True
                    and type(admission[key + "_type"]) is int and admission[key + "_type"] == 11, "Foreign or untyped native party binding")
        require(admission["instance"] == phase["instance"] and type(admission["instance_type"]) is int and admission["instance_type"] == 8
                and all(type(admission[key]) is int and admission[key] == expected for key, expected in
                        (("roster_type", 9), ("roster_element_type", 10), ("roster_size", 8), ("body_rows", 1), ("live_profile_rows", 1))),
                "Missing, dead, duplicated or foreign original helper roster row")
        watch = integer(actor["watch_started_tick"], -1)
        require((watch == -1 and actor["watch_started_at"] == "") or
                tick <= watch <= drained and actor["watch_started_at"] in ("first_entity_pre", "entity_tick_pre", "native_frame_audience"),
                "Native payment observation crossed its captured actor lifetime")
        if actor["watch_started_at"] == "first_entity_pre": require(watch == tick, "First-tick payment watch was backdated")
        initial, hold, drain = (state(actor[key], actor, time) for key, time in (("initial", tick), ("at_hold", held), ("at_drain", drained)))
        require(initial["observer_session"] == "", "Initial actor capture allocated or borrowed an observation session")
        initially_eligible = initial["runtime"]["present"] and initial["runtime"]["eligible"]
        if initially_eligible:
            require(actor["session_bound"] and watch == tick and actor["watch_started_at"] == "first_entity_pre",
                    "An existing eligible native runtime missed its first observation watch")
        if actor["session_bound"]:
            binding = actor["session_binding"]; via_frame = actor["watch_started_at"] == "native_frame_audience"
            binding_keys = ("tick", "source", "body", "hunter", "session", "holder", "native_owner_same",
                            "runtime_owner_unchanged_after_watch", "original_state")
            exact(binding, (*binding_keys, "frame_session", "frame_holder", "frame_owner_same") if via_frame else binding_keys)
            require(watch >= 0 and integer(binding["tick"]) == watch and binding["source"] == actor["watch_started_at"]
                    and binding["body"] == body and binding["hunter"] == hunter and binding["session"] == actor["cast_session"]
                    and binding["holder"] == "NATIVE_HUNTER:" + hunter and binding["native_owner_same"] is True
                    and binding["runtime_owner_unchanged_after_watch"] is True,
                    "A payment watch created, replaced or borrowed its native runtime/holder")
            bound_state = state(binding["original_state"], actor, watch)
            require(bound_state["observer_session"] == "" and bound_state["runtime"]["present"]
                    and bound_state["runtime"]["eligible"] and bound_state["runtime"]["session"] == actor["cast_session"],
                    "First binding lacks its pre-existing eligible native runtime")
            if via_frame:
                require(binding["frame_session"] == actor["cast_session"] and binding["frame_holder"] == binding["holder"]
                        and binding["frame_owner_same"] is True, "The actual Frame changed its acquired session, holder or native owner")
            if actor["watch_started_at"] == "first_entity_pre":
                require(initially_eligible and bound_state == initial, "First-Pre binding manufactured a runtime between observations")
            if actor["watch_started_at"] == "entity_tick_pre":
                require(watch > tick, "A later Pre observation was relabeled as the initial capture")
            require(drain["observer_session"] == actor["cast_session"], "A bound runtime was forgotten before final drain")
            for observed in (hold, drain):
                if observed["observer_session"]:
                    require(observed["runtime"]["family"] == bound_state["runtime"]["family"],
                            "A bound runtime changed its original family")
            if hold["observer_session"] == "":
                require(held <= watch, "A bound runtime reverted to unbound after admission")
            else: require(watch <= held, "The held snapshot borrowed a future binding")
        else:
            require(watch == -1 and actor["watch_started_at"] == "" and hold["observer_session"] == drain["observer_session"] == "",
                    "An unbound companion acquired a watch or borrowed a runtime")
        require(initial["skills_used"] <= hold["skills_used"] <= drain["skills_used"],
                "The measurement transition reset a real native counter")
        if body == row["body"]:
            require(hunter == row["hunter"] and initial["power_present"] and hold["power_present"] and drain["power_present"]
                    and FAMILY in initial["power_families"] and FAMILY in hold["power_families"] and FAMILY in drain["power_families"]
                    and not initial["no_ai"] and not hold["no_ai"] and not drain["no_ai"]
                    and initial["authority"] == hold["authority"] == drain["authority"] == expected_authority
                    and hold["skills_used"] == drain["skills_used"] and hold["power_ready"] == drain["power_ready"]
                    and hold["cooldowns"] == drain["cooldowns"]
                    and initial["native_ready"] < 2**63 - 1 and hold["native_ready"] < 2**63 - 1
                    and hold["native_ready_type"] == drain["native_ready_type"] == 4 and drain["native_ready"] == 2**63 - 1,
                    "Hall combat borrowed later Authority or started the controlled hold before transit ended")
    require(row["body"] in actors, "The measured boss actor lacks its own hall observation")

    def target(value):
        require(type(value) is dict and type(value.get("present")) is bool, "Missing actual native target observation")
        if not value["present"]: exact(value, ("present",)); return
        tags = ("slr_dungeon_instance", "slr_dungeon_encounter", "slr_dungeon_marker", "slr_dungeon_role")
        exact(value, ("present", "id", "type", "health", "alive", "same_level", "current_loaded_object", "position",
                      *tags, *(key + "_type" for key in tags)))
        identity(value["id"]); require(re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", value["type"]) is not None, "Invalid native target type")
        finite(value["health"])
        for flag in ("alive", "same_level", "current_loaded_object"): require(type(value[flag]) is bool, "Invalid actual target state")
        for coordinate in bounded_list(value["position"], 3, 3):
            require(finite(coordinate, -30_000_000) <= 30_000_000, "Invalid native target position")
        for key in tags:
            require(type(value[key]) is str and len(value[key]) <= 160 and type(value[key + "_type"]) is int
                    and value[key + "_type"] in (0, 8), "Malformed native target provenance")
            if value[key + "_type"] == 0: require(value[key] == "", "Absent target provenance was invented")

    local = {}; counts = {body: 0 for body in actors}; counters = {body: actor["initial"]["skills_used"] for body, actor in actors.items()}
    prior_tick = started; controlled_ids = {p["id"] for p in row["paid_casts"]}; latest = {}; navigation_latest = {}; revisions = {}
    first_revision = min(p["policy_revision"] for p in row["paid_casts"] if p["tick"] == first_measurement)
    for paid in bounded_list(phase["payments"], 0, 256):
        exact(paid, ("id", "ability", "tick", "body", "holder", "paid", "kind", "policy_revision", "cast_session",
                     "catalogue_fingerprint", "ability_family", "authority", "current_native_target", "original_state_after", "phase"))
        actor = actors.get(paid["body"]); require(actor is not None and paid["id"] not in controlled_ids, "A hall receipt became a controlled boss payment")
        standard = {key: paid[key] for key in ("id", "ability", "tick", "body", "holder", "paid", "kind", "policy_revision")}
        if paid["body"] == row["body"]:
            payment(standard, actor["hunter"], seen, body=actor["body"])
            require(paid["ability_family"] == FAMILY, "The selected Divine actor borrowed another family")
        else:
            key = identity(paid["id"]); integer(paid["tick"]); integer(paid["paid"], 1, 100); integer(paid["policy_revision"])
            require(key not in seen and paid["holder"] == "NATIVE_HUNTER:" + actor["hunter"] and paid["kind"] == "MANAGED_FATIGUE"
                    and type(paid["ability"]) is str and re.fullmatch(r"[a-z][a-z0-9_]{0,79}", paid["ability"]) is not None,
                    "A companion payment was replayed, foreign or outside its actual native resource")
            seen.add(key)
        require(prior_tick <= paid["tick"] <= drained and paid["cast_session"] == actor["cast_session"]
                and actor["session_bound"]
                and re.fullmatch(r"[a-f0-9]{64}", paid["catalogue_fingerprint"]) is not None,
                "Hall payment borrowed another session, catalogue or later time")
        require(paid["phase"] in ("navigation", "residual_wait")
                and (paid["tick"] <= held if paid["phase"] == "navigation" else held <= paid["tick"] and paid["body"] != row["body"]),
                "A hall payment changed its actually observed phase or bypassed the selected actor hold")
        require(paid["authority"] in ("NONE", "PARTIAL", "COMPLETE") and
                (paid["ability"] != "divine_energy_authority" or paid["authority"] != "NONE"), "Unqualified hall Authority receipt")
        after = state(paid["original_state_after"], actor, paid["tick"])
        require(after["power_present"] and paid["ability_family"] in after["power_families"]
                and after["observer_session"] == actor["cast_session"] and 0 <= actor["watch_started_tick"] <= paid["tick"],
                "A hall receipt lacks its actual native power owner and prior watch")
        require(after["runtime"]["family"] == actor["session_binding"]["original_state"]["runtime"]["family"],
                "A hall payment replaced the bound runtime family")
        require(after["authority"] == paid["authority"] and after["skills_used"] > counters[paid["body"]]
                and after["native_ready"] < 2**63 - 1 and after["skills_used"] <= actor["at_hold" if paid["phase"] == "navigation" else "at_drain"]["skills_used"],
                "The actual hall receipt has no corresponding original committed use")
        if paid["body"] == row["body"]: require(paid["authority"] == expected_authority, "A hall receipt borrows later earned Authority")
        target(paid["current_native_target"]); counters[paid["body"]] = after["skills_used"]; counts[paid["body"]] += 1
        require(paid["policy_revision"] <= first_revision, "A hall receipt borrows a future original owner revision")
        local[paid["id"]] = paid; latest[paid["body"]] = after; prior_tick = paid["tick"]
        if paid["phase"] == "navigation": navigation_latest[paid["body"]] = after
        revisions.setdefault(paid["tick"], []).append(paid["policy_revision"])
    previous_revision = 0
    for tick in sorted(revisions):
        require(min(revisions[tick]) >= previous_revision, "Original hall payment revisions moved backwards across native ticks")
        previous_revision = max(revisions[tick])
    for body, after in navigation_latest.items():
        require(actors[body]["at_hold"]["power_present"] and actors[body]["at_hold"]["power_ready"] == after["power_ready"]
                and actors[body]["at_hold"]["cooldowns"] == after["cooldowns"]
                and actors[body]["at_hold"]["native_ready"] >= after["native_ready"],
                "The measurement hold rewound actual paid readiness")
    for body, after in latest.items():
        require(actors[body]["at_drain"]["power_present"] and actors[body]["at_drain"]["power_ready"] == after["power_ready"]
                and actors[body]["at_drain"]["cooldowns"] == after["cooldowns"],
                "Draining earlier sources reset a genuinely paid native cooldown")
    for body, actor in actors.items():
        require(actor["at_drain"]["skills_used"] >= min(2**63 - 1, actor["initial"]["skills_used"] + counts[body]),
                "Hall payments exceed original committed skill uses")
    effects = set()
    for effect in bounded_list(phase["effects"], 0, 256):
        exact(effect, ("id", "owner", "type", "spawn_tick", "kind", "cast", "ended_tick", "removal"))
        eid = identity(effect["id"]); require(eid not in effects and effect["owner"] in actors, "Duplicate or foreign native residual source"); effects.add(eid)
        require(effect["kind"] in ("power_construct", "native_projectile") and
                re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", effect["type"]) is not None, "Unknown native residual type")
        require(started <= integer(effect["spawn_tick"]) <= integer(effect["ended_tick"]) <= drained
                and effect["removal"] in ("DISCARDED", "KILLED"), "An active or unloaded earlier source was treated as finished")
        if effect["cast"]:
            identity(effect["cast"]); require(effect["cast"] not in controlled_ids, "Later boss payment relabeled an earlier residual source")
            if effect["cast"] in local: require(local[effect["cast"]]["body"] == effect["owner"], "A residual source borrowed another native payment")
    residuals = bounded_list(phase["residuals"], 1, 400); previous = held
    for sample in residuals:
        exact(sample, ("tick", "counts")); tick = integer(sample["tick"])
        require(previous <= tick <= drained, "Residual wait observations left their original phase"); previous = tick
        found = set()
        for count in bounded_list(sample["counts"], 8, 8):
            exact(count, ("body", "timed", "operations", "sources"))
            require(count["body"] in actors and count["body"] not in found, "Residual counts omitted or duplicated a native owner"); found.add(count["body"])
            for key in ("timed", "operations", "sources"): integer(count[key], 0, 256)
    require(residuals[-1]["tick"] == drained and all(count[key] == 0 for count in residuals[-1]["counts"]
            for key in ("timed", "operations", "sources")), "The controlled boss phase began with an earlier live owned effect")
    hits = deaths = 0
    for index, outcome in enumerate(bounded_list(phase["outcomes"], 0, 512)):
        kind = outcome.get("kind"); require(kind in ("damage", "death"), "Unknown actual hall outcome")
        exact(outcome, ("sequence", "kind", "tick", "source", "target", "damage_type", "damage" if kind == "damage" else "cancelled"))
        require(integer(outcome["sequence"]) == index and outcome["source"] in actors
                and started <= integer(outcome["tick"]) <= drained, "A hall outcome changed its original actor or phase")
        target(outcome["target"]); require(outcome["target"]["present"] and outcome["target"]["same_level"]
                and outcome["target"]["current_loaded_object"], "An actual outcome lacks its original loaded target")
        require(type(outcome["damage_type"]) is str and 0 < len(outcome["damage_type"]) <= 160, "Invalid original damage source")
        if kind == "damage": require(finite(outcome["damage"]) > 0, "Nonpositive hall damage receipt"); hits += 1
        else:
            require(type(outcome["cancelled"]) is bool, "Missing original death cancellation state")
            if not outcome["cancelled"]: deaths += 1
    return dict(hall_paid_casts=len(local), actual_hall_damage_events=hits, actual_uncancelled_hall_death_events=deaths,
                native_unprepared_companions=sum(not a["admission"]["controlled_profile"] for a in actors.values()),
                initially_absent_addon_power_companions=sum(not a["initial"]["power_present"] for a in actors.values()),
                unbound_native_companions=sum(not a["session_bound"] for a in actors.values()),
                later_native_runtime_bindings=sum(a["session_bound"] and a["watch_started_at"] != "first_entity_pre" for a in actors.values()),
                original_residual_wait_ticks=drained - held)


def verify_entry_controls(primary: dict, rows: dict) -> dict:
    verify_evidence(primary, "entry"); exact(rows, ENTRY_CONTROLS)
    transit_proofs = {"marker": verify_transit(primary)}
    identities = {key: {primary[key]} for key in ("hunter", "body", "gate", "instance", "boss")}
    seen = {row["id"] for row in primary["paid_casts"]}
    hall_proofs = {"marker": verify_entry_combat(primary, seen, "COMPLETE")}
    prior = {primary["instance"]: primary["own_ore_receipt"]}
    for control in ENTRY_CONTROLS:
        row = rows[control]
        require(type(row) is dict and type(row.get("schema")) is int and row["schema"] == 1 and row.get("status") == "pass"
                and row.get("test") == "huntersgates:npc_divine_scope_" + control and row.get("control") == control
                and row.get("scope") == "native_entry_scoped_owner_and_abandon_only"
                and row.get("fresh_world_run") == primary["fresh_world_run"] and row.get("earned_divine_certificate") is False,
                "A distinct scoped-owner control is missing, foreign or claiming earned qualification")
        for flag in ("controlled_prior_authority", "native_closed_window_refused", "actual_first_paid_hit_observed",
                     "scope_outcome_observed", "actual_native_disconnect_abandoned", "prior_ore_receipts_unchanged"):
            require(row.get(flag) is True, "Missing real native scoped-owner observation: " + flag)
        for key, used in identities.items():
            value = identity(row.get(key)); require(value not in used, "A negative control borrows an earlier retired attempt's identity")
            used.add(value)
        require(row.get("prior_ore_receipts") == prior, "A sequential fixture reset, changed or omitted prior native ore receipts")
        require(re.fullmatch(r"[a-f0-9]{64}", row.get("own_ore_receipt", "")) is not None, "Missing this exact new original allocation")
        prior[row["instance"]] = row["own_ore_receipt"]
        count = 1 if control == "gate" else 2
        paid = [payment(value, row["hunter"], seen, "divine_energy_1", row["body"])
                for value in bounded_list(row.get("paid_casts"), count, count)]
        admitted_revision = integer(row.get("admission_revision"))
        require(all(value["policy_revision"] >= admitted_revision for value in paid), "A native control payment precedes its original admission revision")
        integer(row.get("native_elapsed_ticks"), 1, 12_000)
        transit_proofs[control] = verify_transit(row)
        hall_proofs[control] = verify_entry_combat(row, seen, "COMPLETE")
        if control == "gate":
            require(row.get("original_gate_removal") == "DISCARDED", "A legitimate native gate unload was mislabeled as replacement")
            for flag in ("same_id_new_object", "original_party_fields_unchanged", "captured_gate_not_rebound", "actual_gate_leave_retired"):
                require(row.get(flag) is True, "Missing independent original-gate replacement rejection")
            continue
        before, after, change = (integer(row.get(key)) for key in ("revision_before", "revision_after", "change_tick"))
        require(admitted_revision <= paid[0]["policy_revision"] <= before < after <= paid[1]["policy_revision"]
                and paid[0]["tick"] <= change <= paid[1]["tick"] and paid[0]["tick"] < paid[1]["tick"]
                and row.get("scope_survived") is (control == "unrelated"),
                "Native scope result lacks its actual distinct payment and committed owner transactions")
        for flag in ("actual_second_paid_hit_observed", "current_actor_eligibility_preserved", "settings_restored", "own_family_restored"):
            require(row.get(flag) is True, "A scope control changed the real actor or failed to reach its second native paid hit")
        if control == "unrelated":
            require(identity(row.get("unrelated_hunter")) not in identities["hunter"]
                    and identity(row.get("unrelated_body")) not in identities["body"]
                    and re.fullmatch(r"[a-z][a-z0-9_]{0,79}", row.get("actual_original_acquired_family", "")) is not None
                    and row.get("original_enrollment_producer") == "NativePowerStorage.ensure", "The enrollment control did not use another actual native holder")
        else: require(after == before + 2, "A -> B -> A must preserve both actual original owner transactions")
    return {"sequential_native_components": 5, "original_ore_receipts_retained": len(prior), "distinct_paid_casts": len(primary["paid_casts"]) + sum(len(r["paid_casts"]) for r in rows.values()),
            "native_transit_scope": transit_proofs, "native_entry_combat_scope": hall_proofs}


def nbt(path: Path):
    reader = NbtReader(shared.bounded_bytes(path, 32 * 1024 * 1024), level=True)
    return reader.root(), reader.types


def nbt_uuid(value) -> str:
    require(type(value) is tuple and len(value) == 4 and all(type(x) is int and -(2**31) <= x < 2**31 for x in value), "Missing original native UUID int-array")
    return str(uuid.UUID(bytes=struct.pack(">4i", *value)))


def profile(root: dict, hunter: str):
    rows = root.get("data", {}).get("hunters"); bounded_list(rows, 1, 100_000)
    matches = [(i, p) for i, p in enumerate(rows) if nbt_uuid(p.get("hunterId")) == hunter]
    require(len(matches) == 1, "Original Society archive does not contain exactly one canonical Hunter")
    i, result = matches[0]; return result, ("data", "hunters", str(i))


def original_types(types: dict, prefix: tuple, expected: dict):
    require(all(types.get((*prefix, key)) == kind for key, kind in expected.items()), "Original owner tag types disagree with their native codec")


def verify_saved(row: dict, originals: dict) -> dict:
    hunter = row["hunter"]; native, path = profile(originals["hunter_society.dat"][0], hunter)
    terminal = verify_terminal(native.get(KEY), originals["hunter_society.dat"][1], (*path, KEY), hunter)
    seed = originals["level.dat"][0].get("Data", {}).get("WorldGenSettings", {}).get("seed")
    require(originals["level.dat"][1].get(("Data", "WorldGenSettings", "seed")) == 4, "Original world seed is not its native long tag")
    require(type(seed) is int and seed == row["world_seed"] == terminal["world_seed"], "Divine certificate belongs to another original native world")
    after, after_path = profile(originals["final-hunter_society.dat"][0], hunter)
    verify_terminal(after.get(KEY), originals["final-hunter_society.dat"][1], (*after_path, KEY), hunter)
    for name, prefix in (("hunter_society.dat", path), ("final-hunter_society.dat", after_path)):
        original_types(originals[name][1], prefix, {"hunterId": 11, "combatSkillsUsed": 4})
    require(after.get(KEY) == terminal and after.get("combatSkillsUsed") == integer(native.get("combatSkillsUsed")) + 3,
            "Reopen/replay/ward sequence replaced terminal evidence or invented/lost original paid skill commits")
    for key in ("trainingSessions", "raidsCompleted"):
        require(native.get(key) == after.get(key), "A new ability forged an unrelated original progression counter")
    power = native.get("huntersgates_powers", {})
    require(power.get("hunter_id") == hunter and power.get("family") == FAMILY, "Original powers belong to another native Hunter")
    family = power.get("portfolio", {}).get("families", {}).get(FAMILY, {})
    completed = family.get("completed", [])
    required = {"authority_divine_energy_" + stage + "_" + kind for stage in ("partial", "complete") for kind in ("control", "balance")}
    require(type(completed) is list and required <= set(completed) and not required.intersection(family.get("evidence", {})),
            "Original family record lacks the four completed unseeded Authority trials")
    powers = originals["huntersgates_world_powers.dat"][0].get("data", {}).get("authorities", {})
    last_payment = max(outcome["cast"]["policy_revision"] for name in ("qualification", "ascension")
                       for outcome in [*terminal[name]["damage"], terminal[name]["support"]])
    previous_owner_revision = 0
    for name in ("huntersgates_world_powers.dat", "final-world-powers.dat"):
        original_types(originals[name][1], ("data",), {"revision": 4})
        owner_revision = integer(originals[name][0].get("data", {}).get("revision"))
        require(owner_revision >= max(last_payment, previous_owner_revision), "Terminal receipts are ahead of their original power owner")
        previous_owner_revision = owner_revision
    require(powers == originals["final-world-powers.dat"][0].get("data", {}).get("authorities") and powers.get("schema") == 1,
            "Original Authority owner changed during ward/replay acceptance")
    owner = "NATIVE_HUNTER:" + hunter
    grants = [g for g in bounded_list(powers.get("grants"), 1, 10_000) if g.get("holder") == owner and g.get("family") == FAMILY]
    require(len(grants) == 1, "Original Authority grant was duplicated or rebound")
    grant_index = powers["grants"].index(grants[0])
    for i, stage in enumerate(("partial", "complete")):
        grant = grants[0].get(stage); exact(grant, ("fragment", "attuned_at", "certified_at"))
        original_types(originals["huntersgates_world_powers.dat"][1], ("data", "authorities", "grants", str(grant_index), stage),
                       {"fragment": 11, "attuned_at": 4, "certified_at": 4})
        source = nbt_uuid(grant["fragment"]); prefix = terminal["authority"]
        require(source == row["authority_fragment_ids"][i] == prefix[stage + "_fragment"]
                and grant["attuned_at"] == prefix[stage + "_attuned_at"] and grant["certified_at"] == prefix[stage + "_certified_at"],
                "Divine predecessor differs from the actual original Authority ledger")
        fragments = [f for f in bounded_list(powers.get("fragments"), 2, 10_000) if nbt_uuid(f.get("identity")) == source]
        require(len(fragments) == 1, "Original source fragment is absent or duplicated")
        fragment, encounter = fragments[0], row["encounters"][i]
        require(fragment.get("holder") == owner and fragment.get("family") == FAMILY and fragment.get("custody") == "CONSUMED"
                and nbt_uuid(fragment.get("instance")) == encounter["instance"] and fragment.get("encounter") == encounter["encounter"]
                and fragment.get("marker") == encounter["marker"] and integer(fragment.get("tick")) <= grant["attuned_at"],
                "Actual source, item custody and same-Hunter attunement do not match")
        pairs = [p for p in row["paid_trial_pairs"] if p["stage"] == stage.upper()]
        require(all(p["authority_attuned_at"] == grant["attuned_at"] for p in pairs)
                and pairs[-1]["native_outcome_tick"] <= grant["certified_at"], "Certification precedes its actual unseeded trials")
    for name, index in (("qualification", 2), ("ascension", 4)):
        receipt, encounter = terminal[name], row["encounters"][index]; admission = receipt["admission"]
        require(all(admission[k] == encounter[k] for k in ("hunter", "body", "gate", "instance", "boss", "encounter", "marker", "dungeon")),
                "Terminal receipt cites another original native encounter")
        paid = {c["id"]: c for c in encounter["paid_casts"]}
        for outcome in [*receipt["damage"], receipt["support"]]:
            cast = outcome["cast"]; actual = paid.get(cast["identity"])
            require(actual is not None and (cast["body"], cast["ability"], cast["paid_at"], cast["paid_fatigue"], cast["policy_revision"]) ==
                    (actual["body"], actual["ability"], actual["tick"], actual["paid"], actual["policy_revision"]),
                    "Saved paid receipt has no exact native payment or rewrites its original transaction revision")
        for hit in receipt["damage"]:
            require(any(h["cast"] == hit["cast"]["identity"] and h["tick"] == hit["tick"] and h["target"] == hit["target"]
                        and abs(h["health_after"] - hit["health_after"]) < .0001 for h in encounter["positive_beam_observations"]),
                    "Saved offensive outcome has no actual original beam HP observation")
        require(0 < receipt["support"]["contributed"] <= encounter["support_hp_loss"]
                and encounter["support_wound_tick"] <= receipt["support"]["tick"] <= row["final_game_time"],
                "Saved support lacks its actual current-boss wound and later native heal")
    return {"hunter": hunter, "qualification_instance": terminal["qualification"]["admission"]["instance"],
            "ascension_instance": terminal["ascension"]["admission"]["instance"], "native_terminal_schema": 1}


def verify_transit_sources(manifest: dict, runtime_profile: str):
    """Every actual floor/motion/tick helper belongs to the same compiled proof as the native holder."""
    for helper in ("NativeDivineTransitNavigation", "NativeDivineTransitMotion", "NativeDivineTransitGround", "NativeDivineTransitSettlement"):
        require("addon/src/gameTest/java/com/huntersandgates/test/" + helper + ".java" in manifest["source_files"]
                and "addon/build/classes/java/gameTest-" + runtime_profile + "/com/huntersandgates/test/" + helper + ".class"
                in manifest["compiled_files"], "The actual native transit/floor/landing observer is absent from its compiled proof")


def verify_run(directory: Path, source_root: Path | None = None, mode="journey"):
    require(mode in ("journey", "entry"), "Unknown Divine evidence scope")
    stem = "npc-divine-" + mode; raw = shared.bounded_bytes(directory / "gametest-results.xml")
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected XML declarations")
    report = ET.fromstring(raw); cases = list(report.iter("testcase"))
    row = verify_evidence(json_read(directory / (stem + "-evidence.json")), mode)
    require(len(cases) == 1 and cases[0].get("name") == row["test"] and cases[0].get("classname") == "huntersgates:empty"
            and not any(list(report.iter(tag)) for tag in ("failure", "error", "skipped")), "Actual Divine native case is missing, duplicated or failed")
    for suite in report.iter("testsuite"):
        require(all(suite.get(k, "0") == "0" for k in ("errors", "failures", "skipped", "disabled")), "Native suite did not fully execute")
    marker = shared.bounded_bytes(directory / "fresh-world.marker", 128).decode().strip()
    require(marker == row["fresh_world_run"], "Evidence belongs to a previous native world")
    manifest_path = directory / (stem + "-source.json")
    source = shared.verify_source_manifest(manifest_path, marker, source_root, additional_sources=EXTRA_SOURCES)
    manifest = json_read(manifest_path)
    require(manifest.get("proof") == mode, "The compiled proof manifest belongs to another Divine gate")
    required = {"NativeDivineEvolutionRuntime", "NativeDivineEvolutionCodec", "NativeDivineParty", "NativeDivineHealthEvidence", "NativeDivineAllyWard"}
    require(all("addon/src/main/java/com/huntersandgates/society/" + name + ".java" in manifest["source_files"]
                and "addon/build/classes/java/main/com/huntersandgates/society/" + name + ".class" in manifest["compiled_files"] for name in required),
            "Actual Divine owner source/compiled bytes are absent")
    fixture = "NativeSocietyDivineJourneyGameTests" if mode == "journey" else "NativeDivineEntryGameTests"
    require("addon/src/gameTest/java/com/huntersandgates/test/" + fixture + ".java" in manifest["source_files"]
            and "addon/build/classes/java/gameTest-" + source["runtime_profile"] + "/com/huntersandgates/test/" + fixture + ".class" in manifest["compiled_files"],
            "The actual native case source/class is absent from its compiled proof")
    verify_transit_sources(manifest, source["runtime_profile"])
    for owner in ("PowerOwnership", "PowerPolicySavedData", "PowerPolicyServer"):
        require("addon/src/main/java/com/huntersandgates/policy/" + owner + ".java" in manifest["source_files"]
                and "addon/build/classes/java/main/com/huntersandgates/policy/" + owner + ".class" in manifest["compiled_files"],
                "Original settings/ownership scope is absent from the compiled proof")
    files = {"native.xml": directory / "gametest-results.xml", "evidence.json": directory / (stem + "-evidence.json"),
             "fresh-world.marker": directory / "fresh-world.marker", "source-manifest.json": manifest_path}
    projection = {}
    if mode == "entry":
        require("addon/src/gameTest/java/com/huntersandgates/test/NativeDivineScopeControls.java" in manifest["source_files"]
                and "addon/build/classes/java/gameTest-" + source["runtime_profile"] + "/com/huntersandgates/test/NativeDivineScopeControls.class"
                in manifest["compiled_files"], "The sequential native controls were not in the actual compiled source")
        controls = {name: json_read(directory / ("npc-divine-scope-" + name + "-evidence.json")) for name in ENTRY_CONTROLS}
        projection = verify_entry_controls(row, controls)
        files.update({"scope-" + name + ".json": directory / ("npc-divine-scope-" + name + "-evidence.json") for name in ENTRY_CONTROLS})
    if mode == "journey":
        names = ("hunter_society.dat", "huntersgates_world_powers.dat", "level.dat", "final-hunter_society.dat", "final-world-powers.dat")
        originals = {name: nbt(directory / "divine-earned-checkpoint" / name) for name in names}
        projection = verify_saved(row, originals)
        files.update({"native-data/" + name: directory / "divine-earned-checkpoint" / name for name in names})
    hashes = {name: hashlib.sha256(shared.bounded_bytes(path, 32 * 1024 * 1024)).hexdigest() for name, path in files.items()}
    return {"schema": 1, "status": "pass", "scope": "native_divine_" + mode, "test": row["test"], "expected": 1, "passed": 1,
            "earned_divine_and_ascension": mode == "journey", "actual_native_file_reopen": mode == "journey", "process_restart_claimed": False,
            "fresh_world_run": marker, "original_artifact_sha256": hashes, **projection, **source}, files


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mode", choices=("journey", "entry"), default="journey")
    parser.add_argument("--run-dir", type=Path)
    parser.add_argument("--source", required=True); parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args(); commit = shared.assert_clean_source(ROOT, args.source)
    result, files = verify_run(args.run_dir or ROOT / "addon/build" / ("gametest-npc-divine-" + args.mode), ROOT, args.mode)
    for name, path in files.items():
        destination = args.output / name; destination.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(path, destination)
    result.update(source_commit=commit, committed_source_clean=True)
    (args.output / "result.json").write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result, indent=2))


if __name__ == "__main__": main()
