#!/usr/bin/env python3
"""Read exact native evidence for automatic, fully funded annex construction.

This is a separate long journey. Its authored original cohort and finite input
stock do not establish natural generation, upstream production, an actual
restart, or a complete district. The original shop journey stays unchanged.
"""
from __future__ import annotations

import argparse
from collections import Counter
import hashlib
import json
import math
from pathlib import Path
import re
import subprocess
import uuid
import xml.etree.ElementTree as ET

from verify_autonomous_development import source_manifest


SELECTOR = "originalengineerautomaticallyreservesbuildsandopensanadditionalshopfromnewsales"
CYCLE_WAIT_LIMIT = 24_000
BUILD_TICK_LIMIT = (23_999 * 651 + 393 - 1) // 393
TICK_RATE = 20
EXPECTED_STEPS = 651
EXPECTED_CELLS = 654
EXPECTED_PICKUPS = 117
EXPECTED_COMMITMENT = 5_651
ORDERED_ITEMS_SHA256 = "db489566046c554a2383bbfd82ef1ce64c2119656188ea6b71dbba4d103a17b3"
NEGATIVE_Z_ITEMS_SHA256 = "876a93ba4b8e7648a6e9b11c525a339f3630f3ef9d78f0a6ea11cad3d708fc71"
MATERIALS = {"minecraft:" + name: count for name, count in {
    "barrel": 2, "copper_block": 2, "crafting_table": 1, "gray_concrete": 44,
    "iron_bars": 13, "iron_block": 1, "iron_door": 3, "lectern": 2,
    "light_blue_stained_glass": 70, "sea_lantern": 9, "smoker": 1,
    "smooth_quartz": 244, "smooth_quartz_slab": 44, "smooth_quartz_stairs": 1,
    "smooth_stone": 112, "smooth_stone_slab": 5, "white_concrete": 97,
}.items()}
SHA256 = re.compile(r"[0-9a-f]{64}")
SCOPE = ("Authored original cohort and finite supplied materials; automatic funded annex construction, "
         "native shop use, resident walking and capacity hold. No natural generation, upstream production, "
         "restart or complete-district acceptance.")


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def bounded(path: Path, limit: int = 16 * 1024 * 1024) -> bytes:
    require(path.is_file() and not path.is_symlink(), "Missing or linked original evidence: " + str(path))
    require(0 < path.stat().st_size <= limit, "Empty or oversized original evidence: " + str(path))
    return path.read_bytes()


def digest(raw: bytes) -> str:
    return hashlib.sha256(raw).hexdigest()


def unique_object(pairs: list[tuple[str, object]]) -> dict:
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate JSON field: " + key)
        result[key] = value
    return result


def read_json(raw: bytes) -> dict:
    def nonfinite(value: str) -> None:
        raise ValueError("Nonfinite JSON value: " + value)
    result = json.loads(raw, object_pairs_hook=unique_object, parse_constant=nonfinite)
    require(type(result) is dict, "Expected one original JSON object")
    return result


def object_at(row: dict, name: str) -> dict:
    value = row.get(name)
    require(type(value) is dict, "Missing native observation object: " + name)
    return value


def identical_json(first: object, second: object) -> bool:
    return json.dumps(first, sort_keys=True, separators=(",", ":"), allow_nan=False) == json.dumps(second, sort_keys=True, separators=(",", ":"), allow_nan=False)


def integer(row: dict, name: str, minimum: int, maximum: int) -> int:
    value = row.get(name)
    require(type(value) is int and minimum <= value <= maximum, "Invalid native observation: " + name)
    return value


def number(row: dict, name: str, minimum: float, maximum: float) -> float:
    value = row.get(name)
    require(type(value) in (int, float) and minimum <= value <= maximum and math.isfinite(value),
            "Invalid finite native observation: " + name)
    return value


def exact_uuid(value: object) -> str:
    require(type(value) is str, "Missing original native UUID")
    try:
        parsed = uuid.UUID(value)
    except ValueError as error:
        raise ValueError("Malformed original native UUID") from error
    require(str(parsed) == value and parsed.int != 0, "Noncanonical original native UUID")
    return value


def fingerprint(value: object, name: str) -> str:
    require(type(value) is str and SHA256.fullmatch(value) is not None, "Invalid native fingerprint: " + name)
    return value


def vector(value: object) -> tuple[float, float, float]:
    require(type(value) is list and len(value) == 3, "Missing actual native position")
    for coordinate in value:
        require(type(coordinate) in (int, float) and -30_000_000 <= coordinate <= 30_000_000
                and math.isfinite(coordinate), "Invalid actual native position")
    return tuple(value)


def money_boundary(row: dict) -> int:
    integer(row, "tick", 0, 2**63 - 1)
    total = sum(integer(row, key, 0, 2**63 - 1) for key in
                ("cityGold", "hunterGold", "viewerGold", "guildGold", "transportHeld", "commerceHeld"))
    integer(row, "settledCountryZero", -(2**63), 2**63 - 1)
    require(0 < total < 2**63, "Invalid joined original monetary custody")
    return total


def wallet_map(value: object, name: str) -> dict:
    require(type(value) is dict and len(value) <= 20_000, "Missing bounded native wallet map: " + name)
    for actor, gold in value.items():
        exact_uuid(actor)
        require(type(gold) is int and 0 <= gold < 2**63, "Invalid original native wallet: " + name)
    return value


