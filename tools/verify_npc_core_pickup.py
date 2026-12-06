"""Validate native local core transfer without changing the original acquisition gates."""
from __future__ import annotations

import math

import verify_god_acquisition as shared


def _number(value: object, name: str, minimum: float = 0) -> float:
    shared.require(type(value) in (int, float) and math.isfinite(value) and value >= minimum,
                   "Missing finite native pickup value: " + name)
    return value


def _vector(value: object, name: str) -> list:
    shared.require(type(value) is list and len(value) == 3, "Missing native pickup vector: " + name)
    for component in value:
        _number(component, name, -math.inf)
    return value


def _body(comparison: dict, body: str) -> dict:
    require = shared.require
    require(type(comparison) is dict, "Missing before/after original body snapshots")
    for key in ("same_target_object", "same_navigation_object", "same_path_object", "unchanged"):
        require(comparison.get(key) is True, "Collector changed original combat state: " + key)
    before, after = comparison.get("before"), comparison.get("after")
    require(type(before) is dict and type(after) is dict and before == after,
            "Native target, AI, movement, health and navigation snapshots must remain exactly equal")
    require(before.get("body") == body and before.get("no_ai") is False
            and before.get("alive") is True and before.get("removed") is False,
            "Pickup must retain the exact live AI-enabled original body")
    for key in ("position", "motion"):
        _vector(before.get(key), key)
    require(type(before.get("pose")) is str and before["pose"], "Missing original native pose")
    for key in ("yaw", "pitch"):
        _number(before.get(key), key, -math.inf)
    health = _number(before.get("health"), "health")
    maximum = _number(before.get("maximum_health"), "maximum_health")
    require(0 < health <= maximum, "Native pickup body health is not live")
    _number(before.get("absorption"), "absorption")
    target = before.get("target")
    require(type(target) is dict and type(target.get("present")) is bool, "Missing actual native target snapshot")
    if target["present"]:
        shared.exact_uuid(target.get("id"), "original combat target")
        require(type(target.get("type")) is str and target["type"]
                and type(target.get("alive")) is bool and type(target.get("removed")) is bool,
                "Missing actual target type or lifetime")
        _vector(target.get("position"), "target position")
        target_health = _number(target.get("health"), "target health")
        target_maximum = _number(target.get("maximum_health"), "target maximum_health")
        require(target_health <= target_maximum and target_maximum > 0,
                "Target health exceeds its original native maximum")
        if target["alive"]:
            require(target_health > 0 and target["removed"] is False, "Combat pickup requires an actual surviving target")
    navigation = before.get("navigation")
    require(type(navigation) is dict and all(type(navigation.get(key)) is bool for key in ("done", "stuck", "has_path")),
            "Missing actual native navigation snapshot")
    if navigation["has_path"]:
        nodes = shared.integer(navigation, "nodes", 1, 1_000_000)
        shared.integer(navigation, "next_node", 0, nodes)
        require(type(navigation.get("can_reach")) is bool, "Missing original path reachability")
        _number(navigation.get("distance_to_target"), "path distance_to_target")
        require(all(type(value) is int for value in _vector(navigation.get("target"), "path target")),
                "Native navigation target must remain its original block position")
    return before


