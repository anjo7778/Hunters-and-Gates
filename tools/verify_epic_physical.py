#!/usr/bin/env python3
"""Verify source-bound original Epic Fight fixture observations, independently of Java expectations.

This is a reader of actual runtime observations. SkillContainer observations are
ephemeral native getters, not persisted ownership or restart evidence. The
fixture_expected_* numbers are checked only after independent recomputation.
"""
from __future__ import annotations

import argparse
from fractions import Fraction
import hashlib
import json
import math
from pathlib import Path
import re
import struct
import uuid
import xml.etree.ElementTree as ET
import zlib

from verify_offline_calendar_restart import NbtReader, bounded, digest, require, sha

PROVIDER = "addon/.runtime-libs/epic-fight-21.17.3.1-mc1.21.1-neoforge.jar"
PROVIDER_SHA = "8b882554cf10086398340fbdc741819ee72a801a3adce516c7f4768326a39526"
PLANS = {
    "PAYMENT": (("LEGACY", False), ("LEGACY", True), ("PLAIN", False), ("PLAIN", True)),
    "CALCULATORS": tuple((m, False) for m in ("BASE_MULTIPLIER", "BASE_SETTER", "SOURCE_SETTER_SWEEP", "PLAIN", "MISSING_HEALTH")),
    "REFUSALS": tuple((m, False) for m in ("CHANGED_WRITE", "UNKNOWN_EXTRA", "NESTED", "SESSION", "PRE_PATCH_SESSION", "PLAIN")),
    "UNDERFLOW": tuple((m, False) for m in ("PLAIN", "SAME_ZERO", "PLAIN")),
    "OFFHAND": (("PLAIN", False),) * 4,
}
CASES = {
    "PAYMENT": "actualComboEarnsTheSinglePaidInnateAndContinuesItsNativeDamage",
    "CALCULATORS": "originalCalculatorsSettersAndKnownExtrasKeepTheirOwnTerms",
    "REFUSALS": "realInterveningWritesUnknownExtrasAndRestoredSessionsCannotBorrowContinuation",
    "UNDERFLOW": "recoverableNativeUnderflowRejectsEvenAnIdenticalLaterZeroWrite",
    "OFFHAND": "genuineDualCombosObserveTheOriginalOffhandSwapAndRestoreIt",
}
DENIED = {"LEGACY", "UNKNOWN_EXTRA", "CHANGED_WRITE", "SAME_ZERO", "SESSION", "PRE_PATCH_SESSION"}
ATTRIBUTE_ORDER = {"ADD_VALUE": 0, "ADD_MULTIPLIED_BASE": 1, "ADD_MULTIPLIED_TOTAL": 2}
RESOURCE = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+\Z")
TOP_FIELDS = {"schema", "journey", "actor", "actual_connected_player_ticks", "native_entity_ticks", "entry", "combo_cost", "completed", "paid_native_requests", "observed_offhand", "completed_steps"}
REUSE_FIELDS = {"reused_source_actual_native_base", "reused_source_fixture_expected_final", "reused_source_actual_health_loss", "original_reused_hit"}
STEP_FIELDS = {
    "mode", "innate", "target", "initial_health", "actual_request_tick", "native_skill", "stamina_before_request", "weapon_wear_before_request",
    "native_innate_before_request", "native_actor_before_request", "selected_policy_owner", "native_innate_after_request", "requested_real_animation", "hits",
    "stack_before_request", "stack_after_request", "resource_before_request", "resource_after_request", "stack_after_actual_hits", "resource_after_actual_hits",
    "native_innate_after_actual_hits", "native_actor_after_actual_hits", "final_health", "stamina_after_native_ticks", "weapon_wear_after_hits",
    "observed_session_invalidity", "session_restored", "pre_patch_native_callback", "nested_public_calculation", "native_animation_ends", "requested_animation_ended_naturally", "original_combo_cancel_window",
}
HIT_FIELDS = {
    "actual_tick", "source_identity", "container_identity", "native_animation", "original_hurt_input", "shared_input", "shared_output", "actual_epic_input",
    "actual_base_input", "actual_source_input", "final_native_pre", "actual_post", "actual_critical_multiplier", "actual_attack_readiness",
    "native_attribute_raw", "native_attribute_sanitized", "defender_health_raw", "defender_health_sanitized", "actual_attribute_part", "native_sweeping_level",
    "actual_offhand_item", "actual_later_container_write", "used_item_identity", "original_main_item_identity", "original_offhand_item_identity",
    "fixture_expected_native_baseline", "fixture_expected_additional_component", "original_attack_attribute_owner", "original_target_before",
    "original_target_after_calculation", "original_target_after_settlement", "original_source_owner", "actual_base_calculator", "actual_source_calculator",
}


def f32(value: float | Fraction) -> float:
    try:
        return struct.unpack(">f", struct.pack(">f", float(value)))[0]
    except OverflowError:
        return math.copysign(math.inf, float(value))


def bits(value: float) -> int:
    return struct.unpack(">I", struct.pack(">f", value))[0]


def exact(actual: float, expected: float, label: str) -> None:
    require(math.isfinite(actual) and math.isfinite(expected) and bits(actual) == bits(expected), label + ": wrong original float bits")


