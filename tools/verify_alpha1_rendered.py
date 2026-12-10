"""Verify source-bound Alpha 1 rendered components; never grant release acceptance.

Actual PNG pixels are decoded with the existing city framebuffer reader. Native
assertions remain assertions from the pinned fixture, not independent proof that
an automated component was natural survival or that a human approved its images.
"""
from __future__ import annotations

import argparse
from collections import Counter
from datetime import datetime
import hashlib
import json
import math
from pathlib import Path
import re
import struct
import uuid
import zlib

import alpha1_profile
from verify_city_smoke import _paeth, png_measurements

ROOT = Path(__file__).resolve().parents[1]
PROFILE = "alpha1-awakening-v1"
SEED = 9
COUNTRY_SIZE = 1024
FRAMES = (
    "01-creation", "02-first-spawn", "03-evaluator", "04-association", "05-shop-before", "06-shop-after",
    "07-workshop", "08-crafted-equipment", "09-native-waystones", "10-waystone-arrival", "11-food-recovery", "12-reopened",
)
ATTESTATIONS = (
    "normal_production_world", "unmodified_association_spawn", "native_evaluator_opened", "native_evaluation_accepted",
    "native_association_view", "native_association_registered", "native_onboarding_retained",
    "finite_paid_purchases", "native_equipment_crafted", "native_block_discovery", "native_menu_travel",
    "native_food_consumed", "same_world_reopened", "native_identity_retained", "private_gold_unchanged", "clean_shutdown",
)
SETTINGS = "com.huntersandgates.client.settings."
SCREENS = dict(zip(FRAMES, (
    SETTINGS + "CountryScreen", "native_world", "net.solocraft.client.gui.system.HunterEvaluationScreen",
    SETTINGS + "SocietyScreen", SETTINGS + "CityTerminalScreen", SETTINGS + "CityTerminalScreen",
    SETTINGS + "CityTerminalScreen", "native_world", "net.blay09.mods.waystones.client.gui.screen.WaystoneSelectionScreen",
    "native_world", "native_world", "native_world",
)))
HUBS = ("f/0/0/association/0", "f/0/1/association/0")
NATIVE_HUB_FIELDS = set("native_id lower_native_id upper_native_id owner lower_owner upper_owner expected_owner dimension base anchor lower_block upper_block lower_half upper_half".split())
SHOP, WORKSHOP = "f/0/0/shop/0", "f/0/0/workshop/0"
VERSIONS = {"huntersgates": alpha1_profile.VERSION, "sololeveling": "1.3.3", "hunter_society": "0.17.0.14",
            "waystones": "21.1.48", "balm": "21.0.68", "lostcities": "1.21-8.4.8"}
TOP_FIELDS = set("schema kind status source_commit run_id recorded_at world_folder natural_progression human_visual_acceptance scope fixture_inputs observations transactions required_attestations attestations required_frames screenshots checks relocations relocation_limit explicit_chunk_requests explicit_chunk_limit native_waystone_ids versions".split())
CHECKPOINTS = (
    "verify actual native animation resources and cache",
    "verify safe native seed default", "select actual normal world and survival",
    "exercise recoverable unsupported seed choice", "native setup correction screen ready",
    "apply supported setup before any save creation", "corrected native creation screen restored",
    "verify implicit compact settlement choice", "saved 01-creation",
    "attest production world and untouched first spawn", "first spawn synchronized",
    "native startup announcements expired", "saved 02-first-spawn",
    "walk through the real Association doorway", "observe native evaluation session without grants",
    "native evaluation contact phase ready", "hold the native evaluator contact chamber",
    "native evaluation reaches its original decision", "release completed native evaluator contact",
    "accept the original native evaluation result", "native evaluation committed one original result", "saved 03-evaluator",
    "close accepted native evaluation record", "native evaluation session retired",
    "walk back to the public forecourt", "verify physical Association scope",
    "register through the actual Association control", "native Association registration committed",
    "collect the actual Association license", "native Association license delivered once", "saved 04-association",
    "record explicit public test funding", "saved 05-shop-before", "native bread purchase settled", "saved 06-shop-after",
    "saved 07-workshop", "native iron_ingot purchase settled", "native iron_ingot purchase settled",
    "native stick purchase settled", "attest four native paid purchases", "native crafting consumed paid materials",
    "saved 08-crafted-equipment", "native hub 0 activation recorded", "native hub 1 activation recorded",
    "record native zero-cost travel baseline", "saved 09-native-waystones",
    "native Waystone teleport reached first Association", "view actual first arrival destination", "saved 10-waystone-arrival", "record explicit hunger input",
    "native meal use faces clear air", "native food consumption restored hunger", "saved 11-food-recovery", "checkpoint existing owners before native save",
    "server fully closed before reopen", "reopen exact saved native world", "attest same world and retained authorities",
    "native reopen travel reached original second hub", "verify original second native blocks and binding", "view actual reopened destination", "saved 12-reopened",
    "native server closed cleanly", "attest terminal result",
)
SHA = re.compile(r"[a-f0-9]{64}\Z")
ITEM = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+\Z")
LONG_MAX = 9_223_372_036_854_775_807
ANIMATION_DONOR = "sololeveling:animations/beru_final.animation.json"
ANIMATION_DONOR_SHA = "7f434472cbd56985efb2fc6e083cdbe7a363e8b2785cb7a726c57bd5d4eb085f"
ANIMATION_RESOURCES = (
    {"id": "sololeveling:animations/beru_lucid.animation.json",
     "source_sha256": "9074f14303dc74dfd46deb1af1015fa395c8340b3e0649e713d88e31b65d0189",
     "loaded_sha256": "d3ccef329c3a9a58ed5e5fb144ae47b77da56015e8acb69db6dc7d2e824b0417",
     "source_sequence_names": ["attack", "attack2", "dead", "death", "flyattack", "flying", "hurt", "idle", "scream", "special_attack", "start_flying", "walking"],
     "restored_static_channels": 65, "omitted_static_channels": 0, "preserved_channels": 232, "preserved_keyed_channels": 215,
     "provenance": "same pinned SLR authored beru_final channels"},
    {"id": "sololeveling:animations/nocsy_skeleton_necromancer.animation.json",
     "source_sha256": "fb2b960ff10a59d8f713b7a24b084ac308f16763d225712a2ff710e6625b3396",
     "loaded_sha256": "d383a501a599f56f304e580170dbb8adfa582c90903ac5d4be55d7b23406b5b1",
     "source_sequence_names": ["death", "idle", "lantern_attack", "lantern_summoning", "projectile", "repulsion", "rush", "scepter_attack", "soul_breath", "teleport", "walk"],
     "restored_static_channels": 0, "omitted_static_channels": 9, "preserved_channels": 156, "preserved_keyed_channels": 156,
     "provenance": "malformed static channel omission; native bind pose"},
)
ANIMATION_COMPARISONS = ("native_resource_policy_equal", "native_cache_equal", "native_preserved_channels_equal",
                        "native_restored_channels_equal", "native_omitted_channels_empty")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def mapping(value, name):
    require(type(value) is dict, name + " must be an object")
    return value