def verify_core_pickup(document: dict, acquisition: dict, *, require_combat: bool = False,
                       source_commit: str | None = None) -> bool:
    """Return whether this real successful transfer retained a living combat target."""
    require = shared.require
    body, finder, drop = (acquisition[key] for key in ("npc_raid_body", "npc_profile", "original_core_drop"))
    require(type(document) is dict and document.get("schema") == 1
            and document.get("scope") == "original-native-npc-aegis-phase0-collection"
            and document.get("body") == body and document.get("finder") == finder and document.get("original_drop") == drop,
            "Core collection observation must bind the exact successful original native journey")
    if source_commit is not None:
        require(document.get("source_commit") == source_commit, "Core collection observation belongs to another source commit")
    shared.integer(document, "observation_errors", 0, 0)
    require(document.get("collected") is True, "The actual production tick did not observe a successful core transfer")
    shared.integer(document, "byte_limit", 65_536, 65_536)
    ticks = shared.integer(document, "original_escrow_tick_calls", 1, 800)
    shared.integer(document, "native_post_hook_calls", ticks, 16_000)
    counts = document.get("call_counts")
    require(type(counts) is dict, "Missing wrapped original collection return counts")
    shared.integer(counts, "collectCore:true", 1, 1)
    pickup = document.get("pickup")
    require(type(pickup) is dict and pickup.get("schema") == 1
            and pickup.get("scope") == "actual_production_original_core_transfer"
            and pickup.get("body") == body and pickup.get("finder") == finder and pickup.get("original_drop") == drop
            and pickup.get("collector_returned") is True and pickup.get("snapshot_reads_do_not_replay_authority") is True,
            "Missing actual production original core transfer snapshots")
    native = _body(pickup.get("body_state"), body)
    target = native["target"]
    combat = target["present"] and target["alive"]
    require(type(pickup.get("combat_target_alive")) is bool and pickup["combat_target_alive"] == combat,
            "Combat pickup classification disagrees with the actual pre-call target")
    require(not require_combat or combat, "This native run did not witness core collection during live combat")
    shared.integer(pickup, "navigation_move_calls", 0, 0)
    guards = pickup.get("production_guards")
    require(type(guards) is dict and guards.get("pickup_delay") is False and guards.get("line_of_sight") is True
            and guards.get("identity") is True and guards.get("owner_returns") == [finder, finder],
            "Original delay, visibility, identity and both witnessed owner checks must pass in production")
    distance = _number(guards.get("distance_squared"), "actual production pickup distance")
    require(distance <= 4, "Original two-block pickup radius was exceeded")
    before, after = pickup.get("drop_before"), pickup.get("drop_after")
    require(type(before) is dict and type(after) is dict and before.get("id") == drop and after.get("id") == drop,
            "Transfer replaced the original physical drop identity")
    require(before.get("exact_loaded_entity") is True and before.get("original_lot_present") is False
            and before.get("removed") is False and before.get("alive") is True
            and before.get("item") == "huntersgates:aegis_core" and type(before.get("count")) is int and before["count"] == 1,
            "The collector must begin with one real loaded original core and no escrow duplicate")
    drop_position = _vector(before.get("position"), "original drop position")
    require(math.isclose(sum((left - right) ** 2 for left, right in zip(native["position"], drop_position)),
                         distance, rel_tol=1e-9, abs_tol=1e-9),
            "Production distance does not match the actual body and original drop positions")
    require(after.get("removed") is True and after.get("alive") is False and after.get("item") == "minecraft:air"
            and type(after.get("count")) is int and after["count"] == 0 and after.get("position") == drop_position,
            "Original local pickup must remove and empty the same physical drop without moving it")
    lots = shared.integer(pickup, "lots_before", 0, 511)
    shared.integer(pickup, "lots_after", lots + 1, lots + 1)
    lot = pickup.get("lot")
    require(type(lot) is dict and lot.get("present") is True and lot.get("id") == drop
            and lot.get("owner_kind") == "HUNTER" and lot.get("owner") == finder and lot.get("status") == "STORED"
            and type(lot.get("count")) is int and lot["count"] == 1
            and lot.get("exact_original_stack") is True and lot.get("exact_original_encoding") is True,
            "The sole original stack must enter the original finder's same-UUID native lot exactly once")
    replay = pickup.get("replay")
    require(type(replay) is dict and replay.get("scope") == "removed_original_refusal_check"
            and replay.get("accepted") is False and replay.get("body_unchanged") is True
            and replay.get("drop_unchanged") is True and replay.get("same_original_lot") is True,
            "Replaying the removed original must fail without changing combat, the drop or its original lot")
    shared.integer(replay, "lots_before", lots + 1, lots + 1)
    shared.integer(replay, "lots_after", lots + 1, lots + 1)
    changes = shared.integer(replay, "commerce_changes_before", 0, 2**63 - 1)
    shared.integer(replay, "commerce_changes_after", changes, changes)
    waits = shared.integer(document, "combat_navigation_waits", 0, ticks)
    shared.integer(document, "combat_navigation_failures", 0, 0)
    for key in ("first_combat_navigation_wait", "last_combat_navigation_wait"):
        wait = document.get(key)
        if waits == 0:
            require(wait == {}, "Unobserved combat navigation waits must not be invented")
            continue
        require(type(wait) is dict and wait.get("preserved") is True,
                "Every observed distant combat wait must preserve native navigation")
        require(_number(wait.get("distance_squared"), "combat wait distance") > 4,
                "Combat navigation refusal belongs only to the original out-of-range branch")
        shared.integer(wait, "navigation_move_calls", 0, 0)
        state = _body(wait.get("body"), body)
        require(state["target"]["present"] and state["target"]["alive"],
                "Combat navigation wait must retain its exact original living target")
    return combat