def close_float(actual: float, expected: float, label: str, ulps: int = 8) -> None:
    # The independent Fraction computation does not copy production log-space
    # transport. Eight float ULPs allow its finite log/exp roundoff, never a
    # blanket absolute tolerance that would accept an invented zero result.
    require(math.isfinite(actual) and math.isfinite(expected) and actual >= 0 and expected >= 0, label + ": nonfinite/negative")
    require(bits(actual) == bits(expected) if expected == 0 else actual > 0 and abs(bits(actual) - bits(expected)) <= ulps,
            label + ": independently recomputed result disagrees")


def close_double(actual: float, expected: Fraction | float, label: str) -> None:
    expected = float(expected)
    require(math.isfinite(actual) and math.isfinite(expected) and (actual == expected or expected != 0 and abs(actual - expected) <= abs(expected) * 2e-12),
            label + ": diagnostic disagrees with independent inputs")


class StrictNbt(NbtReader):
    def __init__(self, raw: bytes):
        require(0 < len(raw) <= 4 * 1024 * 1024, "Compressed proof bounds exceeded")
        decoder = zlib.decompressobj(31)
        try:
            self.data = decoder.decompress(raw, 16 * 1024 * 1024 + 1)
        except zlib.error as error:
            raise ValueError("Invalid native gzip proof") from error
        require(len(self.data) <= 16 * 1024 * 1024 and decoder.eof and not decoder.unused_data and not decoder.unconsumed_tail,
                "Truncated, concatenated or oversized native gzip proof")
        self.level = True
        self.position = 0
        self.types = {}


class View:
    def __init__(self, value, types: dict, path: tuple[str, ...] = ()):
        self.value, self.types, self.path = value, types, path

    def fail(self, condition: bool, message: str) -> None:
        require(condition, "/".join(self.path) + ": " + message)

    def kind(self, expected: int) -> None:
        self.fail(self.types.get(self.path) == expected, "wrong original NBT type; expected " + str(expected))

    def child(self, key: str) -> "View":
        self.kind(10)
        self.fail(type(self.value) is dict and key in self.value, "missing " + key)
        return View(self.value[key], self.types, (*self.path, key))

    def fields(self, expected: set[str]) -> None:
        self.kind(10)
        self.fail(type(self.value) is dict and set(self.value) == expected, "unknown or missing fields")

    def text(self, *, resource: bool = False, limit: int = 512) -> str:
        self.kind(8)
        self.fail(type(self.value) is str and 0 < len(self.value) <= limit, "unbounded/empty string")
        if resource:
            self.fail(RESOURCE.fullmatch(self.value) is not None, "invalid original resource identity")
        return self.value

    def integer(self, low: int = -(2**31), high: int = 2**31 - 1, kind: int = 3) -> int:
        self.kind(kind)
        self.fail(type(self.value) is int and low <= self.value <= high, "integer outside bounds")
        return self.value

    def flag(self) -> bool:
        return bool(self.integer(0, 1, 1))

    def number(self, kind: int = 5, *, low: float = -math.inf, high: float = math.inf, nan: bool = False) -> float:
        self.kind(kind)
        self.fail(type(self.value) is float and ((nan and math.isnan(self.value)) or math.isfinite(self.value) and low <= self.value <= high), "invalid native numeric value")
        return self.value

    def rows(self, low: int = 0, high: int = 128) -> list["View"]:
        self.kind(9)
        self.fail(type(self.value) is list and low <= len(self.value) <= high, "list bounds exceeded")
        return [View(v, self.types, (*self.path, str(i))) for i, v in enumerate(self.value)]

    def identity(self) -> str:
        self.kind(11)
        self.fail(type(self.value) is tuple and len(self.value) == 4 and all(type(v) is int and -(2**31) <= v < 2**31 for v in self.value), "native UUID requires four signed INT_ARRAY words")
        raw = b"".join(struct.pack(">i", v) for v in self.value)
        self.fail(any(raw), "zero native UUID")
        return str(uuid.UUID(bytes=raw))


def calculator(view: View, value: float) -> tuple[float, float | None]:
    view.fields({"set", "add", "multiply"})
    setter = view.child("set").number(nan=True)
    addition = view.child("add").number()
    multiplier = view.child("multiply").number(low=0)
    result = f32(f32((value if math.isnan(setter) else setter) + addition) * multiplier)
    require(math.isfinite(result) and result >= 0, "Unsupported native calculator result")
    return result, multiplier if math.isnan(setter) else None


def attribute(view: View, expected: str) -> tuple[float, float]:
    view.fields({"attribute", "attribute_class", "base", "native", "minimum", "maximum", "modifiers"})
    require(view.child("attribute").text(resource=True) == expected, "Wrong native attribute owner")
    require(view.child("attribute_class").text() == "net.minecraft.world.entity.ai.attributes.RangedAttribute", "Unknown native attribute sanitizer")
    base = view.child("base").number(6)
    observed = view.child("native").number(6, low=0)
    minimum = view.child("minimum").number(6)
    maximum = view.child("maximum").number(6, low=0)
    require(minimum <= maximum and maximum > 0, "Invalid installed attribute range")
    groups = {k: [] for k in ATTRIBUTE_ORDER}
    names, last = set(), -1
    for row in view.child("modifiers").rows(high=64):
        row.fields({"id", "operation", "amount"})
        name = row.child("id").text(resource=True)
        operation = row.child("operation").text()
        require(name not in names and operation in ATTRIBUTE_ORDER and ATTRIBUTE_ORDER[operation] >= last, "Duplicate or reordered original attribute modifier")
        names.add(name)
        last = ATTRIBUTE_ORDER[operation]
        groups[operation].append(row.child("amount").number(6))
    added = base
    for amount in groups["ADD_VALUE"]:
        added += amount
    raw = added
    for amount in groups["ADD_MULTIPLIED_BASE"]:
        raw += added * amount
    for amount in groups["ADD_MULTIPLIED_TOTAL"]:
        raw *= 1.0 + amount
    require(math.isfinite(raw) and raw > 0 and observed > 0, "Unsupported native attribute carrier")
    expected_native = min(maximum, max(minimum, raw))
    require(struct.pack(">d", observed) == struct.pack(">d", expected_native), "Original native sanitizer/cache disagrees with actual modifier owner")
    return raw, observed