class NativeMoney:
    """One read-only native operation explains its exact Hunter/guild change."""
    def __init__(self, receipt: dict, baseline: int, build_cycle: int, started: int, ended: int,
                 worker: str, people: int, infra: str, roads: str, proof: str, growth: str):
        rows = receipt.get("native_cycles")
        require(type(rows) is list and len(rows) == 1 and type(rows[0]) is dict,
                "The two-work-day annex requires exactly one original native daily operation")
        require(receipt.get("native_cycle_observation_failure") == ""
                and "incomplete_native_cycle_before" not in receipt and "incomplete_native_cycle_after" not in receipt,
                "A missing or failed HEAD/RETURN boundary cannot explain money")
        row = rows[0]
        integer(row, "sequence", 1, 1); integer(row, "depth", 1, 1)
        integer(row, "result", -(2**31), 2**31 - 1)
        require(row.get("operation") == "HunterSocietySimulation.runCycle(MinecraftServer,boolean,boolean,SimulationMetrics)"
                and all(row.get(name) is True for name in ("first_flag", "second_flag", "metrics_null")),
                "Only the deepest unchanged normal native scheduler operation qualifies")
        before, after = object_at(row, "before"), object_at(row, "after")
        self.tick = integer(before, "tick", started + CYCLE_WAIT_LIMIT - 1, ended)
        integer(after, "tick", self.tick, self.tick)
        integer(before, "cycle", build_cycle, build_cycle); integer(after, "cycle", build_cycle + 1, build_cycle + 1)
        previous_simulation = integer(before, "last_simulation_tick", max(0, started - 1), started)
        require(self.tick - previous_simulation >= CYCLE_WAIT_LIMIT, "Original native day cadence was shortened")
        integer(after, "last_simulation_tick", self.tick, self.tick)
        require(all(before.get(name) is True for name in ("first_flag", "second_flag", "metrics_null")),
                "HEAD does not describe the same normal native scheduler arguments")
        before_money, after_money = object_at(before, "money"), object_at(after, "money")
        require(money_boundary(before_money) == baseline, "Unexplained money appeared before the native operation")
        final = money_boundary(after_money)
        for boundary, owners in ((before, before_money), (after, after_money)):
            integer(owners, "tick", self.tick, self.tick)
            for name, component in (("hunter_wallets", "hunterGold"), ("guild_treasuries", "guildGold"), ("player_wallets", "viewerGold")):
                accounts = wallet_map(boundary.get(name), name)
                require(sum(accounts.values()) == owners[component], "Native aggregate contradicts original owner wallets: " + name)
            require(len(boundary["player_wallets"]) == 3, "Native call lost an original fixture customer")
            wallet_map(boundary.get("buyer_accounts"), "adjusted Hunter payer accounts")
        for component in ("cityGold", "viewerGold", "transportHeld", "commerceHeld", "settledCountryZero"):
            require(before_money[component] == after_money[component], "Native operation crossed another monetary owner: " + component)
        require(before["player_wallets"] == after["player_wallets"], "Native cycle replaced or debited a fixture player")
        self.delta = final - baseline
        require(self.delta == after_money["hunterGold"] - before_money["hunterGold"]
                + after_money["guildGold"] - before_money["guildGold"], "Native delta is not its exact Hunter/guild change")
        for name in ("money_delta", "cumulative_money_delta"):
            integer(row, name, self.delta, self.delta)
        integer(receipt, "native_cycle_money_delta", self.delta, self.delta)
        buyers_before, buyers_after = before["buyer_accounts"], after["buyer_accounts"]
        deltas = {actor: buyers_after.get(actor, 0) - buyers_before.get(actor, 0)
                  for actor in buyers_before.keys() | buyers_after.keys()
                  if buyers_after.get(actor, 0) != buyers_before.get(actor, 0)}
        require(type(row.get("buyer_deltas")) is dict and row["buyer_deltas"].keys() == deltas.keys(),
                "Missing or invented individually witnessed native payer delta")
        for actor, change in deltas.items():
            require(type(row["buyer_deltas"][actor]) is int and row["buyer_deltas"][actor] == change,
                    "Adjusted original payer accounts do not explain a native change")
        city = object_at(before, "city"); construction = object_at(before, "construction")
        require(identical_json(city, object_at(after, "city")) and identical_json(construction, object_at(after, "construction")),
                "The native operation changed saved city or exact construction custody")
        require(city.get("infrastructure") == infra and construction.get("infrastructure") == infra
                and construction.get("roads") == roads and construction.get("growth") == growth
                and construction.get("facility") == "f/0/0/shop/1" and construction.get("project_present") is True,
                "Native custody boundary belongs to another city, road or annex")
        require(construction.get("body") == worker and construction.get("body_alive") is True,
                "The native operation replaced the original living engineer")
        vector(construction.get("body_position")); fingerprint(construction.get("native_cells_sha256"), "unchanged actual native cells")
        slots = construction.get("source_slots")
        require(type(slots) is list and len(slots) == 27 and all(type(slot) is str and 0 < len(slot) <= 4096 for slot in slots),
                "Missing complete original native source-slot custody")
        require(type(city.get("civilians")) is list and len(city["civilians"]) == people
                and all(type(person) is dict for person in city["civilians"]), "Native call lost original saved civilian identities")
        identities = [exact_uuid(person.get("id")) for person in city["civilians"]]
        require(len(set(identities)) == people and worker in identities, "Native city boundary substitutes or duplicates original people")
        capital = integer(city, "initialCapital", 1, 2**63 - 1)
        inflow = integer(city, "externalInflow", 0, 2**63 - 1); outflow = integer(city, "externalOutflow", 0, 2**63 - 1)
        require(capital + inflow - outflow == before_money["cityGold"], "Unchanged city save contradicts actual money custody")
        additions = city.get("additionalDevelopments")
        require(type(additions) is list and len(additions) == 1 and type(additions[0]) is dict, "Missing native original annex project")
        project = additions[0]
        require(project.get("facility") == "f/0/0/shop/1" and project.get("supplier") == "f/0/0/workshop/0"
                and project.get("anchor") == "f/0/0/workshop/0" and project.get("reservationFingerprint") == proof
                and project.get("worker") == worker and project.get("commissioned") is False,
                "Native operation changed active project authority")
        cursor = integer(project, "cursor", 1, EXPECTED_STEPS - 1)
        integer(project, "steps", EXPECTED_STEPS, EXPECTED_STEPS); integer(project, "escrow", EXPECTED_COMMITMENT - cursor, EXPECTED_COMMITMENT - cursor)
        integer(construction, "cursor", cursor, cursor); integer(construction, "escrow", project["escrow"], project["escrow"])
        require(construction.get("commissioned") is False, "Native cycle cannot commission the unfinished annex")
        cargo = integer(project, "cargoCount", 0, 64); carried = project.get("cargoItem")
        require(type(carried) is str and (carried == "") == (cargo == 0) and (cargo == 0 or carried in MATERIALS),
                "Native cycle changed the original held construction item")
        events = receipt.get("events")
        require(type(events) is list and all(type(event) is dict for event in events), "Missing construction events at native cut")
        items = [event.get("item") for event in events if event.get("type") == "placement"]
        require(len(items) == EXPECTED_STEPS and all(type(item) is str and item in MATERIALS for item in items), "Missing original blueprint at native cut")
        require(cargo == 0 or carried == items[cursor], "Native operation holds material for a different original step")
        consumed = Counter(items[:cursor])
        material_counts(construction.get("source_materials"), {item: count - consumed[item] - (cargo if carried == item else 0) for item, count in MATERIALS.items()})
        self.baseline, self.final, self.build_cycle = baseline, final, build_cycle

    def total_for(self, snapshot: dict) -> int:
        count = integer(snapshot, "observed_native_cycles", 0, 1)
        tick = integer(snapshot, "tick", 0, 2**63 - 1)
        require(tick >= self.tick if count else tick <= self.tick, "A monetary observation moved across its original native operation")
        integer(snapshot, "native_cycle", self.build_cycle + count, self.build_cycle + count)
        delta = self.delta if count else 0
        integer(snapshot, "native_cycle_delta", delta, delta)
        return self.baseline + delta

    def purchase_total(self, actual: int, tick: int) -> None:
        allowed = {self.baseline} if tick < self.tick else {self.final} if tick > self.tick else {self.baseline, self.final}
        require(actual in allowed, "A purchase invented money outside the exact observed native operation")


