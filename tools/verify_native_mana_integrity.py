#!/usr/bin/env python3
"""Read original source-bound native mana observations; never execute or amend a world.

Integer payments are checked as exact binary rational debits. Original Siphon
and Soul Drain credits deliberately retain their documented IEEE-754 rounding.
Java reference identity and controller funding are source-bound in-process
observations, not identities reconstructed from equal serialized values.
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

CASES = {
    "ORDINARY": "actualNativeQuoteDebitReceiptAndFreePathsKeepTheirOriginalOwners",
    "LIMITS": "numericLimitsRefuseBeforeEffectsAndObservedInvalidityCannotRevive",
    "CHANNELS": "originalPaidSoulChannelAndRealUpkeepRetainTheirExactPayment",
    "TRANSFER": "actualPaidSiphonKeepsOriginalIeeeTransferAndItsDistinctIntegerPayment",
}
PLANS = {
    "ORDINARY": ("no_target", "ordinary_insufficient", "ordinary_fractional_balance", "original_creative_free"),
    "LIMITS": ("rounded_integer_debit", "maximum_finite_balance", "raw_nan_payload", "raw_infinite_balance",
               "raw_negative_balance", "finite_earned_stat_quote_overflow", "observed_invalid_then_restored",
               "observed_capability_then_restored", "observed_registration_then_restored", "fresh_valid_invocation"),
    "CHANNELS": ("paid_soul_drain_entry", "paid_marionette_entry"),
    "TRANSFER": ("ordinary_native_transfer", "ordinary_native_transfer_rounding"),
}
ARC, DRAIN, LINK, SIPHON = "arc_lightning", "sans_soul_drain", "sans_soul_marionette", "absorption_2"
CATALOGUE = "addon/src/main/resources/data/huntersgates/powers/catalog.json"
PROVIDER = "addon/.runtime-libs/SLR1.3.3.jar"
PROVIDER_SHA = "06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb"
PROFILE = "pack-no-cities-no-transport-society-no-tacz"
RESOURCE = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+\Z")
BALANCE_FIELDS = {"player", "dimension", "game_time", "original_persistent_data", "mana", "mana_raw_bits",
                  "native_maximum", "intelligence", "original_effective_intelligence", "creative",
                  "actual_player_posts", "native_tick_count", "original_variables", "health"}
TOP_FIELDS = {"schema", "journey", "completed", "controlled_prerequisites", "fractional_contract", "operations",
              "actual_native_hits", "actual_source_ticks", "actual_owner_controls", "actual_final_owners"}
HIT_FIELDS = {"operation", "target", "game_time", "original_damage", "actual_pre", "health_before", "absorption_before",
              "original_target_before", "settled", "health_after", "absorption_after", "original_target_after", "actual_mana_bits"}
SOURCE_FIELDS = {"source", "ability", "game_time", "age_before", "mana_before_bits", "controlled_precision_input",
                 "prior_to_controlled_input", "original_owner_before", "original_source_before", "age_after", "removed",
                 "mana_after_bits", "original_owner_after", "original_source_after", "refundBudget", "submittedDamage",
                 "confirmedDamage", "refundedMana"}
RECEIPT_FIELDS = {"event", "actor", "session", "ability", "payment_kind", "paid", "native_mana_before", "native_mana_after",
                  "native_mana_before_bits", "native_mana_after_bits", "game_time", "catalogue"}


def f32(value: float) -> float:
    return struct.unpack(">f", struct.pack(">f", value))[0]


def bits(value: float) -> int:
    return struct.unpack(">q", struct.pack(">d", value))[0]


def from_bits(value: int) -> float:
    return struct.unpack(">d", struct.pack(">q", value))[0]


def same(actual: float, expected: float, label: str) -> None:
    require(bits(actual) == bits(expected), label + ": original double bits differ")


def same_float(actual: float, expected: float, label: str) -> None:
    require(struct.pack(">f", actual) == struct.pack(">f", expected), label + ": original float bits differ")


def native_value_equal(a, b) -> bool:
    if type(a) is not type(b):
        return False
    if isinstance(a, float):
        return bits(a) == bits(b)
    if isinstance(a, dict):
        return a.keys() == b.keys() and all(native_value_equal(a[k], b[k]) for k in a)
    if isinstance(a, (tuple, list)):
        return len(a) == len(b) and all(native_value_equal(x, y) for x, y in zip(a, b))
    return a == b


class NativeProof(NbtReader):
    def __init__(self, raw: bytes):
        require(0 < len(raw) <= 8 * 1024 * 1024, "Compressed mana proof bounds exceeded")
        decoder = zlib.decompressobj(31)
        try:
            self.data = decoder.decompress(raw, 16 * 1024 * 1024 + 1)
        except zlib.error as error:
            raise ValueError("Invalid original gzip proof") from error
        require(len(self.data) <= 16 * 1024 * 1024 and decoder.eof and not decoder.unused_data and not decoder.unconsumed_tail,
                "Truncated, concatenated or oversized original gzip proof")
        self.level, self.position, self.types = True, 0, {}

    def string(self) -> str:
        raw = self.read(self.number("H")).replace(b"\xc0\x80", b"\x00")
        return raw.decode("utf-8", "surrogatepass").encode("utf-16", "surrogatepass").decode("utf-16")

    def value(self, kind: int, path: tuple):
        if kind != 9:
            return super().value(kind, path)
        require(len(path) <= 64, "Original native list nesting exceeded")
        self.types[path] = kind
        child, size = self.number("B"), self.number("i")
        require(0 <= size <= 100_000 and (child in range(1, 13) or child == 0 and size == 0),
                "Unknown native list element type or bound")
        return [self.value(child, (*path, str(index))) for index in range(size)]


class View:
    def __init__(self, value, types: dict, path: tuple = ()):
        self.value, self.types, self.path = value, types, path

    def check(self, ok: bool, message: str) -> None:
        require(ok, "/".join(self.path) + ": " + message)

    def kind(self, kind: int) -> None:
        self.check(self.types.get(self.path) == kind, "wrong original NBT type")

    def child(self, key: str) -> "View":
        self.kind(10)
        self.check(type(self.value) is dict and key in self.value, "missing " + key)
        return View(self.value[key], self.types, (*self.path, key))

    def fields(self, fields: set[str]) -> None:
        self.kind(10)
        self.check(type(self.value) is dict and set(self.value) == fields, "unknown or missing fields")

    def text(self, maximum: int = 512, *, empty: bool = False) -> str:
        self.kind(8)
        self.check(type(self.value) is str and int(not empty) <= len(self.value) <= maximum, "unbounded or empty text")
        return self.value

    def integer(self, low: int = -(2**31), high: int = 2**31 - 1, kind: int = 3) -> int:
        self.kind(kind)
        self.check(type(self.value) is int and low <= self.value <= high, "invalid original integer")
        return self.value

    def tick(self) -> int:
        return self.integer(0, 2**63 - 1, 4)

    def flag(self) -> bool:
        return bool(self.integer(0, 1, 1))

    def number(self, kind: int = 6, *, low: float = -math.inf, high: float = math.inf, nonfinite: bool = False) -> float:
        self.kind(kind)
        self.check(type(self.value) is float and (nonfinite or math.isfinite(self.value) and low <= self.value <= high),
                   "invalid original floating value")
        return self.value

    def rows(self, low: int = 0, high: int = 160) -> list["View"]:
        self.kind(9)
        self.check(type(self.value) is list and low <= len(self.value) <= high, "original list exceeds bounds")
        return [View(v, self.types, (*self.path, str(i))) for i, v in enumerate(self.value)]

    def identity(self) -> str:
        self.kind(11)
        self.check(type(self.value) is tuple and len(self.value) == 4 and all(type(v) is int and -(2**31) <= v < 2**31 for v in self.value),
                   "original UUID requires four signed INT_ARRAY words")
        raw = b"".join(struct.pack(">i", v) for v in self.value)
        self.check(any(raw), "zero original UUID")
        return str(uuid.UUID(bytes=raw))


def raw_balance(value: View, raw: View) -> float:
    original = value.number(nonfinite=True)
    observed = raw.integer(-(2**63), 2**63 - 1, 4)
    decoded = from_bits(observed)
    # DataOutput.writeDouble canonicalizes NaN. The separate observed LONG is
    # the raw payload witness; a serialized NaN cannot recover reference bits.
    require(math.isnan(original) if math.isnan(decoded) else bits(original) == observed,
            "Serialized original mana and its observed raw bits disagree")
    return decoded


def exact_debit(before: float, amount: int, after: float) -> None:
    require(type(amount) is int and 0 < amount <= 2**31 - 1 and math.isfinite(before) and before >= amount,
            "Unsupported positive original integer debit input")
    residual = Fraction.from_float(before) - amount
    require(math.isfinite(after) and 0 <= after < before and Fraction.from_float(after) == residual,
            "Paid receipt has no exact representable original residual")
    same(after, max(0.0, before - amount), "Original native subtraction")


def native_quote(intelligence: float, band: str, *, stage: int = 1, targets: int = 1, modifier: float = 1.0) -> int:
    floors = {"NOMINAL": (20, .0035), "LOW": (80, .02), "MEDIUM": (200, .04), "HIGH": (600, .09), "APEX": (1500, .18)}
    require(band in floors and math.isfinite(intelligence) and math.isfinite(modifier), "Unsupported native quote inputs")
    floor, fraction = floors[band]
    basis = 1000.0 + 100.0 * max(0.0, intelligence)
    amount = max(float(floor), basis * fraction)
    amount *= (0.0, 1.0, 1.1, 1.2, 1.3, 1.4)[min(5, max(1, stage))]
    amount *= 1.0 + .15 * max(0, targets - 1)
    amount *= max(0.0, modifier)
    require(math.isfinite(amount), "Original quote is outside this fixture's finite formula envelope")
    return max(0, math.ceil(amount))


def cooldown(owner: dict, ability: str) -> int:
    persistent = owner["persistent"]
    key = "cd_huntersgates:" + ability
    if key not in persistent.value:
        return 0
    return max(0, persistent.child(key).tick() - owner["tick"])


def balance(view: View, *, final: bool = False) -> dict:
    view.fields(BALANCE_FIELDS | ({"actual_private_notices"} if final else set()))
    identity = view.child("player").identity()
    dimension = view.child("dimension").text()
    require(dimension == "minecraft:overworld", "Native fixture owner moved to a different original dimension")
    tick = view.child("game_time").tick()
    mana = raw_balance(view.child("mana"), view.child("mana_raw_bits"))
    variables = view.child("original_variables"); variables.kind(10)
    saved = variables.child("MP").number(nonfinite=True)
    require(math.isnan(saved) if math.isnan(mana) else bits(saved) == bits(mana), "Original PlayerVariables MP does not match its observation")
    intelligence = view.child("intelligence").number(low=0)
    same(variables.child("Intelligence").number(), intelligence, "Original Intelligence owner")
    require(variables.child("Level").number() == 80.0 and variables.child("prevLevel").number() == 80.0
            and not variables.child("Player").flag() and not variables.child("systemReleased").flag(),
            "Controlled original level/System prerequisites changed")
    effective = view.child("original_effective_intelligence").number(low=0)
    require(effective == intelligence and intelligence in (100.0, float(2**31 - 1)),
            "An unobserved intelligence modifier changed these bounded original fixture prices")
    maximum = view.child("native_maximum").number(low=1)
    # These controlled new owners have neither an earned job/Monarch modifier
    # nor a tournament cap. The actual getter must agree with original I basis.
    same(maximum, 1000.0 + 100.0 * effective, "Controlled original native capacity")
    persistent = view.child("original_persistent_data"); persistent.kind(10)
    require("huntersgates_tournament_limit" not in persistent.value, "A tournament cap changed the original fixture resource owner")
    require(persistent.child("cd_mana_refresh").tick() > tick, "Actual original regeneration hold is absent/expired")
    posts = view.child("actual_player_posts").integer(70, 2000)
    native_ticks = view.child("native_tick_count").integer(1, 2000)
    health = view.child("health").number(5, low=0)
    require(health > 0, "Native payment owner is not alive")
    notices = []
    if final:
        notices = [row.text(512) for row in view.child("actual_private_notices").rows(high=24)]
    return {"id": identity, "tick": tick, "mana": mana, "maximum": maximum, "intelligence": effective,
            "creative": view.child("creative").flag(), "posts": posts, "native_ticks": native_ticks,
            "persistent": persistent, "variables": variables, "health": health, "notices": notices, "view": view}


def paired(before: dict, after: dict) -> None:
    require(before["id"] == after["id"] and before["tick"] == after["tick"] and before["posts"] == after["posts"]
            and before["native_ticks"] == after["native_ticks"] and before["creative"] == after["creative"],
            "Synchronous native observation changed its actual owner/tick")
    same(before["maximum"], after["maximum"], "Stable original capacity during one operation")
    same(before["intelligence"], after["intelligence"], "Stable original price basis during one operation")


def paid_receipt(row: View, before: dict, after: dict, ability: str, price: int, catalogue: str,
                 payment_before: float | None = None) -> dict:
    row.fields(RECEIPT_FIELDS)
    require(row.child("actor").identity() == before["id"] and row.child("ability").text() == ability
            and row.child("payment_kind").text() == "PLAYER_MANA" and row.child("paid").integer(1) == price
            and row.child("game_time").tick() == before["tick"] and row.child("catalogue").text(64) == sha(catalogue),
            "Receipt does not belong to its actual native actor, ability, original quote or catalogue")
    actual_before = raw_balance(row.child("native_mana_before"), row.child("native_mana_before_bits"))
    actual_after = raw_balance(row.child("native_mana_after"), row.child("native_mana_after_bits"))
    same(actual_before, before["mana"] if payment_before is None else payment_before, "Actual paid before balance")
    same(actual_after, after["mana"], "Actual paid after balance")
    exact_debit(actual_before, price, actual_after)
    require(not before["creative"] and not after["creative"], "Creative/free resource became a positive paid receipt")
    return {"event": row.child("event").identity(), "session": row.child("session").identity(), "ability": ability,
            "paid": price, "before": actual_before, "after": actual_after, "tick": before["tick"]}


def original_health(view: View, target: str) -> tuple[float, float]:
    view.kind(10)
    require(view.child("UUID").identity() == target, "Original serialized damage target changed")
    return view.child("Health").number(5, low=0), view.child("AbsorptionAmount").number(5, low=0)


def hit(view: View) -> dict:
    view.fields(HIT_FIELDS)
    target = view.child("target").identity()
    hp, absorption = original_health(view.child("original_target_before"), target)
    after, after_absorption = original_health(view.child("original_target_after"), target)
    same_float(view.child("health_before").number(5, low=0), hp, "Original target before HP")
    same_float(view.child("health_after").number(5, low=0), after, "Original target after HP")
    same_float(view.child("absorption_before").number(5, low=0), absorption, "Original target before absorption")
    same_float(view.child("absorption_after").number(5, low=0), after_absorption, "Original target after absorption")
    original = view.child("original_damage").number(5, low=0)
    pre = view.child("actual_pre").number(5, low=0)
    settled = view.child("settled").number(5, low=0)
    absorbed = min(absorption, pre)
    same_float(settled, f32(pre - absorbed), "Original actual post-absorption damage")
    same_float(after_absorption, f32(max(0.0, f32(absorption - absorbed))), "Original absorption subtraction")
    same_float(after, f32(max(0.0, f32(hp - settled))), "Original native HP subtraction")
    require(original > 0 and pre > 0 and settled > 0 and after < hp, "Vacuous actual native damage witness")
    actual = max(0.0, f32(f32(f32(hp + absorption) - after) - after_absorption))
    return {"operation": view.child("operation").text(), "target": target, "tick": view.child("game_time").tick(),
            "original": original, "pre": pre, "settled": settled, "actual": actual,
            "health_before": hp, "health_after": after, "absorption_before": absorption, "absorption_after": after_absorption,
            "mana_bits": view.child("actual_mana_bits").integer(-(2**63), 2**63 - 1, 4)}


def owner_controls(rows: list[View], operations: dict) -> list[dict]:
    names = ("observed_invalid_then_restored", "observed_capability_then_restored", "observed_registration_then_restored")
    require(len(rows) == 3, "Missing actual in-flight owner invalidity observations")
    reports = []
    for row, name, control in zip(rows, names, ("MANA", "CAPABILITY", "REGISTRATION")):
        expected = {"operation", "control", "game_time", "original_before", "original_after_restoration"}
        if control == "CAPABILITY":
            expected |= {"replacement_observed", "actual_capability_replaced", "actual_original_capability_restored"}
        elif control == "REGISTRATION":
            expected |= {"actual_registration_absent", "actual_original_registration_restored"}
        row.fields(expected)
        operation = operations[name]
        require(row.child("operation").text() == name and row.child("control").text() == control
                and row.child("game_time").tick() == operation["before"]["tick"], "Changed original in-flight owner observation")
        before, after = row.child("original_before"), row.child("original_after_restoration")
        before.kind(10); after.kind(10)
        require(native_value_equal(before.value, after.value), "Original values were not restored after the actual invalid owner observation")
        require(native_value_equal(before.value, operation["before"]["variables"].value)
                and native_value_equal(after.value, operation["after"]["variables"].value),
                "The callback substituted another native capability value snapshot")
        same(before.child("MP").number(), operation["before"]["mana"], "Original callback MP")
        same(after.child("MP").number(), operation["after"]["mana"], "Restored callback MP")
        if control == "CAPABILITY":
            replacement = row.child("replacement_observed"); replacement.kind(10)
            require(row.child("actual_capability_replaced").flag() and row.child("actual_original_capability_restored").flag(),
                    "Actual native attachment replacement/restoration was not observed")
            same(replacement.child("MP").number(), operation["before"]["mana"], "Replacement native capability MP")
            same(replacement.child("Intelligence").number(), before.child("Intelligence").number(), "Replacement quote owner")
        elif control == "REGISTRATION":
            require(row.child("actual_registration_absent").flag() and row.child("actual_original_registration_restored").flag(),
                    "Actual canonical PlayerList invalidity/restoration was not observed")
        require(not operation["receipts"] and operation["hit_count"] > 0 and cooldown(operation["after"], ARC) == 0,
                "A restored old owner revived the earlier paid invocation")
        reports.append({"control": control, "tick": operation["before"]["tick"], "actual_hits": operation["hit_count"],
                        "identity_limit": "Java reference/canonical-map identity is asserted inside the bound native fixture; equal NBT is only a value observation."})
    return reports


def verify_proof(data: dict, types: dict, catalogue: dict, catalogue_sha: str, filename: str | None = None) -> dict:
    root = View(data, types)
    require(root.child("schema").integer() == 2 and root.child("completed").flag(), "Incomplete, malformed or future native mana proof")
    journey = root.child("journey").text()
    require(journey in CASES, "Unknown native mana journey")
    extra = {"original_capability_serialized", "original_capability_reopened"} if journey == "ORDINARY" else (
        {"original_channel_mana_after", "original_channel_entry_paid"} if journey == "CHANNELS" else set())
    root.fields(TOP_FIELDS | extra)
    root.child("controlled_prerequisites").text(1024); root.child("fractional_contract").text(1024)
    owners = [balance(v, final=True) for v in root.child("actual_final_owners").rows(1, 2)]
    require(len(owners) == (2 if journey == "TRANSFER" else 1) and len({o["id"] for o in owners}) == len(owners),
            "Missing or substituted native final resource owners")
    actor = owners[0]["id"]
    if filename is not None:
        require(filename == journey.lower() + "-" + actor + ".nbt", "Original proof filename/owner mismatch")
    actual_hits = [hit(v) for v in root.child("actual_native_hits").rows(high=40)]
    rows = root.child("operations").rows(1, 16)
    require(tuple(row.child("operation").text() for row in rows) == PLANS[journey], "Missing, duplicated or reordered actual native operations")
    operations, receipts = {}, []
    last_tick = -1
    for row in rows:
        name = row.child("operation").text()
        fields = {"operation", "game_time", "before", "native_return", "after", "actual_hits", "receipts"}
        if name in ("ordinary_fractional_balance", "ordinary_native_transfer", "ordinary_native_transfer_rounding"):
            fields.add("actual_native_quote")
        if name in PLANS["LIMITS"][:6]:
            fields |= {"actual_narrowed_native_quote", "numeric_status"}
        if journey == "TRANSFER":
            fields |= {"donor_before", "donor_after", "actual_catalogue_drain"}
        row.fields(fields)
        before, after = balance(row.child("before")), balance(row.child("after")); paired(before, after)
        require(before["id"] == actor and row.child("game_time").tick() == before["tick"] >= last_tick
                and row.child("native_return").flag(), "Original registry/tick ownership is missing")
        last_tick = before["tick"]
        n_hits = row.child("actual_hits").integer(0, 40)
        synchronous = [h for h in actual_hits if h["operation"] == name and h["tick"] == before["tick"]]
        require(len(synchronous) == n_hits, "Actual synchronous native hit count differs")
        paid = row.child("receipts").rows(high=2)
        op = {"before": before, "after": after, "hit_count": n_hits, "receipts": [], "view": row}
        operations[name] = op
        useful = name in {"ordinary_fractional_balance", "fresh_valid_invocation", *PLANS["CHANNELS"], *PLANS["TRANSFER"]}
        ability = (DRAIN if name == "paid_soul_drain_entry" else LINK if name == "paid_marionette_entry" else
                   SIPHON if journey == "TRANSFER" else "lightning_mantle" if name == "original_creative_free" else ARC)
        require(ability in catalogue, "Actual authored native ability is absent")
        price = (math.ceil(before["maximum"] * (.10 if ability == DRAIN else .05)) if ability in (DRAIN, LINK)
                 else native_quote(before["intelligence"], catalogue[ability]["cost"]))
        payment_before = None
        if journey == "TRANSFER":
            donor_before, donor_after = balance(row.child("donor_before")), balance(row.child("donor_after")); paired(donor_before, donor_after)
            require(donor_before["id"] == owners[1]["id"] and donor_before["tick"] == before["tick"] and not donor_before["creative"],
                    "Original transfer donor/session changed")
            drain = row.child("actual_catalogue_drain").number(low=0)
            specs = [s for s in catalogue[SIPHON]["operators"] if s.get("mode") == "mana_drain"]
            require(len(specs) == 1 and drain == specs[0]["drain"] == 20.0, "Original authored Siphon amount changed")
            require(bits(before["mana"]) == bits(4000.25 if name.endswith("transfer") else 500.2)
                    and bits(donor_before["mana"]) == bits(400.5 if name.endswith("transfer") else 1000.0),
                    "Original ordinary transfer prerequisites were substituted")
            moved = min(min(drain, donor_before["mana"]), max(0.0, before["maximum"] - before["mana"]))
            require(moved == 20 and before["mana"] >= price, "Original Siphon transfer is no longer affordable/nonvacuous")
            payment_before = before["mana"] + moved
            same(donor_after["mana"], donor_before["mana"] - moved, "Original IEEE donor subtraction")
            if name.endswith("rounding"):
                require(bits(payment_before - before["mana"]) != bits(donor_before["mana"] - donor_after["mana"]),
                        "Real ordinary unequal IEEE transfer rounding was not exercised")
            require(n_hits > 0 and all(h["target"] == donor_before["id"] for h in synchronous), "Siphon did not damage its exact actual donor")
            op.update(donor_before=donor_before, donor_after=donor_after, original_moved=moved)
        if useful:
            require(len(paid) == 1 and cooldown(after, ability) == catalogue[ability]["cooldown_ticks"],
                    "Useful native operation has no single original payment/cooldown")
            receipt = paid_receipt(paid[0], before, after, ability, price, catalogue_sha, payment_before)
            op["receipts"].append(receipt); receipts.append(receipt)
            if ability not in (DRAIN, LINK):
                require(n_hits > 0, "Useful actual cast has no native HP outcome")
            if "actual_native_quote" in row.value:
                require(row.child("actual_native_quote").integer(1) == price, "Observed original quote differs from independently recomputed native price")
        else:
            require(not paid, "Unpaid/free/refused native operation fabricated a receipt")
            same(after["mana"], before["mana"], "Unpaid original MP preservation")
            require(cooldown(after, ability) == 0, "Unpaid/refused source acquired a native cooldown")
            if name not in PLANS["LIMITS"][6:9]:
                require(n_hits == 0, "Refused/free control unexpectedly executed harmful native work")
        if name in PLANS["LIMITS"][:6]:
            index = PLANS["LIMITS"].index(name)
            expected = (float(2**60), float.fromhex("0x1.fffffffffffffp+1023"), from_bits(0x7ff8000000000012), math.inf, -1.0,
                        1000.0 + 100.0 * (2**31 - 1))[index]
            same(before["mana"], expected, "Actual named unsupported raw input")
            require(row.child("actual_narrowed_native_quote").integer(0) == min(2**31 - 1, price), "Original saturated quote was replaced")
            row.child("numeric_status").text(512)
            if index < 2:
                require(Fraction.from_float(max(0.0, before["mana"] - price)) != Fraction.from_float(before["mana"]) - price,
                        "The supposed unsupported positive integer debit was actually exact")
            if index == 5:
                require(price > 2**31 - 1 and before["intelligence"] == float(2**31 - 1), "Actual finite native quote overflow was not reached")
        elif name == "ordinary_insufficient":
            require(before["mana"] == 0.0 and price > 0, "Missing ordinary native insufficient funds prerequisite")
        elif name == "original_creative_free":
            require(before["creative"] and after["creative"], "Native free path was not actual creative mode")
        elif not before["creative"]:
            require(before["mana"] >= 0 and math.isfinite(before["mana"]), "Unexpected invalid native owner in a normal operation")
        for h in synchronous:
            expected_mana = before["mana"] if payment_before is None else payment_before
            require(h["mana_bits"] == bits(expected_mana), "Actual hit was not before its distinct original registry payment")
    require(len({r["event"] for r in receipts}) == len(receipts) and len({r["session"] for r in receipts}) == 1,
            "Paid events were replayed or borrowed from another native cast session")
    require(all(h["operation"] in operations for h in actual_hits), "Native hit names an unknown operation")
    if journey != "CHANNELS":
        require(all(h["tick"] == operations[h["operation"]]["before"]["tick"] for h in actual_hits),
                "An unbound later native hit was substituted for this synchronous operation")
    controls = root.child("actual_owner_controls").rows(high=3)
    observed_controls = owner_controls(controls, operations) if journey == "LIMITS" else []
    require(journey == "LIMITS" or not controls, "Unexpected owner invalidity fixture in another journey")
    if journey == "ORDINARY":
        for key in ("original_capability_serialized", "original_capability_reopened"):
            original = root.child(key); original.kind(10)
            same(original.child("MP").number(), operations["ordinary_fractional_balance"]["after"]["mana"], "Original capability roundtrip MP")
        require(all(h["operation"] == "ordinary_fractional_balance" for h in actual_hits), "Unpaid ordinary operation borrowed a hit")
    source_rows = root.child("actual_source_ticks").rows(high=140)
    channels = verify_channels(source_rows, actual_hits, operations, root, catalogue) if journey == "CHANNELS" else None
    require(journey == "CHANNELS" or not source_rows, "Unexpected delayed source ticks")
    final_mana = operations[PLANS[journey][-1]]["after"]["mana"] if journey != "CHANNELS" else channels["last_supported_mana"]
    same(owners[0]["mana"], final_mana, "Final actual original resource owner")
    require(not owners[0]["creative"] and owners[0]["tick"] >= last_tick, "Final original owner/tick was replaced")
    if journey == "TRANSFER":
        same(owners[1]["mana"], operations[PLANS[journey][-1]]["donor_after"]["mana"], "Final original transfer donor")
        first = operations[PLANS[journey][0]]; second = operations[PLANS[journey][1]]
        require(second["before"]["tick"] >= first["before"]["tick"] + catalogue[SIPHON]["cooldown_ticks"],
                "Second Siphon bypassed its original native cooldown")
    return {"journey": journey, "actor": actor, "original_owners": [o["id"] for o in owners], "actual_native_hits": len(actual_hits),
            "paid_events": [{k: r[k] for k in ("event", "session", "ability", "paid", "tick")} for r in receipts],
            "in_flight_owner_controls": observed_controls, "original_source_ticks": len(source_rows), "channels": channels,
            "private_notice_count": sum(len(o["notices"]) for o in owners), "actual_player_posts": [o["posts"] for o in owners]}


def verify_channels(rows: list[View], hits: list[dict], operations: dict, root: View, catalogue: dict) -> dict:
    require(100 <= len(rows) <= 140, "Missing actual native controller lifetime/upkeep observations")
    by_ability = {DRAIN: [], LINK: []}
    for row in rows:
        row.fields(SOURCE_FIELDS)
        ability = row.child("ability").text(); require(ability in by_ability, "Unknown delayed native source")
        by_ability[ability].append(row)
    require(tuple(r.child("ability").text() for r in rows) == (DRAIN,) * len(by_ability[DRAIN]) + (LINK,) * len(by_ability[LINK]),
            "Actual source observations overlap/reorder distinct paid native admissions")
    report, source_ids, all_hits = {}, set(), []
    for ability, operation_name in ((DRAIN, "paid_soul_drain_entry"), (LINK, "paid_marionette_entry")):
        observed = by_ability[ability]
        require(len(observed) == (61 if ability == DRAIN else 41), "Actual original source age/prefix differs")
        operation = operations[operation_name]; entry = operation["receipts"][0]
        previous_mana, previous_tick = entry["after"], entry["tick"] - 1
        previous_submitted, previous_confirmed, previous_refunded, original_budget = 0.0, 0.0, 0.0, -1.0
        source_id, paid_upkeep, refund_gain, pulse_hits, precision = None, 0, 0.0, 0, None
        impact = catalogue["sans_soul_impact"]["operators"]
        drain = catalogue[DRAIN]["operators"]
        require(len(impact) == len(drain) == 1 and impact[0]["damage"] == drain[0]["damage"] == 7.0,
                "The actual authored whole-channel damage budget changed")
        source_budget = f32(min(1024.0, impact[0]["damage"] + math.sqrt(max(0.0, operation["before"]["intelligence"])) * .65))
        last_target = None
        for index, row in enumerate(observed):
            identity = row.child("source").identity()
            if source_id is None: source_id = identity
            require(identity == source_id and row.child("age_before").integer(0, 140) == index
                    and row.child("age_after").integer(1, 140) == index + 1, "Original source changed identity or invented elapsed age")
            before, after = balance(row.child("original_owner_before")), balance(row.child("original_owner_after")); paired(before, after)
            require(before["id"] == operation["before"]["id"] and row.child("game_time").tick() == before["tick"] > previous_tick,
                    "Actual controller ticks changed owner or failed to advance native time")
            if index > 0: require(before["tick"] == previous_tick + 1, "Skipped or manufactured native source tick")
            previous_tick = before["tick"]
            require(row.child("mana_before_bits").integer(-(2**63), 2**63 - 1, 4) == bits(before["mana"])
                    and row.child("mana_after_bits").integer(-(2**63), 2**63 - 1, 4) == bits(after["mana"]),
                    "Source tick balance differs from its actual original owner")
            for key in ("original_source_before", "original_source_after"):
                native = row.child(key); native.kind(10)
                require(native.child("UUID").identity() == identity, "Original source serializer identity differs")
            controlled = row.child("controlled_precision_input").flag()
            prior_input = row.child("prior_to_controlled_input").number()
            if controlled:
                require(ability == LINK and index == 40 and precision is None, "Precision input substituted another original source/tick")
                same(prior_input, previous_mana, "Actual original balance before disclosed precision input")
                same(before["mana"], float.fromhex("0x1.fffffffffffffp+1023"), "Actual unsupported upkeep input")
                precision = prior_input
            else:
                same(before["mana"], previous_mana, "Native source MP continuity")
                same(prior_input, before["mana"], "Uncontrolled original source balance")
            removed = row.child("removed").flag()
            require(removed == (index == len(observed) - 1), "Actual source ended early or survived its terminal prefix")
            tick_hits = [h for h in hits if h["tick"] == before["tick"] and h["operation"] == operation_name]
            all_hits.extend(tick_hits)
            require(all(h["mana_bits"] == bits(before["mana"]) for h in tick_hits), "Source damage followed an unobserved prior refund/debit")
            budget = row.child("refundBudget").number(low=-1)
            submitted = row.child("submittedDamage").number(low=0)
            confirmed = row.child("confirmedDamage").number(low=0)
            refunded = row.child("refundedMana").number(low=0)
            if ability == DRAIN:
                pulse = (index + 1) % 10 == 0 and index < 60
                if pulse:
                    require(len(tick_hits) == 1 and budget > 0, "A genuine expected original channel pulse is missing")
                    same(budget, source_budget, "Original PowerEngine whole-channel damage budget")
                    if original_budget < 0: original_budget = budget
                    same(budget, original_budget, "One source-owned native damage budget")
                    amount = min(budget - previous_submitted, budget * ((7.0 / 6.0) / 7.0))
                    same_float(tick_hits[0]["original"], f32(amount), "Original submitted pulse damage")
                    if last_target is None:
                        require(tick_hits[0]["health_before"] == 2000.0 and tick_hits[0]["absorption_before"] == 0.0,
                                "The controlled original hostile did not begin its actual channel at full health")
                    else:
                        require(tick_hits[0]["target"] == last_target["target"], "Native channel switched its actual bound hostile")
                        same_float(tick_hits[0]["health_before"], last_target["health_after"], "Original target HP continuity across pulses")
                        same_float(tick_hits[0]["absorption_before"], last_target["absorption_after"], "Original target absorption continuity")
                    last_target = tick_hits[0]
                    same(submitted, previous_submitted + amount, "Original submitted source budget")
                    same(confirmed, previous_confirmed + min(amount, tick_hits[0]["actual"]), "Original confirmed hostile HP contribution")
                    cap = entry["paid"] * .5
                    entitled = min(cap, (cap * confirmed) / budget)
                    request = max(0.0, entitled - previous_refunded)
                    restored = min(request, max(0.0, before["maximum"] - before["mana"]))
                    same(refunded, entitled if request > 0 else previous_refunded, "Original cumulative consumed refund entitlement")
                    same(after["mana"], before["mana"] + restored, "Original IEEE fractional refund addition")
                    refund_gain += after["mana"] - before["mana"]; pulse_hits += 1
                else:
                    require(not tick_hits, "Unscheduled source damage supplied a channel refund")
                    same(budget, original_budget, "Unchanged source budget between native pulses")
                    same(submitted, previous_submitted, "Unchanged submitted source budget")
                    same(confirmed, previous_confirmed, "Unchanged confirmed source damage")
                    same(refunded, previous_refunded, "No idle original refund entitlement")
                    same(after["mana"], before["mana"], "No idle native refund")
            else:
                require(not tick_hits and budget == -1 and submitted == confirmed == refunded == 0,
                        "Non-damaging original upkeep source fabricated a refund")
                if index == 20:
                    upkeep = math.ceil(before["maximum"] * .01)
                    exact_debit(before["mana"], upkeep, after["mana"]); paid_upkeep += 1
                else:
                    same(after["mana"], before["mana"], "Original no-extra-upkeep balance")
                if index == 40:
                    require(controlled and removed and before["mana"] - math.ceil(before["maximum"] * .01) == before["mana"],
                            "Actual later original upkeep did not exercise an unrepresentable debit")
            require(cooldown(after, ability) == max(0, operation["after"]["persistent"].child("cd_huntersgates:" + ability).tick() - after["tick"]),
                    "Original delayed source rewrote its own cooldown")
            previous_mana, previous_submitted, previous_confirmed, previous_refunded = after["mana"], submitted, confirmed, refunded
        require(source_id not in source_ids, "A distinct native admission reused its earlier source")
        source_ids.add(source_id)
        report[ability] = {"source": source_id, "actual_ticks": len(observed), "actual_damage_pulses": pulse_hits,
                           "actual_integer_upkeeps": paid_upkeep, "original_ieee_refund_gain": refund_gain}
        if ability == DRAIN:
            require(pulse_hits == 6 and previous_mana > entry["after"] and previous_mana - entry["after"] <= entry["paid"] * .5 + 8 * math.ulp(previous_mana),
                    "The actual complete bounded channel refund was not observed")
            same(root.child("original_channel_mana_after").number(), previous_mana, "Final original channel owner")
            require(root.child("original_channel_entry_paid").integer(1) == entry["paid"], "Original paid channel input changed")
            same(operations["paid_marionette_entry"]["before"]["mana"], previous_mana, "Distinct later source uses actual original post-channel balance")
        else:
            require(paid_upkeep == 1 and precision is not None, "Missing actual earlier paid upkeep and later precision refusal")
            report["last_supported_mana"] = precision
    require(len(all_hits) == len(hits), "A native channel damage observation was not bound to its own actual tick")
    return report


def strict_json(raw: bytes):
    def unique(items):
        result = {}
        for key, value in items:
            require(key not in result, "Duplicate JSON input key")
            result[key] = value
        return result
    return json.loads(raw, object_pairs_hook=unique, parse_constant=lambda _: (_ for _ in ()).throw(ValueError("Nonfinite JSON input")))


def required_sources() -> set[str]:
    base = "addon/src/main/java/com/huntersandgates/"
    return {
        CATALOGUE, "addon/src/main/resources/huntersgates.mixins.json", "addon/src/main/resources/META-INF/neoforge.mods.toml",
        "addon/src/gameTest/java/com/huntersandgates/test/NativeManaIntegrityGameTests.java",
        "addon/src/gameTest/java/com/huntersandgates/test/TestHunters.java",
        "addon/src/gameTest/java/com/huntersandgates/test/PvpBatchFixture.java", "addon/build.gradle",
        *{base + p for p in (
            "power/NativeManaArithmetic.java", "power/NativeManaPayments.java", "power/NativeCastCommits.java", "power/PowerAbilities.java",
            "power/PowerCombat.java", "power/PowerProfiles.java", "platform/PowerCatalog.java", "platform/PowerEngine.java",
            "platform/PowerOperations.java", "platform/PowerTargets.java", "platform/PowerSustain.java",
            "platform/extensions/NativePercentRules.java", "platform/extensions/FamilyExecution.java",
            "platform/extensions/LeasedFamilyController.java", "platform/extensions/FamilyModules.java",
            "families/sans/SansSoulController.java", "families/sans/SansTechniqueRegistration.java",
            "families/sans/SansPassiveRules.java", "families/sans/SansQualification.java", "families/sans/SansNativePassives.java",
            "families/sans/SansBlasterProfiles.java", "families/sans/SansSustainedProfiles.java",
            "families/sans/SansNativeReactions.java", "families/sans/ColossusNativeRuntime.java",
            "tournament/TournamentSuppression.java", "mixin/TournamentManaMixin.java", "mixin/SansNativeManaMixin.java",
            "mixin/ContributedCastCommitMixin.java", "mixin/NativeManaQuoteObservationMixin.java",
            "integration/NativeHunterAccess.java", "progression/PowerProgression.java")},
    }


def relative_file(root: Path, relative: str) -> Path:
    require(type(relative) is str and 0 < len(relative) <= 1024 and not Path(relative).is_absolute()
            and ".." not in Path(relative).parts and "\\" not in relative, "Unsafe original source/output path")
    path = root / relative
    require(path.is_file() and not path.is_symlink() and path.resolve().is_relative_to(root.resolve())
            and path.stat().st_size <= 256 * 1024 * 1024, "Missing, linked, oversized or escaped source/output: " + relative)
    return path


def hash_map(value, label: str) -> dict:
    require(type(value) is dict and 0 < len(value) <= 30_000, "Missing or unbounded " + label)
    for relative, checksum in value.items():
        require(type(relative) is str and not Path(relative).is_absolute() and ".." not in Path(relative).parts
                and "\\" not in relative and len(relative) <= 1024, "Unsafe " + label + " path")
        sha(checksum)
    return value


def current_inventory(repository: Path, roots: list[str], *, classes: bool) -> dict:
    result = {}
    for relative in roots:
        directory = repository / relative
        require(directory.is_dir() and not directory.is_symlink() and directory.resolve().is_relative_to(repository),
                "Missing or linked original compiled/resource root")
        for path in sorted(directory.rglob("*")):
            require(not path.is_symlink(), "Linked compiled/resource input")
            if not path.is_file() or classes and path.suffix != ".class":
                continue
            name = path.relative_to(repository).as_posix()
            require(len(result) < 30_000, "Original compiled/resource inventory exceeds bound")
            if classes:
                with path.open("rb") as stream:
                    require(stream.read(4) == b"\xca\xfe\xba\xbe", "An alleged compiled input is not an actual JVM class")
            result[name] = digest(relative_file(repository, name))
    return result


def source_bindings(manifest: Path, repository: Path, expected: str, snapshot: Path | None = None) -> dict:
    raw = bounded(manifest, 16 * 1024 * 1024)
    require(hashlib.sha256(raw).hexdigest() == sha(expected), "Original pre-native source manifest hash changed")
    data = strict_json(raw)
    require(type(data) is dict and type(data.get("schema")) is int and data["schema"] == 1
            and data.get("source_mode") in {"working_tree_diagnostic", "published_commit"}, "Unknown original source binding mode/schema")
    require(("files" in data) != ("source_files" in data), "Ambiguous original source input mapping")
    require(type(data.get("head")) is str and re.fullmatch(r"[0-9a-f]{40}", data["head"]), "Missing exact original base revision")
    repository = repository.resolve()
    sources = hash_map(data.get("files", data.get("source_files")), "source inputs")
    required = required_sources()
    require(required <= sources.keys(), "Missing original producer source binding: " + ", ".join(sorted(required - sources.keys())))
    if snapshot is not None:
        require(snapshot.is_dir() and not snapshot.is_symlink(), "Missing or linked retained original source snapshot")
        snapshot = snapshot.resolve()
    bound, retained = {}, []
    for relative in sorted(required):
        using_snapshot = snapshot is not None and (snapshot / relative).exists()
        path = relative_file(snapshot if using_snapshot else repository, relative)
        require(digest(path) == sources[relative], "Original producer source changed: " + relative)
        bound[relative] = sources[relative]
        if using_snapshot: retained.append(relative)
    class_roots = ["addon/build/classes/java/main", "addon/build/classes/java/gameTest-" + PROFILE]
    resource_roots = ["addon/build/resources/main", "addon/build/resources/gameTest"]
    require(data.get("runtime_profile") == PROFILE and data.get("class_roots") == class_roots
            and data.get("resource_roots") == resource_roots, "Wrong actual compiled runtime profile/roots")
    classes = hash_map(data.get("compiled_files"), "compiled inputs")
    resources = hash_map(data.get("processed_resources"), "processed resources")
    required_classes = {class_roots[0] + "/com/huntersandgates/" + p for p in (
        "power/NativeManaArithmetic.class", "power/NativeManaPayments.class", "power/NativeCastCommits.class",
        "mixin/NativeManaQuoteObservationMixin.class", "mixin/ContributedCastCommitMixin.class")}
    required_classes |= {class_roots[1] + "/com/huntersandgates/test/" + n + ".class" for n in
                         ("NativeManaIntegrityGameTests", "NativeManaIntegrityGameTests$Observation", "TestHunters", "PvpBatchFixture")}
    require(required_classes <= classes.keys(), "Missing actual transformed-candidate/fixture compiled inputs")
    require(current_inventory(repository, class_roots, classes=True) == classes, "Actual compiled inputs changed after the pre-native freeze")
    require(current_inventory(repository, resource_roots, classes=False) == resources, "Actual processed resources changed after the pre-native freeze")
    for relative in (CATALOGUE, "addon/src/main/resources/huntersgates.mixins.json"):
        processed = relative.replace("addon/src/main/resources/", "addon/build/resources/main/")
        require(resources.get(processed) == sources[relative], "Compiled runtime substituted an authored catalogue/mixin resource")
    jar_path = relative_file(repository, PROVIDER)
    require(digest(jar_path) == PROVIDER_SHA, "Wrong pinned original native mana provider")
    jars = data.get("all_local_native_jars")
    if jars is not None:
        jars = hash_map(jars, "pinned native providers")
        require(jars.get(PROVIDER) == PROVIDER_SHA, "Original runtime provider inventory omitted the pinned mana owner")
        actual = {p.relative_to(repository).as_posix(): digest(relative_file(repository, p.relative_to(repository).as_posix()))
                  for p in sorted((repository / "addon/.runtime-libs").glob("*.jar"))}
        require(actual == jars, "Original native provider inventory changed after capture")
    if data["source_mode"] == "published_commit":
        from capture_infinite_evolution_checkpoint import source_state
        require(source_state(repository, data["head"]) == sources, "Published source claim does not match the actual clean checkout")
    return {"manifest_sha256": expected, "mode": data["source_mode"], "base_revision": data["head"],
            "required_original_sources": bound, "retained_source_paths": retained, "runtime_profile": PROFILE,
            "compiled_inputs": len(classes), "processed_resources": len(resources), "all_current_inputs_unchanged": True,
            "pinned_slr_sha256": PROVIDER_SHA, "native_jar_inventory_count": len(jars) if jars is not None else None,
            "limit": "Input identity is checked independently; the native XML supplies actual execution. Working-tree diagnostics do not claim a published revision."}


def native_xml(path: Path, journeys: tuple[str, ...]) -> dict:
    raw = bounded(path, 8 * 1024 * 1024)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unsafe native XML declarations")
    root = ET.fromstring(raw)
    cases = {}
    for case in root.iter("testcase"):
        name = case.get("name", "").lower()
        for journey in journeys:
            wanted = CASES[journey].lower()
            if name == wanted or name.endswith("." + wanted):
                require(journey not in cases and not any(case.find(k) is not None for k in ("failure", "error", "skipped")),
                        "Required actual native mana case failed, skipped or duplicated")
                seconds = float(case.get("time", "nan"))
                require(math.isfinite(seconds) and seconds > 0, "Missing actual native case duration")
                cases[journey] = {"name": case.get("name"), "seconds": seconds}
    require(set(cases) == set(journeys), "Missing required actual native mana cases")
    return {"sha256": hashlib.sha256(raw).hexdigest(), "cases": cases}


def read_catalogue(path: Path) -> tuple[dict, str]:
    raw = bounded(path, 4 * 1024 * 1024)
    data = strict_json(raw)
    require(type(data) is dict and type(data.get("schema")) is int and data["schema"] == 1
            and type(data.get("abilities")) is list and 1 <= len(data["abilities"]) <= 2048, "Malformed original authored catalogue")
    result = {}
    for row in data["abilities"]:
        require(type(row) is dict and type(row.get("id")) is str and row["id"] not in result, "Duplicate or malformed authored ability")
        result[row["id"]] = row
    require({ARC, DRAIN, LINK, SIPHON, "lightning_mantle", "sans_soul_impact"} <= result.keys(), "Missing actual original fixture abilities")
    return result, hashlib.sha256(raw).hexdigest()


def read_proof(path: Path, catalogue: dict, catalogue_sha: str) -> dict:
    raw = bounded(path, 8 * 1024 * 1024)
    parser = NativeProof(raw)
    observation = verify_proof(parser.root(), parser.types, catalogue, catalogue_sha, path.name)
    return {"file": path.name, "sha256": hashlib.sha256(raw).hexdigest(), "bytes": len(raw), **observation}


def verify(directory: Path, source_manifest: Path, repository: Path, xml: Path, expected_source: str,
           journeys: tuple[str, ...] = tuple(CASES), snapshot: Path | None = None) -> dict:
    require(1 <= len(journeys) <= 4 and len(set(journeys)) == len(journeys) and set(journeys) <= CASES.keys(),
            "Unknown, duplicate or empty requested native journeys")
    source = source_bindings(source_manifest, repository, expected_source, snapshot)
    catalogue_path = (snapshot / CATALOGUE) if snapshot is not None and (snapshot / CATALOGUE).exists() else repository / CATALOGUE
    catalogue, catalogue_sha = read_catalogue(catalogue_path)
    require(directory.is_dir() and not directory.is_symlink(), "Missing or linked original native proof directory")
    files = sorted(directory.glob("*.nbt"))
    require(len(files) == len(journeys) and all(not p.is_symlink() for p in files), "Exactly the requested untouched native proofs are required")
    observations = [read_proof(path, catalogue, catalogue_sha) for path in files]
    require({o["journey"] for o in observations} == set(journeys)
            and len({o["actor"] for o in observations}) == len(journeys), "Duplicate, foreign or missing actual native journey/actor")
    all_events = [r["event"] for o in observations for r in o["paid_events"]]
    require(len(set(all_events)) == len(all_events), "Paid native event was reused across original journeys")
    return {"schema": 1, "result": "PASS", "complete_four_case_acceptance": set(journeys) == set(CASES),
            "scope": "Actual original registry/controller operations, native actor resources and exact integer paid receipts",
            "requested_journeys": list(journeys), "source": source, "native_xml": native_xml(xml, journeys),
            "catalogue_sha256": catalogue_sha, "observations": observations, "reader_sha256": digest(Path(__file__)),
            "limits": [
                "These are controlled existing native level/family prerequisites, not newly earned stats or newly acquired abilities.",
                "Java object/connection/canonical PlayerList identity is asserted by the bound actual fixture; NBT proves values only.",
                "Source age/refund counters and funded lease identity are actual ephemeral owner observations, not restart receipts.",
                "Only the ordinary player's capability serializer roundtrip is tested; no second-JVM mana recovery is claimed.",
                "Ordinary IEEE Siphon/refund rounding is preserved. Exact-real fractional conservation and extreme credit/transfer protection are not claimed.",
                "The reader recomputes payment/quote/channel-budget and HP settlement math; it does not recompute every installed combat listener.",
                "Private numeric status is observed synchronously; an outbound notice count of zero does not prove client rendering.",
            ]}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--proof-dir", required=True, type=Path)
    parser.add_argument("--source-manifest", required=True, type=Path)
    parser.add_argument("--expected-source-sha256", required=True)
    parser.add_argument("--repository", required=True, type=Path)
    parser.add_argument("--xml", required=True, type=Path)
    parser.add_argument("--journeys", nargs="+", choices=tuple(CASES), default=tuple(CASES))
    parser.add_argument("--source-snapshot", type=Path)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    result = verify(args.proof_dir, args.source_manifest, args.repository, args.xml, args.expected_source_sha256,
                    tuple(args.journeys), args.source_snapshot)
    output = json.dumps(result, indent=2, sort_keys=True, allow_nan=False) + "\n"
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(output)
    print(output, end="")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