def original_entity(view: View, identity: str) -> tuple[float, float]:
    view.kind(10)
    require(view.child("UUID").identity() == identity, "Original entity serializer identity mismatch")
    return view.child("Health").number(low=0), view.child("AbsorptionAmount").number(low=0)


def target(view: View, identity: str, player: bool) -> dict:
    view.fields({"entity_type", "max_health", "health", "absorption", "nbt", "health_attribute"})
    require(view.child("entity_type").text(resource=True) == ("minecraft:player" if player else "minecraft:husk"), "Wrong actual native target type")
    health = view.child("health").number(low=0)
    maximum = view.child("max_health").number(low=0)
    absorption = view.child("absorption").number(low=0)
    raw, native = attribute(view.child("health_attribute"), "minecraft:generic.max_health")
    exact(maximum, f32(native), "Original native max health")
    require(0 < maximum and health <= maximum, "Target health outside its original maximum")
    saved_health, saved_absorption = original_entity(view.child("nbt"), identity)
    exact(health, saved_health, "Original Health tag")
    exact(absorption, saved_absorption, "Original AbsorptionAmount tag")
    return {"health": health, "max": maximum, "absorption": absorption, "raw": raw, "native": native, "player": player}


def settled(before: dict, after: dict, final_pre: float, post: float) -> None:
    exact(before["max"], after["max"], "Stable original max health during one hit")
    require(before["raw"] == after["raw"] and before["native"] == after["native"], "Native health attribute changed during settlement")
    absorbed = min(before["absorption"], final_pre)
    expected_post = f32(final_pre - absorbed)
    exact(post, expected_post, "Actual native post-absorption damage")
    exact(after["absorption"], f32(max(0, f32(before["absorption"] - absorbed))), "Original absorption subtraction")
    exact(after["health"], f32(min(before["max"], max(0, f32(before["health"] - post)))), "Original native float health subtraction")


def source(view: View, actor: str, animation: str | None = None) -> dict:
    view.fields({"class", "damage_type", "owner", "direct", "animation", "used_item", "native_tier_level", "extra_order_basis", "extras"})
    require(view.child("class").text() == "yesman.epicfight.world.damagesource.EpicFightDamageSource", "Non-original Epic source class")
    require(view.child("damage_type").text(resource=True) == "minecraft:player_attack", "Wrong native damage identity")
    require(view.child("owner").identity() == actor and view.child("direct").identity() == actor, "Wrong original native source actor")
    actual_animation = view.child("animation").text()
    require(animation is None or animation == actual_animation, "Wrong actual native animation identity")
    require(view.child("extra_order_basis").text() == "original_source_set_iteration_after_native_calculation", "Invented extra invocation/order claim")
    item = view.child("used_item")
    item.kind(10)
    require(item.child("id").text(resource=True) == "minecraft:iron_sword", "Wrong original paid weapon")
    if "count" in item.value:
        require(item.child("count").integer(1, 99) == 1, "Wrong original weapon count")
    tier = view.child("native_tier_level").integer(0, 16)
    require(tier == 2, "Pinned original Iron tier conversion disagrees")
    sweeping = 0
    if "components" in item.value:
        components = item.child("components")
        components.kind(10)
        if "minecraft:enchantments" in components.value:
            enchantments = components.child("minecraft:enchantments")
            enchantments.kind(10)
            levels = enchantments.child("levels")
            levels.kind(10)
            if "minecraft:sweeping_edge" in levels.value:
                sweeping = levels.child("minecraft:sweeping_edge").integer(0, 255)
    extras = []
    for row in view.child("extras").rows(high=8):
        definition = row.child("definition").text()
        require(definition in {"native_sweeping_edge", "native_eviscerate_lost_health", "fixture_unknown_constant_37_v1"}, "Unknown actual extra definition")
        row.fields({"definition", "instance_class", "identity", "params"} | ({"original_skill_damage_cap"} if definition == "native_eviscerate_lost_health" else set()))
        require(row.child("instance_class").text() == "yesman.epicfight.world.damagesource.ExtraDamageInstance", "Wrong actual extra owner")
        row.child("identity").integer()
        params = [v.number(low=0) for v in row.child("params").rows(high=8)]
        require(len(params) == (1 if definition == "native_eviscerate_lost_health" else 0), "Wrong pinned extra parameter count")
        cap = row.child("original_skill_damage_cap").number(low=0) if definition == "native_eviscerate_lost_health" else 0
        extras.append((definition, params, cap))
    return {"extras": extras, "sweeping": sweeping, "tier": tier}