def economy(row: dict, total: int | NativeMoney, tick: int | None = None) -> dict:
    observed_tick = integer(row, "tick", 0, 2**63 - 1)
    require(tick is None or tick == observed_tick, "Economy belongs to a different native tick")
    owners = object_at(row, "owners")
    expected = total.total_for(row) if isinstance(total, NativeMoney) else total
    require(money_boundary(owners) == expected and owners["tick"] == observed_tick,
            "Joined native monetary custodians do not conserve the original total")
    integer(row, "whole_money", expected, expected)
    for key in ("public", "stock_value", "workshop_sales", "workshop_cost", "retail_sales", "retail_cost",
                "supplier_cash", "supplier_wages", "supplier_stock_value", "city_gold", "external_inflow",
                "external_outflow", "worker_gold"):
        integer(row, key, 0, 2**63 - 1)
    integer(row, "settled", owners["settledCountryZero"], owners["settledCountryZero"])
    require(row["city_gold"] == owners["cityGold"], "City money contradicts its original owner")
    return row


def material_counts(value: object, expected: dict[str, int]) -> None:
    require(type(value) is dict and value.keys() == expected.keys(), "Different or undeclared native source materials")
    for item, count in expected.items():
        require(count >= 0 and type(value[item]) is int and value[item] == count, "Native material custody differs for " + item)