def integer(value, low, high, name):
    require(type(value) is int and low <= value <= high, name + " must be a bounded integer")
    return value


def number(value, low, high, name):
    require(type(value) in (int, float) and low <= value <= high and math.isfinite(value),
            name + " must be a finite bounded number")
    return value


def identity(value, name):
    require(type(value) is str and re.fullmatch(r"[a-f0-9-]{36}", value) is not None,
            name + " requires a canonical native UUID")
    try:
        parsed = uuid.UUID(value)
    except ValueError as error:
        raise ValueError(name + " requires a canonical native UUID") from error
    require(str(parsed) == value and parsed.int != 0, name + " requires a nonempty canonical native UUID")
    return value


def sha(value, name):
    require(type(value) is str and SHA.fullmatch(value) is not None and value != "0" * 64,
            name + " requires a nonempty SHA-256")
    return value


def position(value, name):
    require(type(value) is list and len(value) == 3, name + " requires three block coordinates")
    for index, bound in enumerate((30_000_000, 2048, 30_000_000)):
        integer(value[index], -bound, bound, name)
    return value


def distance(a, b):
    return sum((x - y) ** 2 for x, y in zip(a, b))


def read(path, minimum=1, maximum=8 * 1024 * 1024):
    require(path.is_file() and not path.is_symlink(), "Missing original regular evidence: " + str(path))
    require(minimum <= path.stat().st_size <= maximum, "Invalid evidence size: " + path.name)
    with path.open("rb") as stream:
        raw = stream.read(maximum + 1)
    require(minimum <= len(raw) <= maximum, "Invalid evidence size: " + path.name)
    return raw