def extras(native: float, base: float, base_delta: Fraction, delta: Fraction, original: dict, health: dict) -> tuple[float, Fraction, list[float]]:
    bonuses = []
    for definition, params, cap in original["extras"]:
        if definition == "native_sweeping_edge":
            level = original["sweeping"]
            ratio = f32(f32(level) / f32(f32(level) + f32(1))) if level > 0 else 0.0
            bonus = f32(base * ratio)
            delta += base_delta * Fraction(ratio)
        elif definition == "native_eviscerate_lost_health":
            coefficient = f32(params[0] + f32(f32(.05) * f32(original["tier"])))
            bonus = min(f32(f32(health["max"] - health["health"]) * coefficient), cap)
        else:
            bonus = 37.0
        require(math.isfinite(bonus) and bonus >= 0, "Unsupported original native extra result")
        bonuses.append(bonus)
        native = f32(native + bonus)
    return native, delta, bonuses


def skill(view: View) -> tuple[int, str, str, int, float]:
    view.fields({"owner", "identity", "skill", "skill_class", "stack", "resource"})
    require(view.child("owner").text() == "yesman.epicfight.skill.SkillContainer", "Wrong ephemeral original skill owner")
    return (view.child("identity").integer(), view.child("skill").text(), view.child("skill_class").text(), view.child("stack").integer(0, 1024), view.child("resource").number(low=0))


def policy(view: View, mode: str) -> int:
    common = {"schema", "revision", "npc_growth", "monster_growth", "factions", "supernatural_combat", "npc_partial_authority", "npc_complete_authority"}
    schema = view.child("schema").integer(2, 6)
    view.fields(common | ({"player_physical"} if schema == 6 else set()))
    require(schema in (2, 6), "Fixture unexpectedly adopted another policy owner")
    revision = view.child("revision").integer(0, 2**63 - 1, 4)
    for key in common - {"schema", "revision"}:
        require(not view.child(key).flag(), "Unrelated evolution option adopted by this fixture")
    enabled = view.child("player_physical").flag() if schema == 6 else False
    require(enabled == (mode != "LEGACY"), "Original selected physical policy disagrees with this real request")
    require(schema == (2 if mode == "LEGACY" else 6) and revision == (0 if mode == "LEGACY" else 1),
            "Original isolated policy adoption/revision does not match its exact request sequence")
    return revision