def verify_events(events: object, opened_tick: int, ended_tick: int, money: int | NativeMoney) -> dict:
    """Reconcile native custody; the report cannot choose larger batches or skip a paid cell."""
    require(type(events) is list and len(events) == EXPECTED_PICKUPS + EXPECTED_STEPS,
            "All actual supplier pickups and individual paid placements are required")
    require(all(type(event) is dict and event.get("type") in ("pickup", "placement") for event in events),
            "Unexpected or malformed native custody event")
    placements = [event for event in events if event["type"] == "placement"]
    require(len(placements) == EXPECTED_STEPS, "Missing, duplicate or extra paid native placement")
    items = [event.get("item") for event in placements]
    require(all(type(item) is str and item in MATERIALS for item in items) and Counter(items) == Counter(MATERIALS),
            "Paid native materials differ from the exact WEST annex bill")
    floor = []
    for event in placements[:256]:
        cells = event.get("cells")
        require(type(cells) is list and len(cells) == 1 and type(cells[0]) is dict, "Missing paid original foundation cell")
        point = cells[0].get("position")
        require(type(point) is list and len(point) == 3 and all(type(value) is int for value in point), "Malformed original foundation position")
        floor.append(tuple(point))
    minimum_x, maximum_x = min(point[0] for point in floor), max(point[0] for point in floor)
    minimum_z, maximum_z = min(point[2] for point in floor), max(point[2] for point in floor)
    ground = floor[0][1]
    require(maximum_x - minimum_x == maximum_z - minimum_z == 15 and floor ==
            [(minimum_x + index % 16, ground, minimum_z + index // 16) for index in range(256)],
            "The full original16×16 foundation must be paid in native blueprint order")
    # Original Facility.entrance uses Java integer division of absolute
    # coordinates. A negative midpoint therefore puts this WEST kiosk one
    # cell farther along local Z; its original geometry must not be changed.
    negative_midpoint = minimum_z + maximum_z < 0
    expected_digest = NEGATIVE_Z_ITEMS_SHA256 if negative_midpoint else ORDERED_ITEMS_SHA256
    ordered_digest = digest("".join(item + "\n" for item in items).encode("utf-8"))
    require(ordered_digest == expected_digest, "Paid native materials changed their original blueprint order")
    # Each original item occupies full 64-sized slots followed by its remainder.
    # Production takes at most one real slot and one contiguous blueprint run.
    slots = {item: [min(64, count - offset) for offset in range(0, count, 64)]
             for item, count in MATERIALS.items()}
    require(sum(map(len, slots.values())) == 23, "Wrong declared finite source slots")
    cursor, cargo, carried, escrow = 0, 0, "", EXPECTED_COMMITMENT
    prior_tick, prior_paid, pickups = opened_tick, None, 0
    worker = exact_uuid(events[0].get("worker")); prior_walked = 0.0; observed_cycles = 0
    native_cells: set[tuple[int, int, int]] = set()
    for event in events:
        tick = integer(event, "tick", prior_tick, ended_tick)
        require(integer(event, "cursor_before", cursor, cursor) == cursor
                and integer(event, "cargo_before", cargo, cargo) == cargo
                and integer(event, "escrow_before", escrow, escrow) == escrow,
                "Native event does not continue its original cursor, cargo or escrow")
        require(type(event.get("commissioned")) is bool, "Missing native commissioning observation")
        economy(object_at(event, "money"), money, tick)
        if isinstance(money, NativeMoney):
            observed_cycles = integer(event["money"], "observed_native_cycles", observed_cycles, 1)
        require(event.get("worker") == worker, "A substitute worker cannot inherit original custody")
        previous_position = vector(event.get("previous_position")); position = vector(event.get("position"))
        require(math.dist(previous_position, position) <= 1.5 + 1e-9, "Native construction movement exceeds its original bound")
        prior_walked = number(event, "walked", prior_walked, 100_000)
        number(event, "largest_tick_step", 0, 1.5)
        item = event.get("item")
        require(cursor < EXPECTED_STEPS and type(item) is str and item == items[cursor],
                "Native event changed the next original construction material")
        if event["type"] == "pickup":
            require(cargo == 0 and not event["commissioned"] and slots[item],
                    "Pickup requires empty original cargo and remaining finite native stock")
            run = 1
            while cursor + run < EXPECTED_STEPS and items[cursor + run] == item and run < 64:
                run += 1
            amount = min(run, slots[item][0])
            integer(event, "cursor_after", cursor, cursor)
            integer(event, "cargo_after", amount, amount)
            integer(event, "escrow_after", escrow, escrow)
            require("paid_tick" not in event, "A supplier pickup cannot claim paid construction")
            slots[item][0] -= amount
            if slots[item][0] == 0:
                slots[item].pop(0)
            cargo, carried = amount, item
            pickups += 1
        else:
            require(cargo > 0 and carried == item, "A paid step lacks its actual original carried item")
            next_cursor = cursor + 1
            integer(event, "cursor_after", next_cursor, next_cursor)
            integer(event, "cargo_after", cargo - 1, cargo - 1)
            paid = integer(event, "paid_tick", max(opened_tick, tick - 1), tick)
            require(prior_paid is None or paid - prior_paid >= 20, "Paid construction shortened its native 20-tick cadence")
            if event["commissioned"]:
                require(next_cursor == EXPECTED_STEPS, "An incomplete annex cannot be commissioned")
                after = 0
            else:
                after = EXPECTED_COMMITMENT - next_cursor
            integer(event, "escrow_after", after, after)
            count = 2 if item == "minecraft:iron_door" else 1
            integer(event, "native_cell_count", count, count)
            cells = event.get("cells")
            require(type(cells) is list and len(cells) == count, "Missing actual native cells for the paid unit")
            positions = []
            for cell in cells:
                require(type(cell) is dict and type(cell.get("state")) is str
                        and re.fullmatch(r"Block\{" + re.escape(item) + r"\}(?:\[[^\r\n]*\])?", cell["state"]) is not None,
                        "Recorded installed block differs from its paid original item")
                point = cell.get("position")
                require(type(point) is list and len(point) == 3 and all(type(coordinate) is int for coordinate in point)
                        and minimum_x <= point[0] <= maximum_x and ground <= point[1] <= ground + 6
                        and minimum_z <= point[2] <= maximum_z and abs(point[0]) <= 30_000_000
                        and -64 <= point[1] < 320 and abs(point[2]) <= 30_000_000,
                        "Malformed actual native block coordinate")
                position = tuple(point)
                require(position not in native_cells, "One native cell was credited to more than one paid unit")
                native_cells.add(position); positions.append(position)
            if count == 2:
                require(positions[1] == (positions[0][0], positions[0][1] + 1, positions[0][2]),
                        "One native door item must restore its two original vertical halves")
            cursor, cargo, escrow, prior_paid = next_cursor, cargo - 1, after, paid
            if cargo == 0:
                carried = ""
        prior_tick = tick
        material_counts(event.get("source_materials"), {item: sum(remaining) for item, remaining in slots.items()})
    require(cursor == EXPECTED_STEPS and cargo == 0 and carried == "" and pickups == EXPECTED_PICKUPS
            and len(native_cells) == EXPECTED_CELLS and not any(slots.values()),
            "The complete finite bill must end in exact paid native cells with no remaining cargo or source stock")
    return {"paid_steps": cursor, "native_cells": len(native_cells), "actual_pickups": pickups, "worker": worker,
            "last_paid_tick": prior_paid, "last_event_tick": prior_tick,
            "ordered_items_sha256": ordered_digest, "kiosk_local_z": 11 if negative_midpoint else 10}


def verify_purchases(value: object, target: str, demand_tick: int, completed_tick: int, ended_tick: int, money: int | NativeMoney) -> dict:
    require(type(value) is list and len(value) == 11 and all(type(row) is dict for row in value),
            "All original demand, opening-use and capacity-hold purchases are required")
    market, restaurant = "f/0/0/supermarket/0", "f/0/0/restaurant/0"
    expected = [("baseline_sales", market, "minecraft:bread", 16),
                ("baseline_sales", restaurant, "minecraft:bread", 16)]
    for stage in ("new_growth_demand", "capacity_hold_demand"):
        if stage == "capacity_hold_demand": expected.append(("first_annex_use", target, "minecraft:bread", 1))
        for facility in (market, restaurant):
            expected.extend((stage, facility, item, 8) for item in ("minecraft:apple", "minecraft:baked_potato"))
    buyers = {}; stage_totals = Counter()
    for row, (stage, facility, item, quantity) in zip(value, expected):
        require((row.get("stage"), row.get("facility"), row.get("item")) == (stage, facility, item),
                "Paid demand changed its original customer, market or item")
        buyer = exact_uuid(row.get("buyer"))
        require(buyers.setdefault(facility, buyer) == buyer, "A replacement customer cannot invent later demand")
        price = {"minecraft:bread": 4, "minecraft:apple": 3, "minecraft:baked_potato": 5}[item]
        integer(row, "quantity", quantity, quantity); integer(row, "unit_price", price, price)
        integer(row, "price", price * quantity, price * quantity)
        integer(row, "tick", demand_tick if stage in ("baseline_sales", "new_growth_demand") else completed_tick,
                demand_tick if stage in ("baseline_sales", "new_growth_demand") else ended_tick)
        for stem, delta in (("wallet", -price * quantity), ("inventory", quantity), ("stock", -quantity),
                            ("cash", price * quantity), ("sales", price * quantity), ("city", price * quantity),
                            ("inflow", price * quantity), ("outflow", 0), ("whole", 0)):
            before = integer(row, stem + "_before", 0, 2**63 - 1)
            require(before + delta >= 0, "A native purchase spent money or stock that did not exist")
            integer(row, stem + "_after", before + delta, before + delta)
        require(row["whole_before"] > 0, "Missing original joined money at a native purchase")
        if stage not in ("baseline_sales", "new_growth_demand"):
            if isinstance(money, NativeMoney): money.purchase_total(row["whole_before"], row["tick"])
            else: require(row["whole_before"] == money, "A real use or later demand purchase changed original joined money")
        stage_totals[stage] += row["price"]
    require(len(set(buyers.values())) == 3 and dict(stage_totals) == {
        "baseline_sales": 128, "new_growth_demand": 128, "first_annex_use": 4, "capacity_hold_demand": 128},
        "Demand must come from the three original finite customer wallets")
    return {"purchases": len(value), "paid_sales": dict(stage_totals), "first_use": value[6]}


def verify_resident(row: dict, movements: object, target: str, supplier: str, reservation: str,
                    worker: str, people: int, completed_tick: int, ended_tick: int) -> dict:
    resident = exact_uuid(row.get("resident")); exact_uuid(row.get("ticket"))
    require(resident != worker and row.get("origin") == supplier and row.get("destination") == target
            and row.get("location") == target and row.get("remaining_trip") == "" and row.get("status") == "ARRIVED",
            "The original separate resident must actually arrive at the commissioned annex")
    started = integer(row, "start_tick", completed_tick, ended_tick)
    arrived = integer(row, "arrived_tick", started + 1, ended_tick)
    integer(row, "fare", 0, 0)
    wallet = integer(row, "initial_wallet", 0, 2**63 - 1); integer(row, "final_wallet", wallet, wallet)
    integer(row, "people_before", people, people); integer(row, "people_after", people, people)
    initial = vector(row.get("initial_position")); final = vector(row.get("position")); entrance = vector(row.get("entrance"))
    destination = (entrance[0] + .5, entrance[1], entrance[2] + .5)
    require(math.dist(final, destination) <= 4 + 1e-9, "A progress estimate cannot replace physical entrance arrival")
    refs = row.get("route_manifest")
    require(type(refs) is list and 4 <= len(refs) <= 512 and all(type(ref) is str for ref in refs)
            and len(set(refs)) == len(refs) and refs[0] == "growth/" + reservation,
            "The walking route lost its original saved annex proof")
    walk_refs = [ref for ref in refs if ref.startswith("walk/")]
    require(2 <= len(walk_refs) <= 192, "Missing bounded native pedestrian path")
    points = []
    for index, ref in enumerate(walk_refs):
        match = re.fullmatch(r"walk/" + str(index) + r"/(-?\d+)/(-?\d+)/(-?\d+)", ref)
        require(match is not None, "Broken native pedestrian step order")
        point = tuple(map(int, match.groups())); vector(list(point)); points.append(point)
        if index:
            before = points[-2]
            require(abs(point[0] - before[0]) + abs(point[2] - before[2]) == 1 and abs(point[1] - before[1]) <= 1,
                    "A pedestrian route cannot jump over unproven terrain")
    cells = sorted({f"cell/{point[0] // 256}/{point[2] // 256}" for point in points})
    require(refs == ["growth/" + reservation, *cells, *walk_refs] and tuple(points[-1]) == entrance
            and initial == (points[0][0] + .5, points[0][1], points[0][2] + .5),
            "Native route references do not match the original origin and destination")
    proof = digest((supplier + ">" + target + "\n" + "\n".join(refs)).encode())
    route = "road/growth-walk/" + str(uuid.UUID(bytes=hashlib.md5(proof.encode(), usedforsecurity=False).digest(), version=3))
    require(row.get("route") == route, "Walking ticket names a different original route")
    distance = sum(sum(abs(a - b) for a, b in zip(points[i - 1], point)) for i, point in enumerate(points) if i)
    duration = max(1, (distance + 3) // 4)
    integer(row, "duration", duration, duration); integer(row, "elapsed", duration, duration)
    require(type(movements) is list and len(movements) == arrived - started + 1,
            "Every observed native resident tick must be retained through arrival")
    previous = initial; walked = largest = 0.0
    for index, observation in enumerate(movements):
        require(type(observation) is dict, "Malformed native resident movement")
        integer(observation, "tick", started + index, started + index)
        require(vector(observation.get("previous_position")) == previous, "A resident position was replaced between native ticks")
        position = vector(observation.get("position")); moved = math.dist(previous, position)
        require(moved <= 1.5 + 1e-9 and math.isclose(number(observation, "distance", 0, 1.5), moved, abs_tol=1e-7),
                "Resident movement exceeds native collision bounds")
        walked += moved; largest = max(largest, moved)
        require(math.isclose(number(observation, "walked", 0, 100_000), walked, abs_tol=1e-6), "Resident walking distance was fabricated")
        last = index == len(movements) - 1
        require(observation.get("status") == "ARRIVED" if last else observation.get("status") in ("WAITING", "BOARDING", "TRAVELLING", "TRANSFER"),
                "Only the final physical resident observation can be an arrival")
        integer(observation, "elapsed", duration if last else 0, duration if last else duration - 1)
        previous = position
    require(previous == final and math.isclose(number(row, "walked", 0, 100_000), walked, abs_tol=1e-6)
            and math.isclose(number(row, "largest_tick_step", 0, 1.5), largest, abs_tol=1e-7)
            and walked >= math.dist(initial, destination) - 4.5 and walked > 0,
            "The final original resident receipt does not match actual native movement")
    return {"resident": resident, "native_ticks": len(movements), "walked": walked, "arrived_tick": arrived}


def verify_wages(receipt: dict, money: NativeMoney, worker: str, started: int, completed: int) -> dict:
    expected_cycles = [money.build_cycle, money.build_cycle + 1]
    completion = object_at(receipt, "completion")
    for owner, key in ((receipt, "paid_work_cycles"), (receipt, "placement_cycles"),
                       (completion, "worked_cycles"), (completion, "placement_cycles")):
        value = owner.get(key)
        require(type(value) is list and all(type(cycle) is int for cycle in value) and value == expected_cycles,
                "Both actual construction days must be observed and paid exactly once")
    rows = receipt.get("wage_receipts")
    require(type(rows) is list and len(rows) == 2 and all(type(row) is dict for row in rows),
            "Two original 45-gold work-day receipts are required")
    prior_tick, prior_ledger = started, None
    for index, row in enumerate(rows):
        cycle = expected_cycles[index]
        tick = integer(row, "tick", max(prior_tick, money.tick if index else started), completed)
        integer(row, "cycle", cycle, cycle); integer(row, "paid_cycle", cycle, cycle)
        integer(row, "previous_paid_cycle", expected_cycles[0] if index else -1, expected_cycles[0] if index else cycle - 1)
        require(row.get("worker") == worker, "A replacement civilian cannot receive the original engineering wage")
        integer(row, "amount", 45, 45)
        integer(row, "worker_before", 200 + index * 45, 200 + index * 45)
        integer(row, "worker_after", 245 + index * 45, 245 + index * 45)
        ledger = integer(row, "wages_before", 0, 2**63 - 46)
        require(prior_ledger is None or ledger == prior_ledger, "Original employer wage custody was replayed or skipped")
        prior_ledger = integer(row, "wages_after", ledger + 45, ledger + 45); prior_tick = tick
    integer(completion, "daily_wage", 45, 45); integer(completion, "wage", 90, 90)
    actual_cycles = sorted({event["money"]["native_cycle"] for event in receipt["events"] if event["type"] == "placement"})
    require(actual_cycles == expected_cycles, "Reported work days have no actual paid native placements")
    for event in receipt["events"]:
        days = sum(row["tick"] <= event["tick"] for row in rows)
        snapshot = event["money"]
        integer(snapshot, "supplier_wages", rows[0]["wages_before"] + days * 45, rows[0]["wages_before"] + days * 45)
        if not event["commissioned"]:
            integer(snapshot, "worker_gold", 200 + days * 45, 200 + days * 45)
    integer(completion["money"], "supplier_wages", rows[-1]["wages_after"], rows[-1]["wages_after"])
    return {"days": expected_cycles, "payments": 2, "daily_wage": 45, "total": 90}


def verify_receipt(row: dict) -> dict:
    require(type(row) is dict and row.get("passed") is True, "No completed native growth receipt")
    integer(row, "schema", 1, 1)
    require(row.get("selector") == "NativeSocietyGrowthJourneyGameTests.originalEngineerAutomaticallyReservesBuildsAndOpensAnAdditionalShopFromNewSales",
            "Receipt belongs to a different native scenario")
    target, supplier = "f/0/0/shop/1", "f/0/0/workshop/0"
    require(row.get("target") == target and row.get("supplier") == supplier and row.get("anchor") == supplier
            and row.get("target_facing") == "WEST", "The original fixed native annex/supplier contract changed")
    infra = fingerprint(row.get("infrastructure"), "frozen infrastructure")
    road = fingerprint(row.get("roads"), "frozen roads")
    for name, value in {"native_ticks_per_second": 20, "expected_steps": EXPECTED_STEPS,
                        "expected_cells": EXPECTED_CELLS, "expected_pickups": EXPECTED_PICKUPS,
                        "expected_commitment": EXPECTED_COMMITMENT, "native_cycle_wait_limit": CYCLE_WAIT_LIMIT,
                        "build_tick_limit": BUILD_TICK_LIMIT, "initial_native_worker_gold": 200,
                        "ordinary_daily_worker_wage": 45}.items():
        integer(row, name, value, value)
    material_counts(row.get("declared_native_materials"), MATERIALS)
    worker = exact_uuid(row.get("worker")); people = integer(row, "original_people", 2, 8192)
    demand_cycle = integer(row, "demand_cycle", 0, 2**63 - 2)
    build_cycle = integer(row, "build_cycle", demand_cycle + 1, demand_cycle + 1)
    integer(row, "final_cycle", build_cycle + 1, build_cycle + 1)
    baseline = object_at(row, "baseline_money"); final_money = object_at(row, "last_observed_money")
    baseline_total = money_boundary(baseline)
    started, ended = baseline["tick"], final_money["tick"]
    require(started < ended and ended - started < BUILD_TICK_LIMIT, "Original native construction/use deadline was extended")
    integer(row, "actual_build_ticks", ended - started, ended - started)

    prerequisite = object_at(row, "prerequisite")
    require(prerequisite.get("facility") == "f/0/0/shop/0" and prerequisite.get("authored_paid_checkpoint") is True
            and prerequisite.get("commissioned") is True, "The authored original-shop starting boundary must be explicit")
    prior_steps = integer(prerequisite, "steps", 1, 2048)
    integer(prerequisite, "cursor", prior_steps, prior_steps); integer(prerequisite, "escrow", 0, 0)
    integer(prerequisite, "observed_sales", 128, 128)
    prior_materials = object_at(prerequisite, "materials")
    require(all(type(item) is str and item in MATERIALS and type(count) is int and count > 0 for item, count in prior_materials.items())
            and sum(prior_materials.values()) == prior_steps, "Starting checkpoint lacks its separate finite paid bill")
    integer(prerequisite, "cells", prior_steps + prior_materials.get("minecraft:iron_door", 0), prior_steps + prior_materials.get("minecraft:iron_door", 0))
    prior_money = integer(prerequisite, "money_before", 1, 2**63 - 1)
    integer(prerequisite, "money_after", prior_money, prior_money)
    demand = object_at(row, "demand")
    for name, value in {"baseline_sales": 128, "required_watermark": 256, "actual_sales": 256, "incremental_paid_sales": 128}.items():
        integer(demand, name, value, value)
    demand_tick = integer(demand, "tick", max(0, started - CYCLE_WAIT_LIMIT), started - 1)
    integer(row, "actual_cycle_wait_ticks", started - demand_tick, started - demand_tick)

    reservation = object_at(row, "reservation"); opening = object_at(row, "opening")
    reserved_tick = integer(reservation, "tick", started, ended)
    opened_tick = integer(opening, "tick", reserved_tick + 1, ended)
    proof = fingerprint(reservation.get("fingerprint"), "annex reservation")
    growth = fingerprint(reservation.get("growth_fingerprint"), "appended manifest")
    for phase in (reservation, opening):
        require(phase.get("facility") == target and phase.get("supplier") == supplier and phase.get("anchor") == supplier,
                "Reservation or funding belongs to a different original site")
        integer(phase, "cursor", 0, 0); integer(phase, "cargo", 0, 0)
    require(reservation.get("road_fingerprint") == road and opening.get("reservation_fingerprint") == proof,
            "Funding lost its exact saved native reservation/road proof")
    money = NativeMoney(row, baseline_total, build_cycle, started, ended, worker, people, infra, road, proof, growth)
    require(money_boundary(final_money) == money.final, "Final whole money differs from the exact scoped native operation")
    integer(reservation, "count", 1, 1); integer(reservation, "installed_cells", 0, 0)
    require(all(reservation.get(name) is False for name in ("property", "business", "ready")),
            "An automatic empty reservation cannot contain an authored paid prefix or consumer")
    integer(opening, "observed_sales", 256, 256); integer(opening, "steps", EXPECTED_STEPS, EXPECTED_STEPS)
    integer(opening, "escrow", EXPECTED_COMMITMENT, EXPECTED_COMMITMENT)
    before = economy(object_at(opening, "before"), money); after = economy(object_at(opening, "after"), money, opened_tick)
    require(started <= before["tick"] < opened_tick and after["public"] - before["public"] ==
            after["stock_value"] - before["stock_value"] + after["settled"] - before["settled"]
            + after["workshop_cost"] - before["workshop_cost"] - EXPECTED_COMMITMENT,
            "The exact commitment was not taken from actual original public funds")

    completion = object_at(row, "completion")
    completed_tick = integer(completion, "tick", opened_tick + 1, ended)
    paid = verify_events(row.get("events"), opened_tick, completed_tick, money)
    require(paid["worker"] == worker, "Construction swapped its original civilian identity")
    for name, value in {"cursor": EXPECTED_STEPS, "cargo": 0, "escrow": 0, "pickups": EXPECTED_PICKUPS,
                        "company_capital_and_stock": 5000, "wage": 90, "people": people}.items():
        integer(completion, name, value, value)
    require(completion.get("worker") == worker and all(completion.get(name) is True for name in ("ready", "property", "business", "commissioned")),
            "A fully paid original blueprint must actually commission before use")
    material_counts(completion.get("source_materials"), {item: 0 for item in MATERIALS})
    gold = integer(completion, "worker_gold", 0, 2**63 - 1)
    fares = integer(completion, "paid_fares", 0, 2**63 - 1); refunds = integer(completion, "refunds", 0, 2**63 - 1)
    require(gold + fares - refunds == 290 and number(completion, "walked", 100, 100_000) > 100
            and math.dist(vector(completion.get("initial_position")), vector(completion.get("position"))) > 4,
            "Original wage or actual engineer walking was replaced by a checkpoint assignment")
    number(completion, "largest_tick_step", 0, 1.5)
    complete_economy = economy(object_at(completion, "money"), money, completed_tick)
    wages = verify_wages(row, money, worker, started, completed_tick)
    snapshots = [after, *(event["money"] for event in row["events"]), complete_economy]
    for snapshot in snapshots:
        require(snapshot["public"] - after["public"] == snapshot["stock_value"] - after["stock_value"]
                + snapshot["workshop_cost"] - after["workshop_cost"] + snapshot["retail_cost"] - after["retail_cost"]
                + snapshot["settled"] - after["settled"], "A later event changed treasury commitment or paid costs")
        require(snapshot["city_gold"] - before["city_gold"] == snapshot["external_inflow"] - before["external_inflow"]
                - snapshot["external_outflow"] + before["external_outflow"], "Original city external-account conservation failed")
    for event in row["events"]:
        snapshot = event["money"]
        require(snapshot["supplier_cash"] + snapshot["supplier_wages"] + snapshot["supplier_stock_value"]
                - before["supplier_cash"] - before["supplier_wages"] - before["supplier_stock_value"] == event["cursor_after"]
                + snapshot["workshop_sales"] - before["workshop_sales"] - snapshot["workshop_cost"] + before["workshop_cost"],
                "Original supplier did not receive exactly one labor coin per real paid step")

    purchases = verify_purchases(row.get("purchases"), target, demand_tick, completed_tick, ended, money)
    require(identical_json(object_at(row, "first_use"), purchases["first_use"]), "The reported opening sale is not its original native transaction")
    resident = verify_resident(object_at(row, "resident"), row.get("resident_movement"), target, supplier, proof,
                               worker, people, completed_tick, ended)
    hold = object_at(row, "capacity_hold")
    integer(hold, "tick", ended, ended)
    first_use_tick = purchases["first_use"]["tick"]
    integer(hold, "held_ticks", ended - first_use_tick, ended - first_use_tick)
    require(ended - first_use_tick >= 100, "Capacity was not held across actual later native scheduler passes")
    for name, value in {"sales_before": 256, "sales_after": 384, "incremental_paid_sales": 128,
                        "required_watermark": 384, "reservations_before": 1, "reservations_after": 1,
                        "power_capacity": 6, "power_allocated": 6, "next_power_demand": 1, "water_capacity": 6}.items():
        integer(hold, name, value, value)
    integer(hold, "water_allocated", 0, 6)
    require(hold.get("land_admissible") is True and all(hold.get(name) is False for name in ("spare_utilities", "next_project", "next_property"))
            and hold.get("growth_fingerprint_before") == growth == hold.get("growth_fingerprint_after"),
            "Later actual paid demand bypassed the original six-unit physical utility bound")

    checkpoint = object_at(row, "city_checkpoint_before_cleanup")
    require("city_checkpoint_error" not in row and checkpoint.get("infrastructure") == infra,
            "No strict final original city checkpoint was preserved")
    additions = checkpoint.get("additionalDevelopments")
    require(type(additions) is list and len(additions) == 1 and type(additions[0]) is dict, "Missing exact single saved annex project")
    saved = additions[0]
    require(saved.get("facility") == target and saved.get("supplier") == supplier and saved.get("anchor") == supplier
            and saved.get("reservationFingerprint") == proof and saved.get("commissioned") is True
            and saved.get("worker") is None and saved.get("cargoItem") == "", "Saved annex changed its original proof, custody or commissioning")
    for name, value in {"steps": EXPECTED_STEPS, "cursor": EXPECTED_STEPS, "escrow": 0, "cargoCount": 0, "observedSales": 256}.items():
        integer(saved, name, value, value)
    require(type(checkpoint.get("civilians")) is list and len(checkpoint["civilians"]) == people,
            "Final native save minted or lost original residents")
    return {"schema": 1, "status": "passed", "scope": SCOPE, "selector": SELECTOR, "target": target,
            "worker": worker, "native_cycle_wait_ticks": started - demand_tick, "build_and_use_ticks": ended - started,
            "initial_money": baseline_total, "final_money": money.final, "native_cycle_money_delta": money.delta,
            "native_cycles": 1, "wages": wages, "construction": paid, "purchases": purchases["paid_sales"], "resident": resident,
            "capacity": {"power": 6, "allocated": 6, "reservations": 1}}


def verify_xml(raw: bytes) -> dict:
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unsupported XML declaration")
    root = ET.fromstring(raw)
    require(root.tag in ("testsuite", "testsuites"), "Expected original native test XML")
    cases = list(root.iter("testcase"))
    require(len(cases) == 1, "Exactly one selected full-growth native case must execute")
    for suite in [root, *list(root.iter("testsuite"))]:
        for name in ("failures", "errors", "skipped", "disabled"):
            require(suite.get(name, "0") == "0", "Nonpassing native suite: " + name)
        if "tests" in suite.attrib:
            require(suite.get("tests") == str(len(list(suite.iter("testcase")))), "Incorrect native suite count")
    case = cases[0]
    require(case.get("name", "").casefold().removeprefix("huntersgates:") == SELECTOR,
            "A different native case cannot qualify the growth journey")
    require(case.get("classname") == "huntersgates:empty", "Wrong original native fixture template")
    require(not any(list(root.iter(tag)) for tag in ("failure", "error", "skipped", "disabled")),
            "The selected native case failed, errored, skipped or was disabled")
    require(case.get("status", "run").casefold() in ("run", "passed")
            and case.get("result", "completed").casefold() in ("completed", "passed"),
            "Native testcase was not executed")
    return {"cases": 1, "selector": SELECTOR, "xml_sha256": digest(raw)}


def verify_source(repository: Path, manifest_path: Path) -> dict:
    raw = bounded(manifest_path)
    before = read_json(raw)
    integer(before, "schema", 1, 1)
    require(type(before.get("worktree_clean")) is bool and type(before.get("commit")) is str
            and re.fullmatch(r"[0-9a-f]{40}", before["commit"]) is not None,
            "Malformed frozen source qualification")
    inputs = object_at(before, "sha256")
    for path in (
        "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyGrowthJourneyGameTests.java",
        "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyDevelopmentJourneyGameTests.java",
        "addon/src/gameTest/java/com/huntersandgates/test/NativeGrowthCycleObservation.java",
        "addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeGrowthCycleObservationMixin.java",
        "addon/src/gameTest/resources/huntersgates.game_test.growth_cycle.mixins.json",
        "addon/src/gameTest/resources/META-INF/neoforge.mods.toml",
        "addon/src/main/java/com/huntersandgates/citylife/CityDevelopment.java",
        "addon/src/main/java/com/huntersandgates/citylife/CityGrowthDevelopment.java",
        "addon/src/main/java/com/huntersandgates/city/infrastructure/DevelopmentBlueprint.java",
        "tools/verify_growth_journey.py", "tests/test_growth_journey_evidence.py",
    ):
        fingerprint(inputs.get(path), path)
    after = source_manifest(repository, before["commit"] if before["worktree_clean"] else None)
    require(before == after, "Source changed between frozen preparation and growth evidence verification")
    return {"commit": before["commit"], "tree": before["tree"], "worktree_clean": before["worktree_clean"],
            "source_mode": "exact_committed" if before["worktree_clean"] else "exact_prepublication_input_hashes",
            "input_files": len(inputs), "manifest_sha256": digest(raw)}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--xml", type=Path)
    parser.add_argument("--receipt", type=Path)
    parser.add_argument("--manifest", type=Path)
    parser.add_argument("--repository", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--output", type=Path)
    parser.add_argument("--filter", action="store_true", help="Print the one exact native selector")
    args = parser.parse_args()
    if args.filter:
        print(r"^(?:huntersgates:)?" + SELECTOR + "$")
        return
    if not all((args.xml, args.receipt, args.manifest)):
        parser.error("--xml, --receipt and --manifest are required for native qualification")
    try:
        native_xml = verify_xml(bounded(args.xml))
        raw = bounded(args.receipt)
        result = verify_receipt(read_json(raw))
        result.update(native_xml)
        result["receipt_sha256"] = digest(raw)
        result["source"] = verify_source(args.repository, args.manifest)
        if args.output:
            require(args.output.resolve() not in {args.xml.resolve(), args.receipt.resolve(), args.manifest.resolve()},
                    "Verification output cannot replace original execution or source evidence")
            args.output.parent.mkdir(parents=True, exist_ok=True)
            args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
        print(json.dumps({key: result[key] for key in ("status", "selector", "construction", "build_and_use_ticks", "source")}))
    except (ValueError, OSError, KeyError, ET.ParseError, subprocess.CalledProcessError) as error:
        raise SystemExit(str(error)) from error


if __name__ == "__main__":
    main()