def _unique(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate JSON evidence field: " + key)
        result[key] = value
    return result


def _nonfinite(value):
    raise ValueError("Non-finite JSON evidence: " + value)


def document(path):
    return mapping(json.loads(read(path).decode("utf-8"), object_pairs_hook=_unique, parse_constant=_nonfinite), path.name)


def evidence_digest(path, raw):
    return {"file": path.name, "size": len(raw), "sha256": hashlib.sha256(raw).hexdigest()}


def _pixel_digest(data, width, height, *, require_arrival_detail=False):
    """Canonical RGB identity after png_measurements has validated every byte.

    Recompression, an ancillary comment or RGBA encoding cannot disguise a
    reused framebuffer as another required capture. Bounds/CRC/format/filters
    are owned by the existing decoder called before this supplemental digest.
    """
    channels = 3 if data[25] == 2 else 4
    offset, compressed = 8, bytearray()
    while offset < len(data):
        length = struct.unpack_from(">I", data, offset)[0]
        if data[offset + 4:offset + 8] == b"IDAT":
            compressed.extend(data[offset + 8:offset + 8 + length])
        offset += length + 12
    pixels = zlib.decompress(compressed)
    stride, result = width * channels, hashlib.sha256()
    previous = bytearray(stride)
    world_colors = set()
    for y in range(height):
        start = y * (stride + 1)
        mode, row = pixels[start], bytearray(pixels[start + 1:start + stride + 1])
        if mode:
            for index in range(stride):
                left = row[index - channels] if index >= channels else 0
                up = previous[index]
                upper_left = previous[index - channels] if index >= channels else 0
                predictor = left if mode == 1 else up if mode == 2 else (left + up) // 2 if mode == 3 else _paeth(left, up, upper_left)
                row[index] = (row[index] + predictor) & 255
        if require_arrival_detail and 187 <= y < 560 and (y - 187) % 11 == 0:
            world_colors.update(bytes(row[x * channels:x * channels + 3]) for x in range(480, 1120, 11))
        if channels == 3:
            result.update(row)
        else:
            rgb = bytearray(width * 3)
            rgb[0::3], rgb[1::3], rgb[2::3] = row[0::4], row[1::4], row[2::4]
            result.update(rgb)
        previous = row
    if require_arrival_detail:
        require(len(world_colors) > 32, "Arrival framebuffer lacks visible world detail outside its HUD")
    return result.hexdigest()


def _runtime(runtime, source):
    require(runtime.get("profile") == PROFILE and runtime.get("source_commit") == source,
            "Runtime source/profile differs from the rendered source")
    require(runtime.get("production_configuration") == "profiles/alpha1-awakening/overrides",
            "Original production configuration is required")
    selected = runtime.get("game_test_profile")
    require(type(selected) is str and selected.startswith(PROFILE + "-pack-cities-no-transport-society-"),
            "The complete reduced runtime with Society is required")
    expected = {pin["filename"]: (pin["sha256"], pin["size"]) for pin in alpha1_profile.runtime_pins(ROOT)}
    rows = runtime.get("third_party")
    require(type(rows) is list and len(rows) == len(expected), "Complete exact runtime dependency inventory is required")
    actual = {}
    for value in rows:
        row = mapping(value, "Runtime dependency")
        name = row.get("filename")
        require(type(name) is str and name in expected and name not in actual, "Foreign or duplicate runtime dependency")
        actual[name] = (sha(row.get("sha256"), name), integer(row.get("size"), 1, LONG_MAX, name))
    require(actual == expected, "Runtime dependency hashes or sizes changed")
    artifacts = runtime.get("runtime_artifacts")
    require(type(artifacts) is list and all(type(name) is str for name in artifacts)
            and Counter(artifacts) == Counter(expected.keys()), "Runtime artifacts contain an omission, duplicate or physical transport input")


def _checks(report, log):
    checks = report.get("checks")
    require(type(checks) is list and 40 <= len(checks) <= 300
            and all(type(value) is str and 0 < len(value) <= 300 for value in checks), "Completed native checks are missing or malformed")
    start = 0
    for checkpoint in CHECKPOINTS:
        try:
            start = checks.index(checkpoint, start) + 1
        except ValueError as error:
            raise ValueError("Missing or out-of-order native checkpoint: " + checkpoint) from error
    require(checks[-1] == "attest terminal result", "Native result is not terminal after final server shutdown")
    for key, count in Counter(CHECKPOINTS).items():
        require(checks.count(key) == count, "Missing or repeated original checkpoint: " + key)
    successes = re.findall(r"HUNTERS_GATES_ALPHA1_CLIENT_PASSED: (\d+) checks, (\d+) frames", log)
    require(successes == [(str(len(checks)), str(len(FRAMES)))], "Exactly one matching original terminal log marker is required")
    for failure in ("HUNTERS_GATES_ALPHA1_CLIENT_FAILED", "HUNTERS_GATES_CITY_WATCHDOG_FAILED",
                    "HUNTERS_GATES_CITY_WATCHDOG_REPORT_ERROR", "HUNTERS_GATES_CITY_WATCHDOG_DUMP_ERROR",
                    "Encountered an unexpected exception", "Exception in server tick loop", "Minecraft has crashed!",
                    "This crash report has been saved to:", "Cannot write Alpha rendered evidence"):
        require(failure not in log, "Original rendered log contains failure: " + failure)


def _snapshots(observed):
    required = {"public_credits", "inventory", "food", "saturation", "experience_level", "experience_total", "experience_progress"}
    snapshots = []
    for key in ("before_save", "after_reopen"):
        state = mapping(observed.get(key), key)
        require(set(state) == required, key + " has an incomplete or unknown persistence schema")
        integer(state["public_credits"], 0, LONG_MAX, key + " wallet")
        inventory = mapping(state["inventory"], key + " inventory")
        require(len(inventory) <= 128, "Inventory observation exceeds the native fixture bound")
        for item, count in inventory.items():
            require(ITEM.fullmatch(item) is not None, "Invalid inventory item identity")
            integer(count, 1, 1_000_000, "Inventory count")
        require(inventory.get("minecraft:iron_sword") == 1 and all(
            inventory.get(item, 0) == 0 for item in ("minecraft:bread", "minecraft:iron_ingot", "minecraft:stick")),
            "Reopened inventory must retain the crafted sword and consumed paid materials/meal")
        integer(state["food"], 0, 20, key + " food")
        number(state["saturation"], 0, 20, key + " saturation")
        integer(state["experience_level"], 0, 2_147_483_647, key + " XP level")
        integer(state["experience_total"], 0, 2_147_483_647, key + " XP total")
        number(state["experience_progress"], 0, 1, key + " XP progress")
        snapshots.append(state)
    require(snapshots[0] == snapshots[1], "Native inventory, wallet, food or XP changed across reopen")
    require(observed.get("reopen_native_item_components_equal") is True,
            "Original native item-component equality assertion is absent")
    return snapshots[0]


def _world_and_actions(report, seed):
    observed = mapping(report.get("observations"), "Native observations")
    _native_animation_cache(observed)
    _initial_hud(observed)
    world = mapping(observed.get("world"), "Native world")
    for key, value in {"seed": seed, "country_count": 1, "country_size": COUNTRY_SIZE,
                       "regional_sites": 1, "planned_facilities": 24}.items():
        require(type(world.get(key)) is int and world[key] == value, "Wrong normal-world setup: " + key)
    require(world.get("preset") == "minecraft:normal" and world.get("commands") is False,
            "Original normal world with commands disabled is required")
    sha(world.get("plan_fingerprint"), "Original settlement plan")
    spawn = position(world.get("spawn"), "Untouched first spawn")
    number(observed.get("original_private_gold"), 0, 1e300, "Original private System Gold")
    facilities = {name.removeprefix("facility_"): value for name, value in observed.items() if name.startswith("facility_")}
    require(set(facilities) == {*HUBS, SHOP, WORKSHOP}, "Both real Associations, shop and workshop are required")
    for name, kind in [(hub, "ASSOCIATION") for hub in HUBS] + [(SHOP, "SHOP"), (WORKSHOP, "WORKSHOP")]:
        facility = mapping(facilities[name], name)
        require(facility.get("kind") == kind and facility.get("construction_complete") is True
                and facility.get("native_counter") is True, "Facility lacks actual construction/counter evidence: " + name)
        entrance, terminal = position(facility.get("entrance"), name), position(facility.get("terminal"), name)
        delta = tuple(b - a for a, b in zip(entrance, terminal))
        require(delta in ((3, 0, 0), (0, 0, 3)), "Generated terminal must retain its original public offset")
    require(distance(spawn, facilities[HUBS[0]]["entrance"]) <= 4, "Untouched native spawn left its original Association")
    evaluation = mapping(observed.get("evaluation"), "Native evaluation")
    identity(evaluation.get("session"), "Native evaluation session")
    require(type(evaluation.get("phase")) is int and evaluation["phase"] == 8, "Original evaluator must reach COMPLETE")
    station = position(evaluation.get("station"), "Native evaluator station")
    require(distance(station, facilities[HUBS[0]]["entrance"]) == 16
            and station[1] == facilities[HUBS[0]]["entrance"][1], "Evaluator left its generated four-block lobby position")
    require(evaluation.get("acceptance") == "native contact hold and accepted original result",
            "Actual native contact and accepted result are required; no full survival claim")
    phases = evaluation.get("observed_phases")
    require(type(phases) is list and all(type(phase) is str for phase in phases)
            and len(phases) == len(set(phases))
            and {"BOOT", "CONTACT", "SCAN", "CLASS_REVEAL", "RANK_REVEAL", "DECISION", "COMPLETE"} <= set(phases)
            <= {"BOOT", "CONTACT", "SCAN", "CLASS_REVEAL", "RANK_REVEAL", "SETTLE", "DECISION", "COMPLETE", "STYLE_REVEAL"},
            "Original unmodified evaluator phases were not observed")
    onboarding = _onboarding(observed)
    equipment = mapping(observed.get("equipment"), "Native equipment")
    require(equipment == {"item": "minecraft:iron_sword", "count": 1,
                          "source": "native 3x3 recipe from purchased finite materials", "native_hunter_drop_progression": "not_claimed"}
            and type(equipment.get("count")) is int, "Original native paid-material crafting observation is required")
    food = mapping(observed.get("food"), "Native meal")
    require(food.get("item") == "minecraft:bread" and type(food.get("paid_quantity")) is int and food["paid_quantity"] == 1
            and type(food.get("remaining")) is int and food["remaining"] == 0
            and type(food.get("input_hunger")) is int and food["input_hunger"] == 8, "Original purchased meal consumption is missing")
    integer(food.get("hunger_after"), 9, 20, "Native food recovery")
    number(food.get("saturation_after"), 0, 20, "Native food saturation")
    snapshot = _snapshots(observed)
    require(all(snapshot["inventory"].get(item) == count for item, count in onboarding["inventory"].items()),
            "Original onboarding items did not survive native save/reopen")
    _inputs_and_payments(report, facilities, snapshot)
    require(report["fixture_inputs"][0]["before"] == onboarding["public_credits"],
            "Controlled funding must start at the original onboarding balance")
    _waystones(report, observed, facilities, snapshot)
    return observed


def _native_animation_cache(observed):
    cache = mapping(observed.get("native_animation_cache"), "Actual native animation cache")
    fields = {"schema", "method", "sololeveling_version", "geckolib_version", "resources", "control",
              "fixture_cache_writes", "fixture_resource_writes", "combat_visual_acceptance"}
    require(set(cache) == fields, "Native animation cache has missing or unknown observations")
    require(type(cache["schema"]) is int and cache["schema"] == 1
            and cache["method"] == "actual FileLoader contents and existing GeckoLib cache"
            and cache["sololeveling_version"] == "1.3.3" and cache["geckolib_version"] == "4.9.5",
            "Native animation loader or original owner identity is missing")
    for key in ("fixture_cache_writes", "fixture_resource_writes"):
        integer(cache[key], 0, 0, "Read-only animation observation " + key)
    require(cache["combat_visual_acceptance"] == "not_claimed", "A cache observation cannot claim creature combat or visual acceptance")
    targets = cache["resources"]
    require(type(targets) is list and len(targets) == 2, "Both original repaired animation resources are mandatory")
    for row, expected in zip(targets, ANIMATION_RESOURCES):
        row = mapping(row, "Native animation resource")
        require(set(row) == set(expected) | {"cached_sequence_names"} | set(ANIMATION_COMPARISONS),
                "Native animation resource has missing or unknown observations")
        for key, value in expected.items():
            require(type(row[key]) is type(value) and row[key] == value, "Original native animation contract changed: " + key)
        require(row["cached_sequence_names"] == expected["source_sequence_names"],
                "Native cache does not contain every original sequence exactly once")
        for key in ANIMATION_COMPARISONS:
            require(row[key] is True, "Native animation track or cache comparison failed: " + key)
    control = mapping(cache["control"], "Original native animation control")
    require(control == {"id": ANIMATION_DONOR, "source_sha256": ANIMATION_DONOR_SHA, "loaded_sha256": ANIMATION_DONOR_SHA,
                        "cached_sequence_names": [name for name in ANIMATION_RESOURCES[0]["source_sequence_names"] if name != "flyattack"],
                        "native_cache_equal": True, "resource_unchanged": True}
            and control["native_cache_equal"] is True and control["resource_unchanged"] is True,
            "The unrelated authored donor must remain unchanged in the actual native loader and cache")


def _initial_hud(observed):
    hud = mapping(observed.get("initial_hud_settled"), "Original first-spawn HUD")
    fields = {"gui_tick_started", "gui_tick_observed", "waited_gui_ticks", "title_ticks_remaining",
              "overlay_ticks_remaining", "youngest_chat_age_ticks", "retained_chat_messages",
              "queued_chat_messages", "native_ui_cleared", "hide_gui"}
    require(set(hud) == fields, "First-spawn HUD has an incomplete or unknown native observation schema")
    start = integer(hud["gui_tick_started"], 0, 2_147_483_647, "Native HUD start tick")
    end = integer(hud["gui_tick_observed"], start, 2_147_483_647, "Native HUD observed tick")
    waited = integer(hud["waited_gui_ticks"], 240, 2_147_483_647, "Native HUD settling ticks")
    require(waited == end - start, "Native HUD settling duration disagrees with its original GUI clock")
    for key in ("title_ticks_remaining", "overlay_ticks_remaining", "queued_chat_messages"):
        integer(hud[key], 0, 0, "Original HUD " + key)
    retained = integer(hud["retained_chat_messages"], 0, 100, "Retained native chat messages")
    if retained == 0:
        integer(hud["youngest_chat_age_ticks"], -1, -1, "Absent native chat age")
    else:
        integer(hud["youngest_chat_age_ticks"], 200, 2_147_483_647, "Youngest naturally expired native chat")
    require(hud["native_ui_cleared"] is False and hud["hide_gui"] is False,
            "First-spawn presentation must wait for native announcements without clearing or hiding them")


def _onboarding(observed):
    row = mapping(observed.get("onboarding"), "Generated native onboarding")
    require(set(row) == {"player", "before", "after_evaluation", "after_registration", "method", "fixture_inputs_before",
                         "relocations_before", "explicit_chunk_requests_before", "session_retired"},
            "Generated onboarding has incomplete or unknown evidence fields")
    player = identity(row["player"], "Actual onboarding player")
    require(row["method"] == "native evaluator mouse hold and buttons; generated Association row controls"
            and row["session_retired"] is True, "Onboarding must use actual controls and retire its original session")
    for key in ("fixture_inputs_before", "relocations_before", "explicit_chunk_requests_before"):
        require(type(row[key]) is int and row[key] == 0, "Onboarding must precede fixture setup: " + key)
    fields = {"native_class", "native_rank", "level", "xp", "private_gold", "public_credits", "native_xp", "system", "job",
              "initial_complete", "rewards_applied", "hunter_id_count", "hunter_id_holder", "license_count", "license_holder",
              "registered", "registered_rank", "inventory"}
    states = []
    for key in ("before", "after_evaluation", "after_registration"):
        state = mapping(row[key], "Onboarding " + key)
        require(set(state) == fields, "Incomplete original onboarding state: " + key)
        integer(state["native_class"], 0, 6, "Original native class")
        integer(state["native_rank"], 0, 6, "Original native rank")
        for name in ("level", "xp", "private_gold"):
            number(state[name], 0, 1e300, "Onboarding " + name)
        integer(state["public_credits"], 0, LONG_MAX, "Onboarding public Credits")
        require(state["system"] is False and type(state["job"]) in (int, float) and state["job"] == 0,
                "Native onboarding must not grant System or a job")
        for flag in ("initial_complete", "rewards_applied", "registered"):
            require(type(state[flag]) is bool, "Onboarding flag must be a boolean: " + flag)
        integer(state["hunter_id_count"], 0, 1, "Original native Hunter ID count")
        integer(state["license_count"], 0, 1, "Original bound Association license count")
        xp = mapping(state["native_xp"], "Onboarding vanilla XP")
        require(set(xp) == {"level", "total", "progress"}, "Incomplete native XP state")
        integer(xp["level"], 0, 2_147_483_647, "Native XP level")
        integer(xp["total"], 0, 2_147_483_647, "Native XP total")
        number(xp["progress"], 0, 1, "Native XP progress")
        inventory = mapping(state["inventory"], "Original onboarding inventory")
        require(len(inventory) <= 128, "Unbounded onboarding inventory")
        for item, count in inventory.items():
            require(type(item) is str and ITEM.fullmatch(item) is not None, "Unknown onboarding item identity")
            integer(count, 1, 1_000_000, "Onboarding item count")
        states.append(state)
    before, evaluated, registered = states
    require(before["native_class"] == before["native_rank"] == before["hunter_id_count"] == before["license_count"] == 0
            and before["initial_complete"] is before["rewards_applied"] is before["registered"] is False
            and before["hunter_id_holder"] == before["license_holder"] == before["registered_rank"] == "",
            "Generated onboarding did not start with a fresh unevaluated, unregistered player")
    require(before["private_gold"] == observed.get("original_private_gold"), "Onboarding Gold differs from untouched native spawn")
    for state in (evaluated, registered):
        require(all(state[key] == before[key] for key in ("level", "xp", "private_gold", "public_credits", "native_xp")),
                "Native onboarding supplied XP, levels or money")
        require(1 <= state["native_class"] <= 6 and 1 <= state["native_rank"] <= 6
                and state["initial_complete"] is state["rewards_applied"] is True
                and state["hunter_id_count"] == 1 and state["hunter_id_holder"] == player,
                "Original native result and single player-bound Hunter ID are required")
    require(evaluated["registered"] is False and evaluated["license_count"] == 0
            and evaluated["license_holder"] == evaluated["registered_rank"] == "",
            "Evaluation cannot substitute for ordinary Association registration")
    require(registered["native_class"] == evaluated["native_class"] and registered["native_rank"] == evaluated["native_rank"]
            and registered["registered"] is True and registered["license_count"] == 1 and registered["license_holder"] == player
            and registered["registered_rank"] == ("", "E", "D", "C", "B", "A", "S")[evaluated["native_rank"]],
            "Association license must preserve its original player's evaluated class and rank")
    expected = dict(before["inventory"])
    require(not any(item in expected for item in ("sololeveling:hunter_id", "huntersgates:hunter_license")),
            "Fresh onboarding already carried an issued credential")
    expected["sololeveling:hunter_id"] = 1
    starter = {2: "mage", 3: "fighter", 4: "tanker", 5: "healer", 6: "ranger"}.get(evaluated["native_class"])
    if starter:
        item = "sololeveling:" + starter + "_starterpack"
        expected[item] = expected.get(item, 0) + 1
    require(evaluated["inventory"] == expected, "Evaluation inventory differs from its actual original unopened native rewards")
    expected["huntersgates:hunter_license"] = 1
    require(registered["inventory"] == expected, "Association registration supplied missing or extra inventory")
    require(observed.get("reopen_onboarding_identity_equal") is True, "Native onboarding identity was not retained after reopen")
    return registered


def _inputs_and_payments(report, facilities, snapshot):
    inputs = report.get("fixture_inputs")
    require(type(inputs) is list and 3 <= len(inputs) <= 14, "Controlled inputs must be explicitly recorded")
    kinds = Counter()
    funding = None
    relocation_reasons = []
    for value in inputs:
        entry = mapping(value, "Controlled input")
        kind = entry.get("kind")
        require(kind in ("test_public_funding", "test_observation_relocation", "test_hunger_input"),
                "Undeclared or obsolete XP/progression grant input")
        kinds[kind] += 1
        if kind == "test_public_funding":
            require(type(entry.get("amount")) is int and entry["amount"] == 1000 and entry.get("earned") is False,
                    "Exactly 1000 unearned public test Credits must be disclosed")
            before, after = integer(entry.get("before"), 0, LONG_MAX, "Funding before"), integer(entry.get("after"), 0, LONG_MAX, "Funding after")
            require(after - before == 1000, "Public funding arithmetic differs from its declared input")
            funding = entry
        elif kind == "test_hunger_input":
            integer(entry.get("before"), 0, 20, "Hunger before")
            require(type(entry.get("after")) is int and entry["after"] == 8
                    and type(entry.get("saturation_after")) in (int, float) and entry["saturation_after"] == 0
                    and entry.get("natural_depletion") is False, "Controlled hunger input was not disclosed accurately")
        else:
            require(entry.get("natural_exploration") is False and type(entry.get("reason")) is str,
                    "Observation relocation cannot claim natural exploration")
            position(entry.get("from"), "Relocation source")
            target = position(entry.get("to"), "Relocation destination")
            relocation_reasons.append(entry["reason"])
            destination = {"shop": SHOP, "workshop": WORKSHOP, "first Association discovery": HUBS[0],
                           "second Association discovery": HUBS[1]}.get(entry["reason"])
            if destination:
                require(target == facilities[destination]["entrance"], "Relocation left its actual service entrance")
    require(kinds["test_public_funding"] == kinds["test_hunger_input"] == 1, "Funding and hunger inputs must each occur once")
    require(relocation_reasons == ["shop", "workshop", "native crafting interaction", "first Association discovery", "second Association discovery"],
            "Original bounded observation relocations are missing, repeated or changed")
    require(inputs[0]["kind"] == "test_public_funding" and inputs[-1]["kind"] == "test_hunger_input",
            "Controlled setup order differs from the original native journey")
    for name in ("relocations", "explicit_chunk_requests"):
        require(integer(report.get(name), 1, 12, name) == kinds["test_observation_relocation"],
                "Every relocation must account for its actual single explicit chunk request")
    require(type(report.get("relocation_limit")) is int and report["relocation_limit"] == 12
            and type(report.get("explicit_chunk_limit")) is int and report["explicit_chunk_limit"] == 12,
            "Original observation/chunk bounds were changed")
    purchases = report.get("transactions")
    require(type(purchases) is list and len(purchases) == 4, "Exactly four actual finite purchases are required")
    wallet, stock = funding["after"], {}
    expected = ((SHOP, "minecraft:bread"), (WORKSHOP, "minecraft:iron_ingot"),
                (WORKSHOP, "minecraft:iron_ingot"), (WORKSHOP, "minecraft:stick"))
    for value, (facility, item) in zip(purchases, expected):
        purchase = mapping(value, "Finite purchase")
        require(purchase.get("facility") == facility and purchase.get("item") == item
                and type(purchase.get("quantity")) is int and purchase["quantity"] == 1, "Native finite purchase identity or quantity changed")
        price = integer(purchase.get("price"), 1, LONG_MAX, "Advertised price")
        before, after = integer(purchase.get("wallet_before"), 0, LONG_MAX, "Wallet before"), integer(purchase.get("wallet_after"), 0, LONG_MAX, "Wallet after")
        require(before == wallet and after == before - price, "Native purchase wallet chain or exact debit is inconsistent")
        wallet = after
        before, after = integer(purchase.get("stock_before"), 1, 1_000_000, "Stock before"), integer(purchase.get("stock_after"), 0, 1_000_000, "Stock after")
        require(after == before - 1 and ((facility, item) not in stock or stock[(facility, item)] == before),
                "Finite stock decrement or repeated material purchase is inconsistent")
        stock[(facility, item)] = after
    require(wallet == snapshot["public_credits"], "Reopened wallet does not conserve the four actual native payments")


def _hub_owner(plan_fingerprint, facility):
    # Exact Java UUID.nameUUIDFromBytes UTF-8 convention, without a UUID namespace.
    name = "huntersgates:alpha1-hub:" + plan_fingerprint + ":" + facility
    return str(uuid.UUID(bytes=hashlib.md5(name.encode("utf-8"), usedforsecurity=False).digest(), version=3))


def _waystones(report, observed, facilities, snapshot):
    ids = mapping(report.get("native_waystone_ids"), "Original native Waystones")
    require(set(ids) == set(HUBS), "Exactly the two original Association Waystones are required")
    require(len({identity(value, "Native Waystone") for value in ids.values()}) == 2, "The two native Waystones must be distinct")
    hubs = {key.removeprefix("native_hub_"): value for key, value in observed.items() if key.startswith("native_hub_")}
    require(set(hubs) == set(HUBS), "Both original generated native hub block pairs are required exactly once")
    for index, facility in enumerate(HUBS):
        hub = mapping(hubs[facility], "Original native hub " + facility)
        require(set(hub) == NATIVE_HUB_FIELDS, "Native hub has an incomplete or unknown block-pair proof: " + facility)
        for key in ("native_id", "lower_native_id", "upper_native_id"):
            require(identity(hub[key], "Native hub " + key) == ids[facility],
                    "Both native block halves must retain the original discovered Waystone identity: " + facility)
        owner = _hub_owner(observed["world"]["plan_fingerprint"], facility)
        for key in ("owner", "lower_owner", "upper_owner", "expected_owner"):
            require(identity(hub[key], "Native hub " + key) == owner,
                    "Native hub owner must be derived from its original plan and facility: " + facility)
        entrance, terminal = facilities[facility]["entrance"], facilities[facility]["terminal"]
        base = [2 * a - b for a, b in zip(entrance, terminal)]
        require(position(hub["base"], "Native hub base") == base,
                "Native Waystone block pair left its generated public forecourt: " + facility)
        anchor = position(hub["anchor"], "Native Waystone row anchor")
        require(anchor in (base, [base[0], base[1] + 1, base[2]]),
                "Original shared Waystone row must anchor one of its two actual native halves: " + facility)
        require(hub["dimension"] == "minecraft:overworld"
                and hub["lower_block"] == hub["upper_block"] == "waystones:waystone"
                and hub["lower_half"] == "lower" and hub["upper_half"] == "upper",
                "Native hub proof requires both actual Waystone blocks and their original half properties: " + facility)
        discovery = mapping(observed.get("discovery_" + str(index)), "Native discovery")
        require(discovery == {"facility": facility, "native_id": ids[facility],
                              "method": "native client useItemOn block interaction", "api_activation": False}
                and discovery.get("api_activation") is False, "Native discovery must retain its original block interaction and identity")
    policy = mapping(observed.get("native_warp_cost_policy"), "Native travel cost policy")
    require(policy.get("configuration") == "production Alpha disables Waystone costs"
            and type(policy.get("fixture_xp_grant")) is int and policy["fixture_xp_grant"] == 0,
            "Native zero-cost travel cannot use a supplied XP budget")
    baseline = mapping(policy.get("native_xp_before"), "Native travel XP baseline")
    require(set(baseline) == {"level", "total", "progress"}, "Incomplete native XP baseline")
    integer(baseline["level"], 0, 2_147_483_647, "Native XP level")
    integer(baseline["total"], 0, 2_147_483_647, "Native XP total")
    number(baseline["progress"], 0, 1, "Native XP progress")
    for key, facility, xp in (("first_warp", HUBS[0], baseline["level"]), ("reopened_warp", HUBS[1], snapshot["experience_level"])):
        trip = mapping(observed.get(key), key)
        require(trip.get("native_id") == ids[facility] and trip.get("method") == "native discovered Waystone menu"
                and trip.get("experience_unchanged") is True and type(trip.get("experience_level")) is int
                and trip["experience_level"] == xp, "Native menu travel identity or unchanged XP proof is missing")
        entrance, terminal = facilities[facility]["entrance"], facilities[facility]["terminal"]
        hub = [2 * a - b for a, b in zip(entrance, terminal)]
        require(distance(position(trip.get("position"), key), hub) <= 25, "Native travel did not reach the original generated hub")


def verify(directory: Path, source: str, seed: int = SEED) -> dict:
    require(type(source) is str and re.fullmatch(r"[a-f0-9]{40}", source) is not None and source != "0" * 40,
            "An exact expected source commit is required")
    require(type(seed) is int and seed == SEED, "This source/profile qualifies only reviewed seed 9; changing it requires a new contract")
    directory = Path(directory)
    require(directory.is_dir() and not directory.is_symlink() and directory.parent.name == "alpha1-client"
            and not directory.parent.is_symlink(), "Original isolated alpha1-client run directory is required")
    marker = directory / "alpha1-client.marker"
    run = read(marker, 36, 80).decode("utf-8").strip()
    require(identity(run, "Run marker") == directory.name, "Run marker and isolated directory differ")
    evidence, logs = directory / "alpha1-client-evidence", directory / "logs"
    require(evidence.is_dir() and not evidence.is_symlink() and logs.is_dir() and not logs.is_symlink(), "Original evidence/log directories are missing or linked")
    result_file, runtime_file, log_file = evidence / "result.json", directory / "alpha1-runtime-inputs.json", logs / "latest.log"
    report, runtime = document(result_file), document(runtime_file)
    require(set(report) == TOP_FIELDS, "Terminal rendered receipt has missing, unknown or failure-only fields")
    require(type(report.get("schema")) is int and report["schema"] == 1
            and report.get("kind") == "alpha1_rendered_settlement_components_v1" and report.get("status") == "passed",
            "Rendered component did not complete successfully")
    require(report.get("source_commit") == source and report.get("run_id") == run, "Rendered source or run differs from original launch")
    require(report.get("natural_progression") == "not_claimed" and report.get("human_visual_acceptance") == "pending",
            "Automated rendered components cannot grant natural or human acceptance")
    require(report.get("world_folder") == "alpha1-settlements-" + run, "A different or reused world folder was reported")
    require(type(report.get("scope")) is str and 0 < len(report["scope"]) <= 1000, "Missing component scope")
    try:
        stamp = datetime.fromisoformat(report.get("recorded_at", "").replace("Z", "+00:00"))
    except (ValueError, AttributeError) as error:
        raise ValueError("Invalid original rendered timestamp") from error
    require(stamp.tzinfo is not None, "Rendered timestamp must retain its timezone")
    require(report.get("required_frames") == list(FRAMES) and report.get("required_attestations") == list(ATTESTATIONS),
            "Original required frame/attestation inventory changed")
    attestations = mapping(report.get("attestations"), "Native attestations")
    require(set(attestations) == set(ATTESTATIONS) and all(value is True for value in attestations.values()),
            "All sixteen exact native attestations must be true")
    require(report.get("versions") == VERSIONS, "Original native provider versions differ from the pinned runtime")
    _runtime(runtime, source)
    log_raw = read(log_file, 1, 64 * 1024 * 1024)
    _checks(report, log_raw.decode("utf-8"))
    require(not any((directory / "crash-reports").glob("*")) and not any(directory.glob("hs_err_pid*.log")),
            "Original run retains a native crash report")
    observed = _world_and_actions(report, seed)
    captures = mapping(report.get("screenshots"), "Actual captures")
    require(set(captures) == set(FRAMES), "Every required rendered frame must occur exactly once")
    require({path.name for path in evidence.glob("*.png")} == {name + ".png" for name in FRAMES},
            "Missing, stale or extra original PNG frames")
    originals = [evidence_digest(path, read(path, maximum=64 * 1024 * 1024)) for path in (result_file, runtime_file, marker, log_file)]
    hashes, pixel_hashes, frame, world_frame = set(), set(), 0, 0
    for name in FRAMES:
        capture = mapping(captures[name], name)
        require(capture.get("filename") == name + ".png" and capture.get("screen") == SCREENS[name],
                "Rendered frame has a foreign path or screen: " + name)
        next_frame = integer(capture.get("render_frame"), 1, 2_147_483_647, name + " render frame")
        next_world = integer(capture.get("world_frame"), 0, 2_147_483_647, name + " world frame")
        require(next_frame > frame and next_world >= world_frame, "Rendered frames are repeated or out of native order")
        if name == FRAMES[0]:
            require(next_world == 0 and "actual_player_position" not in capture, "Creation frame must precede the actual world/player")
        else:
            position(capture.get("actual_player_position"), name + " player position")
            require(next_world > 0, "In-world frame has no actual world render")
            if SCREENS[name] == "native_world":
                require(next_world >= world_frame + 24, "World capture did not wait its original native rendered frames")
        frame, world_frame = next_frame, next_world
        data = read(evidence / (name + ".png"), 1000, 8 * 1024 * 1024)
        actual_hash = hashlib.sha256(data).hexdigest()
        require(actual_hash == sha(capture.get("sha256"), name) and actual_hash not in hashes,
                "PNG hash mismatch or duplicate rendered frame: " + name)
        hashes.add(actual_hash)
        width, height, colors = png_measurements(data)
        require((width, height) == (1280, 720) and type(capture.get("width")) is int and type(capture.get("height")) is int
                and (capture["width"], capture["height"]) == (width, height)
                and type(capture.get("sampled_colors")) is int and capture["sampled_colors"] == colors,
                "PNG dimensions or sampled colors disagree with decoded pixels: " + name)
        pixels = _pixel_digest(data, width, height, require_arrival_detail=name in {"10-waystone-arrival", "12-reopened"})
        require(pixels not in pixel_hashes, "Duplicate decoded framebuffer disguised by PNG encoding: " + name)
        pixel_hashes.add(pixels)
        originals.append(evidence_digest(evidence / (name + ".png"), data))
    require(distance(captures["02-first-spawn"]["actual_player_position"], observed["world"]["spawn"]) <= 1,
            "First-spawn PNG does not retain the original native spawn observation")
    for name, trip in (("10-waystone-arrival", "first_warp"), ("12-reopened", "reopened_warp")):
        require(distance(captures[name]["actual_player_position"], observed[trip]["position"]) <= 3,
                "Rendered native arrival differs from its server observation")
    return {"schema": 1, "status": "passed", "qualification": False, "release_ready": False,
            "profile": PROFILE, "source_commit": source, "run": run, "seed": seed,
            "frames": len(FRAMES), "attestations": len(ATTESTATIONS), "native_purchases": 4, "native_waystones": 2,
            "natural_progression": "not_claimed", "human_visual_acceptance": "pending",
            "scope": "Source-bound automated rendered components only; natural survival, physical input, Windows and final acceptance remain separate",
            "original_evidence": originals}


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--root", type=Path, default=ROOT / "addon/build/alpha1-client")
    parser.add_argument("--directory", type=Path)
    parser.add_argument("--seed", type=int, choices=(SEED,), default=SEED)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args(argv)
    if args.directory is None:
        require(args.root.is_dir() and not args.root.is_symlink(), "Missing original Alpha client run root")
        directories = [path for path in args.root.iterdir() if path.is_dir() or path.is_symlink()]
        require(len(directories) == 1, "Choose exactly one original run; retained or partial failures cannot be silently ignored")
        directory = directories[0]
    else:
        directory = args.directory
    require(not args.output.exists() and not args.output.is_symlink(), "Preserve the previous verification receipt")
    require(not args.output.resolve().is_relative_to(directory.resolve()), "Verification output must not mutate original run evidence")
    result = verify(directory, args.source, args.seed)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("x", encoding="utf-8") as stream:
        stream.write(json.dumps(result, indent=2, allow_nan=False) + "\n")
    print(json.dumps({"status": "passed", "frames": result["frames"], "qualification": False}))


if __name__ == "__main__":
    main()