def verify_hit(row: View, actor: str, target_id: str, player_target: bool, mode: str, request: int, end: int) -> dict:
    row.fields(HIT_FIELDS)
    tick = row.child("actual_tick").integer(request, end)
    for key in ("source_identity", "container_identity", "used_item_identity", "original_main_item_identity", "original_offhand_item_identity"):
        row.child(key).integer()
    animation = row.child("native_animation").text()
    original = row.child("original_hurt_input").number(low=0)
    shared_input = row.child("shared_input").number(low=0)
    require(original > 0 and shared_input > 0, "Actual native hit requires positive original input")
    shared_output = row.child("shared_output").number(low=0)
    entering = row.child("actual_epic_input").number(low=0)
    final_pre = row.child("final_native_pre").number(low=0)
    post = row.child("actual_post").number(low=0)
    raw, native = attribute(row.child("original_attack_attribute_owner"), "minecraft:generic.attack_damage")
    require(raw > native, "No actual above-range Strength prerequisite")
    require(raw == row.child("native_attribute_raw").number(6) and native == row.child("native_attribute_sanitized").number(6), "Attribute sample disagrees with original modifier owner")
    critical = row.child("actual_critical_multiplier").number(low=1, high=16)
    exact(row.child("actual_attack_readiness").number(low=0, high=1), 1.0, "Actual original full attack readiness")
    part = f32(f32(native) * critical)
    require(row.child("actual_attribute_part").number(6) == part and 0 <= part <= original, "Wrong original attack component decomposition")
    before = target(row.child("original_target_before"), target_id, player_target)
    calculation = target(row.child("original_target_after_calculation"), target_id, player_target)
    after = target(row.child("original_target_after_settlement"), target_id, player_target)
    require(before == calculation, "Original target health/absorption/attribute changed inside the measured Pre calculation")
    health_raw, health_native = (before["raw"], before["native"]) if player_target else (1.0, 1.0)
    require(row.child("defender_health_raw").number(6) == health_raw and row.child("defender_health_sanitized").number(6) == health_native, "Wrong actual native defender projection")
    defense = max(Fraction(1), Fraction(health_raw) / Fraction(health_native))
    close_float(shared_output, f32(Fraction(shared_input) / defense), "Shared native durability normalization")
    later_write = row.child("actual_later_container_write").flag()
    require(later_write == (mode in {"CHANGED_WRITE", "SAME_ZERO"}), "Wrong actual intervening-write observation")
    exact(entering, f32(shared_output + 11) if mode == "CHANGED_WRITE" else shared_output, "Native Epic entry after shared normalization")
    exact(row.child("actual_base_input").number(low=0), entering, "Actual base event input")
    base, base_multiplier = calculator(row.child("actual_base_calculator"), entering)
    exact(row.child("actual_source_input").number(low=0), base, "Actual native source event input")
    baseline, source_multiplier = calculator(row.child("actual_source_calculator"), base)
    # Independent exact rational transport, not production's logarithmic code.
    recovered = Fraction(shared_input) * Fraction(part) / Fraction(original) * (Fraction(raw) / Fraction(native) - 1) / defense
    base_delta = Fraction(0) if base_multiplier is None else recovered * Fraction(base_multiplier)
    delta = Fraction(0) if source_multiplier is None else base_delta * Fraction(source_multiplier)
    owner = source(row.child("original_source_owner"), actor, animation)
    require(row.child("native_sweeping_level").integer(0, 255) == owner["sweeping"], "Sweeping level disagrees with original used ItemStack")
    offhand = row.child("actual_offhand_item").flag()
    require(owner["sweeping"] == (0 if offhand else 3), "Wrong actual native active-hand enchantment")
    identity_key = "original_offhand_item_identity" if offhand else "original_main_item_identity"
    require(row.child("used_item_identity").value == row.child(identity_key).value, "Recorded original swapped item identity mismatch")
    baseline, delta, bonuses = extras(baseline, base, base_delta, delta, owner, calculation)
    definitions = [x[0] for x in owner["extras"]]
    require(("fixture_unknown_constant_37_v1" in definitions) == (mode == "UNKNOWN_EXTRA"), "Unknown-extra refusal was not actually exercised")
    if mode == "BASE_SETTER":
        require(base_multiplier is None and row.child("actual_base_calculator").child("set").value == 19 and delta == 0, "Original base setter did not erase the derivative")
    if mode == "BASE_MULTIPLIER":
        require(base_multiplier is not None and base_multiplier > 1 and source_multiplier is not None and source_multiplier > 1, "Actual original multiplier controls absent")
    if mode == "SOURCE_SETTER_SWEEP":
        require(source_multiplier is None and row.child("actual_source_calculator").child("set").value == 23 and "native_sweeping_edge" in definitions and delta > 0, "Source setter/independent sweeping branch not exercised")
    if mode == "MISSING_HEALTH":
        require(before["health"] < before["max"] and any(d == "native_eviscerate_lost_health" and b > 0 for d, b in zip(definitions, bonuses)), "Missing-health bonus lacks actual prior health loss")
        require(any(d == "native_eviscerate_lost_health" and bits(p[0]) == bits(f32(.1)) for d, p, _ in owner["extras"]),
                "Dedicated missing-health control changed its source-authored original parameter")
    if mode in DENIED:
        delta = Fraction(0)
    if delta:
        close_float(final_pre, f32(Fraction(baseline) + delta), "Continued native calculator result")
        require(final_pre > baseline, "Positive control did not actually continue original physical damage")
    else:
        exact(final_pre, baseline, "Native result retained on refusal/setter")
    # Diagnostics are deliberately consumed only after all native inputs/math.
    close_double(row.child("fixture_expected_native_baseline").number(6), baseline, "Fixture native diagnostic")
    close_double(row.child("fixture_expected_additional_component").number(6), delta, "Fixture component diagnostic")
    settled(calculation, after, final_pre, post)
    if player_target:
        exact(shared_output, 0.0, "Actual baseline underflow")
        require((final_pre > 0) == (mode == "PLAIN"), "Underflow recovery/refusal outcome missing")
    return {"tick": tick, "before": before, "after": after, "post": post, "offhand": offhand, "delta": float(delta), "baseline": baseline}


def verify_reused(view: View, actor: str) -> dict:
    view.fields({"original_hurt_input", "base_input", "final_pre", "actual_post", "base_calculator", "source_calculator", "source", "target_before", "target_after"})
    original_input = view.child("original_hurt_input").number(low=0)
    exact(original_input, 9.0, "Actual later unscoped original hit input")
    target_id = view.child("target_before").child("nbt").child("UUID").identity()
    require(target_id != actor, "Reused-source actual target is not separate")
    before = target(view.child("target_before"), target_id, False)
    after = target(view.child("target_after"), target_id, False)
    # This source-bound control uses the fixture's neutral zero-armor target and
    # read-only base observer. Its native base input is the actual unchanged 9,
    # independently of the later calculator/output/health diagnostics.
    base_input = view.child("base_input").number(low=0)
    exact(base_input, original_input, "Unscoped neutral native base input")
    base, _ = calculator(view.child("base_calculator"), base_input)
    native, _ = calculator(view.child("source_calculator"), base)
    original = source(view.child("source"), actor)
    require(not original["extras"], "Unscoped source negative has unexpected independent extras")
    final_pre = view.child("final_pre").number(low=0)
    post = view.child("actual_post").number(low=0)
    exact(final_pre, native, "Unscoped source reused outside original invocation")
    settled(before, after, final_pre, post)
    require(post > 0 and after["health"] < before["health"], "Reused-source native negative was vacuous")
    return {"base": base, "native": native, "loss": f32(before["health"] - after["health"]), "target": target_id}


def verify_proof(data: dict, types: dict, filename: str | None = None) -> dict:
    root = View(data, types)
    require(root.child("schema").integer() == 2, "Only complete schema-2 original evidence is supported")
    journey = root.child("journey").text()
    require(journey in PLANS, "Unknown native journey")
    root.fields(TOP_FIELDS | (REUSE_FIELDS if journey == "REFUSALS" else set()))
    actor = root.child("actor").identity()
    if filename is not None:
        require(filename == journey.lower() + "-" + actor + ".nbt", "Original proof filename/actor binding mismatch")
    require(root.child("completed").flag(), "Incomplete native journey")
    ticks = root.child("actual_connected_player_ticks").integer(70, 20_000)
    root.child("native_entity_ticks").integer(1, 20_000)
    require(root.child("entry").text() == "Actual original SkillContainer.requestCasting, real connected ticks and authored collider; controlled initial equipment/stats", "Wrong actual admission observation contract")
    require(root.child("combo_cost").text() == "Pinned original default combo resource NONE; native charge, exhaustion and weapon wear remain original", "Invented original combo payment claim")
    require(root.child("paid_native_requests").integer(0, 2) == (2 if journey == "PAYMENT" else 0), "Wrong paid native request count")
    steps = root.child("completed_steps").rows(len(PLANS[journey]), len(PLANS[journey]))
    previous_tick, previous_revision = -1, -1
    previous_target = None
    previous_health = None
    observations = []
    all_targets = set()
    native_innate_identity = None
    for index, (step, (mode, innate)) in enumerate(zip(steps, PLANS[journey])):
        step.fields(STEP_FIELDS | ({"nested_actual_input", "nested_actual_result", "nested_actual_calculator"} if mode == "NESTED" else set()))
        require(step.child("mode").text() == mode and step.child("innate").flag() == innate, "Wrong actual native request sequence")
        target_id = step.child("target").identity()
        require(target_id != actor, "Original attacker and target are the same owner")
        all_targets.add(target_id)
        initial = step.child("initial_health").number(low=0)
        final = step.child("final_health").number(low=0)
        request = step.child("actual_request_tick").integer(70, ticks)
        require(request > previous_tick, "Native request chronology regressed or overlapped")
        skill_name = step.child("native_skill").text()
        animation = step.child("requested_real_animation").text()
        revision = policy(step.child("selected_policy_owner"), mode)
        require(revision >= previous_revision, "Original selected policy revision went backwards")
        previous_revision = revision
        owners = [skill(step.child(name)) for name in ("native_innate_before_request", "native_innate_after_request", "native_innate_after_actual_hits")]
        require(all(o[:3] == owners[0][:3] for o in owners), "The native payment owner or skill changed during this request")
        if native_innate_identity is None:
            native_innate_identity = owners[0][:3]
            require(owners[0][3] == 0 and owners[0][4] == 0, "Initial native charge was fabricated before the measured journey")
        require(owners[0][:3] == native_innate_identity, "Original native innate owner changed across measured requests")
        for suffix, observation in zip(("before_request", "after_request", "after_actual_hits"), owners):
            require(step.child("stack_" + suffix).integer(0, 1024) == observation[3], "Stack scalar differs from original runtime owner")
            exact(step.child("resource_" + suffix).number(low=0), observation[4], "Original runtime resource observation")
        if innate:
            require(skill_name == owners[0][1] and owners[0][3] > 0 and owners[1][3] == owners[0][3] - 1, "Original paid request did not consume exactly one earned native stack")
        else:
            require(owners[1][3] >= owners[0][3], "Default combo spent an innate stack")
            if journey == "PAYMENT":
                require(owners[2][3] > owners[0][3], "Original combo did not freshly earn the subsequent native payment")
        for name in ("native_actor_before_request", "native_actor_after_actual_hits"):
            original_entity(step.child(name), actor)
        step.child("stamina_before_request").number(low=0)
        step.child("stamina_after_native_ticks").number(low=0)
        wear_before = step.child("weapon_wear_before_request").integer(0, 10000)
        require(step.child("weapon_wear_after_hits").integer(0, 10000) >= wear_before, "Native weapon wear was silently restored")
        invalid = mode in {"SESSION", "PRE_PATCH_SESSION"}
        require(step.child("observed_session_invalidity").flag() == invalid and step.child("session_restored").flag() == invalid, "Actual invalid session/refusal observation missing")
        require(step.child("pre_patch_native_callback").flag() == (mode == "PRE_PATCH_SESSION"), "Actual pre-patch native callback observation missing")
        require(step.child("nested_public_calculation").flag() == (mode == "NESTED"), "Actual nested native negative observation missing")
        if mode == "NESTED":
            nested, _ = calculator(step.child("nested_actual_calculator"), step.child("nested_actual_input").number(low=0))
            exact(step.child("nested_actual_result").number(low=0), nested, "Nested public calculation borrowed a live component")
        cancel = journey == "OFFHAND" and index < len(steps) - 1
        require(step.child("original_combo_cancel_window").flag() == cancel, "Wrong original animation completion contract")
        ends = step.child("native_animation_ends").rows(0 if cancel else 1, 16)
        requested_end = False
        last_end = request
        for event in ends:
            event.fields({"actual_tick", "animation", "natural_end", "requested_animation"})
            last_end = event.child("actual_tick").integer(last_end, ticks)
            requested = event.child("requested_animation").flag()
            natural = event.child("natural_end").flag()
            require(not requested or event.child("animation").text() == animation, "Wrong requested original END identity")
            if not requested:
                event.child("animation").text()
            if not cancel:
                require(natural, "Requested native chain was interrupted")
            requested_end |= requested and natural
        require(step.child("requested_animation_ended_naturally").flag() == requested_end and (cancel or requested_end), "No actual requested native END completion")
        hits = [verify_hit(row, actor, target_id, journey == "UNDERFLOW", mode, request, ticks) for row in step.child("hits").rows(1, 128)]
        require(all(a["tick"] <= b["tick"] for a, b in zip(hits, hits[1:])), "Native hit chronology regressed")
        exact(hits[0]["before"]["health"], initial, "Original initial target health")
        for a, b in zip(hits, hits[1:]):
            require(a["after"] == b["before"], "Unexplained original target health/absorption change between hits")
        exact(hits[-1]["after"]["health"], final, "Original final target health")
        if mode == "SAME_ZERO":
            exact(final, initial, "Original same-zero defense must preserve native health")
            require(all(h["post"] == 0 for h in hits), "Same-zero defense accepted a native damage result")
        else:
            require(final < initial and any(h["post"] > 0 for h in hits), "Real native damage/health outcome absent")
        if journey in {"UNDERFLOW", "OFFHAND"} and index > 0 or mode == "MISSING_HEALTH":
            require(previous_target == target_id, "Original continuing target identity changed")
            exact(initial, previous_health, "Previous actual native hit supplies later health state")
        previous_target, previous_health = target_id, final
        previous_tick = max(last_end, hits[-1]["tick"])
        observations.extend(hits)
    offhand = any(h["offhand"] for h in observations)
    require(root.child("observed_offhand").flag() == offhand and (journey != "OFFHAND" or offhand), "Actual native offhand path was not exercised")
    if journey == "REFUSALS":
        reused = verify_reused(root.child("original_reused_hit"), actor)
        require(reused["target"] not in all_targets, "Later unscoped source control reused a measured target")
        exact(root.child("reused_source_actual_native_base").number(low=0), reused["base"], "Later actual native base observation")
        exact(root.child("reused_source_fixture_expected_final").number(low=0), reused["native"], "Later diagnostic native final")
        exact(root.child("reused_source_actual_health_loss").number(low=0), reused["loss"], "Later actual native health loss")
    return {"journey": journey, "actor": actor, "steps": len(steps), "hits": len(observations), "actual_connected_ticks": ticks,
            "paid_native_requests": 2 if journey == "PAYMENT" else 0, "offhand_observed": offhand,
            "nonzero_absorption_observed": any(h["before"]["absorption"] > 0 for h in observations)}


def read_proof(path: Path) -> dict:
    decoder = StrictNbt(bounded(path, 4 * 1024 * 1024))
    result = verify_proof(decoder.root(), decoder.types, path.name)
    result["path"] = path.name
    result["sha256"] = digest(path)
    return result


def required_sources() -> set[str]:
    base = "addon/src/main/java/com/huntersandgates/"
    required = {
        "addon/src/gameTest/java/com/huntersandgates/test/NativeEpicPhysicalGameTests.java", "addon/src/gameTest/java/com/huntersandgates/test/PvpBatchFixture.java",
        "addon/src/gameTest/java/com/huntersandgates/test/TestHunters.java", "addon/src/main/resources/huntersgates.epic-physical.mixins.json",
        "addon/src/main/resources/META-INF/neoforge.mods.toml", "tools/verify_offline_calendar_restart.py",
        "addon/src/main/resources/huntersgates.mixins.json",
        *[base + "progression/" + n + ".java" for n in ("NativeEpicPhysicalMath", "NativePhysicalObservations", "NativePlayerPhysicalRuntime", "NativePlayerPhysicalMath", "NativeAttributeProjection")],
        base + "society/EvolutionCombatScaling.java", base + "society/EvolutionCombatMath.java", base + "integration/NativeHunterAccess.java",
        base + "mixin/NativeAttributeProjectionMixin.java", base + "evolution/EvolutionPolicyData.java", base + "evolution/EvolutionPolicyServer.java",
        base + "evolution/EvolutionPolicy.java", base + "mixin/NativePlayerPhysicalAttackMixin.java", base + "mixin/NativePlayerPhysicalDamageMixin.java",
        base + "progression/epic/NativeEpicPhysicalRuntime.java", base + "progression/epic/NativeEpicPhysicalAccess.java",
    }
    mixin_names = ("Animation", "BaseDamage", "Calculator", "Container", "DamageHook", "ExtraDefinition", "Extra", "ForgeEvent", "ModifyBaseEvent", "PlayerPatch", "Source", "MixinPlugin")
    for name in mixin_names:
        required.add(base + "progression/epic/mixin/EpicPhysical" + name + (".java" if name == "MixinPlugin" else "Mixin.java"))
    return required


def source_bindings(manifest: Path, repository: Path, expected: str | None = None, snapshot: Path | None = None) -> dict:
    raw = bounded(manifest, 16 * 1024 * 1024)
    checksum = hashlib.sha256(raw).hexdigest()
    if expected is not None:
        require(checksum == sha(expected), "Retained source manifest hash mismatch")
    data = json.loads(raw)
    require(type(data) is dict and type(data.get("schema")) is int and data["schema"] == 1, "Unsupported retained source manifest schema")
    require(data.get("source_mode") in {"working_tree_diagnostic", "published_commit"}, "Unknown source qualification mode")
    require(("files" in data) != ("source_files" in data), "Ambiguous or missing retained source hash map")
    base_revision = data.get("head")
    if base_revision is not None:
        require(type(base_revision) is str and re.fullmatch(r"[0-9a-f]{40}", base_revision) is not None, "Invalid retained source base revision")
    else:
        # The root's later native runner binds all source bytes without claiming
        # a published revision. Preserve that honest limit in the report.
        require("source_files" in data and data["source_mode"] == "working_tree_diagnostic", "Missing exact published source base revision")
    files = data.get("files", data.get("source_files"))
    require(type(files) is dict and files, "Missing retained source bindings")
    required = required_sources()
    require(required <= files.keys(), "Required original native source binding is missing: " + ",".join(sorted(required - files.keys())))
    bound = {}
    retained = []
    repository = repository.resolve()
    if snapshot is not None:
        require(snapshot.is_dir() and not snapshot.is_symlink(), "Missing or linked retained source snapshot")
        snapshot = snapshot.resolve()
    for relative in sorted(required):
        using_snapshot = snapshot is not None and (snapshot / relative).exists()
        root = snapshot if using_snapshot else repository
        path = root / relative
        require(not path.is_symlink() and path.resolve().is_relative_to(root) and digest(path) == sha(files[relative]), "Original source changed after retained freeze: " + relative)
        if using_snapshot:
            retained.append(relative)
        bound[relative] = files[relative]
    require(digest(repository / PROVIDER) == PROVIDER_SHA, "Wrong original pinned Epic Fight provider")
    return {"source_manifest_sha256": checksum, "source_mode": data["source_mode"], "base_revision": base_revision, "required_sources": bound,
            "retained_source_paths": retained, "epic_provider_sha256": PROVIDER_SHA,
            "limit": "Source binding is not a compiled-class identity or independent execution proof; actual native XML and owner observations are separately required."}


def native_xml(path: Path, journeys: tuple[str, ...] = tuple(CASES)) -> dict:
    raw = bounded(path, 8 * 1024 * 1024)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unsafe native XML declarations")
    root = ET.fromstring(raw)
    observed = {}
    for case in root.iter("testcase"):
        name = case.get("name", "").lower()
        for journey in journeys:
            expected = CASES[journey]
            if name == expected.lower() or name.endswith("." + expected.lower()):
                require(journey not in observed and not any(case.find(k) is not None for k in ("failure", "error", "skipped")), "Required native Epic case failed, skipped or duplicated")
                duration = float(case.get("time", "nan"))
                require(math.isfinite(duration) and duration > 0, "Missing actual native case duration")
                observed[journey] = {"name": case.get("name"), "seconds": duration}
    require(set(observed) == set(journeys), "Missing actual transformed Epic native cases")
    return {"sha256": hashlib.sha256(raw).hexdigest(), "cases": observed}


def verify(proof_dir: Path, source_manifest: Path, repository: Path, xml: Path, expected_source: str | None = None,
           journeys: tuple[str, ...] = tuple(CASES), snapshot: Path | None = None) -> dict:
    require(1 <= len(journeys) <= 5 and len(set(journeys)) == len(journeys) and set(journeys) <= CASES.keys(), "Invalid or duplicate requested native journeys")
    require(proof_dir.is_dir() and not proof_dir.is_symlink(), "Missing or linked original proof directory")
    files = sorted(proof_dir.iterdir())
    require(len(files) == len(journeys) and all(p.suffix == ".nbt" for p in files), "Exactly the requested untouched native journey files are required")
    observations = [read_proof(p) for p in files]
    require({o["journey"] for o in observations} == set(journeys) and len({o["actor"] for o in observations}) == len(journeys), "Duplicate/missing original native journey or actor")
    return {"schema": 1, "result": "PASS", "scope": "Source-bound actual Epic native journeys and independent original owner arithmetic",
            "requested_journeys": list(journeys), "complete_five_case_acceptance": set(journeys) == set(CASES),
            "source": source_bindings(source_manifest, repository, expected_source, snapshot), "native_xml": native_xml(xml, journeys), "observations": observations,
            "reader_sha256": digest(Path(__file__)), "limits": ["Ephemeral SkillContainer getter observations do not establish persistence or restart ownership.",
            "Known extra order is the unchanged original source-set iteration after calculation, not a separate invocation trace.",
            "Only the observed original entity/item fields are validated; this is not a complete unchanged-state claim for all NBT.",
            "Nonzero absorption is qualified only if the report explicitly records it as observed."]}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--proof-dir", required=True, type=Path)
    parser.add_argument("--source-manifest", required=True, type=Path)
    parser.add_argument("--repository", required=True, type=Path)
    parser.add_argument("--xml", required=True, type=Path)
    parser.add_argument("--expected-source-sha256")
    parser.add_argument("--journeys", nargs="+", choices=tuple(CASES), default=tuple(CASES),
                        help="Explicit per-run subset; a subset never reports complete five-case acceptance")
    parser.add_argument("--source-snapshot", type=Path,
                        help="Optional retained original files, each still required to match the run's exact source hash")
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    result = verify(args.proof_dir, args.source_manifest, args.repository, args.xml, args.expected_source_sha256, tuple(args.journeys), args.source_snapshot)
    output = json.dumps(result, indent=2, sort_keys=True) + "\n"
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(output)
    print(output, end="")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
