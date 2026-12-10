"""Synthetic reader controls; none of these fixtures are native execution evidence."""
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
import uuid
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_growth_journey as reader


# Fixed WEST blueprint order, independently read from the native templates.
# The coordinates below are deliberately synthetic and never execution proof.
ITEM_RUNS = """
o34 l12 o4 l12 o4 l12 o4 l12 o4 l12 o4 l12 o4 l12 o4 l12 o4 l12 o4 l12 o4 l12 o4 l12 o34
e2 q17 p5 q1 g1 q1 g1 q1 g1 a1 q2 h1 n1 b1 q1 h1 q1 e1 q2 k1 c1 b1 q2 a1 f1 q13
e4 i3 q1 i6 q1 i5 q1 i3 q1 i6 q1 i7 q1 i5 e4 i3 q1 i6 q1 i5 q1 i3 q1 i2 j1 i4 q1 i7 q1 i5
e2 m44 d13 l10 d2 l10 d2 l10 d2 l10 d2 l10 d2 l10 d2 l10 d2 l10 d2 l10 d2 l10 d13
j2 q15 j2 q16 j2 q13 j2
"""
WORKER = "431cb848-0f1e-42aa-832f-e895ff1ab1df"


def money_snapshot(tick: int, cursor: int, *, funded: bool = True, wages: int = 45, native_cycles: int = 0) -> dict:
    owners = dict(tick=tick, cityGold=8_000_000, hunterGold=1_997_256 + native_cycles * 100, viewerGold=2744,
                  guildGold=0, transportHeld=0, commerceHeld=0, settledCountryZero=0)
    return dict(tick=tick, public=1_000_000 - (5651 if funded else 0), stock_value=0, settled=0,
                workshop_sales=0, workshop_cost=0, retail_sales=0, retail_cost=0,
                supplier_cash=1000 + cursor - wages, supplier_wages=wages, supplier_stock_value=0,
                city_gold=8_000_000, external_inflow=0, external_outflow=0,
                worker_gold=200 + wages, whole_money=10_000_000 + native_cycles * 100, owners=owners,
                native_cycle_delta=native_cycles * 100, observed_native_cycles=native_cycles, native_cycle=1 + native_cycles)


def annotate_event(event: dict, slots: dict) -> dict:
    cursor = event["cursor_after"]
    event.update(worker=WORKER, money=money_snapshot(event["tick"], cursor),
                 source_materials={item: sum(remaining) for item, remaining in slots.items()},
                 position=[.5 + cursor / 100, 73., .5], previous_position=[.5 + cursor / 100, 73., .5],
                 walked=cursor / 4, largest_tick_step=.2)
    return event


def event_receipt(step_ticks: int = 20, negative_z: bool = False) -> list[dict]:
    codes = dict(zip("abcdefghijklmnopq", sorted(reader.MATERIALS)))
    runs = ITEM_RUNS
    if negative_z:
        runs = runs.replace("n1 b1 q1 h1 q1 e1 q2 k1", "n1 b1 q2 e1 q1 h1 q1 k1").replace("i3 q1 i2 j1 i4 q1", "i3 q1 i4 j1 i2 q1")
    items = [codes[run[0]] for run in runs.split() for _ in range(int(run[1:]))]
    slots = {item: [min(64, count - offset) for offset in range(0, count, 64)]
             for item, count in reader.MATERIALS.items()}
    events = []; cursor = 0; tick = 100; escrow = reader.EXPECTED_COMMITMENT
    while cursor < len(items):
        item = items[cursor]; run = 1
        while cursor + run < len(items) and items[cursor + run] == item and run < 64: run += 1
        amount = min(run, slots[item][0]); slots[item][0] -= amount
        if not slots[item][0]: slots[item].pop(0)
        tick += 1
        events.append(annotate_event(dict(type="pickup", tick=tick, cursor_before=cursor, cursor_after=cursor,
                           item=item, cargo_before=0, cargo_after=amount, escrow_before=escrow,
                           escrow_after=escrow, commissioned=False), slots))
        for cargo in range(amount, 0, -1):
            tick += step_ticks; next_cursor = cursor + 1
            after = 0 if next_cursor == reader.EXPECTED_STEPS else reader.EXPECTED_COMMITMENT - next_cursor
            point = [cursor % 16, 72 + cursor // 256 * 3, cursor // 16 % 16 - (16 if negative_z else 0)]
            points = [point] + ([[point[0], point[1] + 1, point[2]]] if item == "minecraft:iron_door" else [])
            cells = [dict(position=p, state="Block{" + item + "}") for p in points]
            events.append(annotate_event(dict(type="placement", tick=tick, paid_tick=tick, cursor_before=cursor,
                               cursor_after=next_cursor, item=item, cargo_before=cargo, cargo_after=cargo - 1,
                               escrow_before=escrow, escrow_after=after, commissioned=after == 0,
                               native_cell_count=len(cells), cells=cells), slots))
            cursor = next_cursor; escrow = after
    return events


def complete_receipt() -> dict:
    events = event_receipt(40); completed = events[-1]["tick"] + 1; used = completed + 1; ended = used + 200
    native_tick = 24_090
    for event in events:
        if event["tick"] >= native_tick:
            event["money"] = money_snapshot(event["tick"], event["cursor_after"], wages=90, native_cycles=1)
    target, supplier = "f/0/0/shop/1", "f/0/0/workshop/0"
    resident_id = "934d3235-ebee-4c43-bead-c4ec135df2ca"; proof = "d" * 64; growth = "e" * 64
    phases = [("baseline_sales", "f/0/0/supermarket/0", "minecraft:bread", 16),
              ("baseline_sales", "f/0/0/restaurant/0", "minecraft:bread", 16)]
    for stage in ("new_growth_demand", "capacity_hold_demand"):
        if stage == "capacity_hold_demand": phases.append(("first_annex_use", target, "minecraft:bread", 1))
        for facility in ("f/0/0/supermarket/0", "f/0/0/restaurant/0"):
            phases += [(stage, facility, item, 8) for item in ("minecraft:apple", "minecraft:baked_potato")]
    buyers = {facility: str(uuid.UUID(int=index + 1)) for index, facility in enumerate(("f/0/0/supermarket/0", "f/0/0/restaurant/0", target))}
    wallets = dict.fromkeys(buyers.values(), 1000); stocks = {}; inventories = {}; cash = dict.fromkeys(buyers, 1000); sales = dict.fromkeys(buyers, 0)
    purchases = []; city = 8_000_000 - 256; inflow = 0
    for stage, facility, item, quantity in phases:
        price = {"minecraft:bread": 4, "minecraft:apple": 3, "minecraft:baked_potato": 5}[item] * quantity
        buyer = buyers[facility]; key = facility, item; owned = buyer, item
        stock = stocks.get(key, 32); inventory = inventories.get(owned, 0); tick = 0 if stage in ("baseline_sales", "new_growth_demand") else used
        purchases.append(dict(stage=stage, tick=tick, buyer=buyer, facility=facility, item=item,
            quantity=quantity, unit_price=price // quantity, price=price,
            wallet_before=wallets[buyer], wallet_after=wallets[buyer] - price,
            inventory_before=inventory, inventory_after=inventory + quantity, stock_before=stock, stock_after=stock - quantity,
            cash_before=cash[facility], cash_after=cash[facility] + price, sales_before=sales[facility], sales_after=sales[facility] + price,
            city_before=city, city_after=city + price, inflow_before=inflow, inflow_after=inflow + price,
            outflow_before=0, outflow_after=0, whole_before=10_000_000 + (100 if tick else 0), whole_after=10_000_000 + (100 if tick else 0)))
        wallets[buyer] -= price; stocks[key] = stock - quantity; inventories[owned] = inventory + quantity
        cash[facility] += price; sales[facility] += price; city += price; inflow += price
    points = [[x, 73, 7] for x in range(-10, 1)]
    refs = ["growth/" + proof, "cell/-1/0", "cell/0/0", *[f"walk/{i}/{p[0]}/{p[1]}/{p[2]}" for i, p in enumerate(points)]]
    route_proof = hashlib.sha256((supplier + ">" + target + "\n" + "\n".join(refs)).encode()).hexdigest()
    route = "road/growth-walk/" + str(uuid.UUID(bytes=hashlib.md5(route_proof.encode(), usedforsecurity=False).digest(), version=3))
    positions = [[p[0] + .5, p[1], p[2] + .5] for p in points]
    movements = [dict(tick=used + i, position=p, previous_position=positions[max(0, i - 1)], distance=0 if i == 0 else 1,
                      walked=i, status="ARRIVED" if i == 10 else "TRAVELLING", elapsed=3 if i == 10 else min(i // 4, 2))
                 for i, p in enumerate(positions)]
    resident = dict(resident=resident_id, ticket="68045f57-9f60-4d69-ac89-e001bfc72a4f", route=route, route_manifest=refs,
                    origin=supplier, destination=target, start_tick=used, arrived_tick=used + 10, initial_position=positions[0],
                    position=positions[-1], entrance=points[-1], initial_wallet=100, final_wallet=100, fare=0,
                    people_before=2, people_after=2, status="ARRIVED", location=target, remaining_trip="", walked=10,
                    largest_tick_step=1, elapsed=3, duration=3)
    prior_bill = dict(reader.MATERIALS); prior_bill["minecraft:smooth_quartz"] -= 144
    prior_bill["minecraft:barrel"] -= 1; prior_bill["minecraft:lectern"] -= 1; del prior_bill["minecraft:smooth_stone"]
    baseline = money_snapshot(90, 0)["owners"]; final_money = money_snapshot(ended, 651, wages=90, native_cycles=1)["owners"]
    final_money["cityGold"] += 132; final_money["viewerGold"] -= 132
    cut = next(event for event in reversed(events) if event["tick"] < native_tick)
    project = dict(facility=target, supplier=supplier, anchor=supplier, reservationFingerprint=proof,
                   worker=WORKER, commissioned=False, cargoItem=cut["item"] if cut["cargo_after"] else "",
                   cargoCount=cut["cargo_after"], cursor=cut["cursor_after"], escrow=cut["escrow_after"], steps=651,
                   observedSales=256, openedCycle=1, cargoReturn=False, repairIndex=-1)
    city_cut = dict(infrastructure="a" * 64, initialCapital=8_000_000, externalInflow=0, externalOutflow=0,
                    civilians=[dict(id=WORKER, gold=245), dict(id=resident_id, gold=100)], additionalDevelopments=[project])
    construction = dict(facility=target, project_present=True, cursor=project["cursor"], escrow=project["escrow"], commissioned=False,
                        source_materials=deepcopy(cut["source_materials"]), source_slots=["{}"] * 27,
                        infrastructure="a" * 64, growth=growth, roads="b" * 64, body=WORKER,
                        body_position=deepcopy(cut["position"]), body_alive=True, native_cells_sha256="f" * 64)
    hunter = "06024835-1de6-42f5-99ef-c936ea3ff23e"
    native_before = dict(tick=native_tick, cycle=1, last_simulation_tick=90, money=money_snapshot(native_tick, project["cursor"])["owners"],
                         hunter_wallets={hunter: 1_997_256}, guild_treasuries={},
                         player_wallets={buyers["f/0/0/supermarket/0"]: 872, buyers["f/0/0/restaurant/0"]: 872, buyers[target]: 1000},
                         buyer_accounts={hunter: 1_997_256}, city=city_cut, construction=construction,
                         first_flag=True, second_flag=True, metrics_null=True)
    native_after = deepcopy(native_before)
    native_after.update(cycle=2, last_simulation_tick=native_tick,
                        money=money_snapshot(native_tick, project["cursor"], native_cycles=1)["owners"],
                        hunter_wallets={hunter: 1_997_356}, buyer_accounts={hunter: 1_997_356})
    for key in ("first_flag", "second_flag", "metrics_null"): del native_after[key]
    native_operation = dict(sequence=1, depth=1,
        operation="HunterSocietySimulation.runCycle(MinecraftServer,boolean,boolean,SimulationMetrics)",
        first_flag=True, second_flag=True, metrics_null=True, result=1, before=native_before, after=native_after,
        money_delta=100, cumulative_money_delta=100, buyer_deltas={hunter: 100})
    return dict(schema=1, passed=True,
        selector="NativeSocietyGrowthJourneyGameTests.originalEngineerAutomaticallyReservesBuildsAndOpensAnAdditionalShopFromNewSales",
        infrastructure="a" * 64, roads="b" * 64, target=target, supplier=supplier, anchor=supplier, target_facing="WEST",
        native_ticks_per_second=20, expected_steps=651, expected_cells=654, expected_pickups=117, expected_commitment=5651,
        declared_native_materials=dict(reader.MATERIALS), native_cycle_wait_limit=24000, build_tick_limit=39755,
        actual_cycle_wait_ticks=90, actual_build_ticks=ended - 90, demand_cycle=0, build_cycle=1, final_cycle=2,
        worker=WORKER, initial_native_worker_gold=200, ordinary_daily_worker_wage=45, original_people=2,
        baseline_money=baseline, last_observed_money=final_money,
        native_cycles=[native_operation], native_cycle_money_delta=100, native_cycle_observation_failure="",
        paid_work_cycles=[1, 2], placement_cycles=[1, 2],
        wage_receipts=[dict(tick=100, cycle=1, worker=WORKER, worker_before=200, worker_after=245,
                            wages_before=0, wages_after=45, previous_paid_cycle=-1, paid_cycle=1, amount=45),
                       dict(tick=native_tick, cycle=2, worker=WORKER, worker_before=245, worker_after=290,
                            wages_before=45, wages_after=90, previous_paid_cycle=1, paid_cycle=2, amount=45)],
        prerequisite=dict(facility="f/0/0/shop/0", authored_paid_checkpoint=True, steps=393, cells=396, materials=prior_bill,
                          observed_sales=128, cursor=393, escrow=0, commissioned=True, money_before=8_000_000, money_after=8_000_000),
        demand=dict(baseline_sales=128, required_watermark=256, actual_sales=256, incremental_paid_sales=128, tick=0),
        reservation=dict(tick=99, facility=target, supplier=supplier, anchor=supplier, fingerprint=proof,
                         road_fingerprint="b" * 64, growth_fingerprint=growth, count=1, cursor=0, cargo=0,
                         installed_cells=0, property=False, business=False, ready=False),
        opening=dict(tick=100, facility=target, supplier=supplier, anchor=supplier, reservation_fingerprint=proof,
                     observed_sales=256, steps=651, cursor=0, cargo=0, escrow=5651,
                     before=money_snapshot(99, 0, funded=False, wages=0), after=money_snapshot(100, 0)),
        completion=dict(tick=completed, cursor=651, cargo=0, escrow=0, pickups=117,
                        source_materials=dict.fromkeys(reader.MATERIALS, 0), ready=True, property=True, business=True,
                        commissioned=True, company_capital_and_stock=5000, worker=WORKER, worker_gold=290,
                        paid_fares=0, refunds=0, wage=90, daily_wage=45, worked_cycles=[1, 2], placement_cycles=[1, 2],
                        walked=162.75, largest_tick_step=.2, initial_position=[.5, 73., .5], position=[7.01, 73., .5],
                        people=2, money=money_snapshot(completed, 651, wages=90, native_cycles=1)),
        purchases=purchases, first_use=deepcopy(purchases[6]), events=events, resident=resident, resident_movement=movements,
        capacity_hold=dict(tick=ended, held_ticks=200, sales_before=256, sales_after=384, incremental_paid_sales=128,
                           required_watermark=384, reservations_before=1, reservations_after=1,
                           growth_fingerprint_before=growth, growth_fingerprint_after=growth,
                           power_capacity=6, power_allocated=6, next_power_demand=1, water_capacity=6, water_allocated=5,
                           land_admissible=True, spare_utilities=False, next_project=False, next_property=False),
        city_checkpoint_before_cleanup=dict(infrastructure="a" * 64,
            additionalDevelopments=[dict(facility=target, supplier=supplier, anchor=supplier, reservationFingerprint=proof,
                commissioned=True, cargoItem="", steps=651, cursor=651, escrow=0, cargoCount=0, observedSales=256)],
            civilians=[dict(id=WORKER), dict(id=resident_id)]))


def xml(case: str | None = None) -> bytes:
    case = case or f'<testcase classname="huntersgates:empty" name="{reader.SELECTOR}" time="1"/>'
    return f'<testsuite tests="1" failures="0" errors="0" skipped="0">{case}</testsuite>'.encode()


def manifest() -> dict:
    paths = (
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
    )
    return {"schema": 1, "commit": "a" * 40, "tree": "b" * 40, "worktree_clean": False,
            "tracked_changes": [" M fixture"], "untracked_inputs": [],
            "sha256": {path: "c" * 64 for path in paths}}


class EvidenceReaderTests(unittest.TestCase):
    def test_complete_synthetic_two_day_receipt_retains_only_component_scope(self):
        result = reader.verify_receipt(complete_receipt())
        self.assertEqual(result["construction"]["paid_steps"], 651)
        self.assertEqual(result["native_cycles"], 1)
        self.assertEqual(result["native_cycle_money_delta"], 100)
        self.assertEqual(result["wages"]["total"], 90)
        self.assertEqual(reader.BUILD_TICK_LIMIT, 39755)
        self.assertIn("restart or complete-district", result["scope"])

    def test_native_cycle_requires_exact_operation_and_complete_scoped_pair(self):
        for key, value in (("operation", "runCycle(wrapper)"), ("depth", 2), ("sequence", 2),
                           ("first_flag", False), ("second_flag", False), ("metrics_null", False),
                           ("money_delta", 101), ("cumulative_money_delta", 101)):
            with self.subTest(key=key):
                row = complete_receipt(); row["native_cycles"][0][key] = value
                with self.assertRaises(ValueError): reader.verify_receipt(row)
        for key, value in (("native_cycles", []), ("native_cycle_observation_failure", "RETURN: failed"),
                           ("incomplete_native_cycle_before", {}), ("native_cycle_money_delta", 101)):
            with self.subTest(key=key):
                row = complete_receipt(); row[key] = value
                with self.assertRaises(ValueError): reader.verify_receipt(row)

    def test_native_cycle_cannot_change_city_source_cells_body_or_clock(self):
        paths = (("after", "city", "externalInflow"), ("after", "construction", "cursor"),
                 ("after", "construction", "native_cells_sha256"), ("after", "construction", "body"),
                 ("after", "last_simulation_tick"), ("after", "cycle"), ("before", "last_simulation_tick"))
        for path in paths:
            with self.subTest(path=path):
                row = complete_receipt(); target = row["native_cycles"][0]
                for key in path[:-1]: target = target[key]
                old = target[path[-1]]; target[path[-1]] = old + 1 if type(old) is int else "changed"
                with self.assertRaises(ValueError): reader.verify_receipt(row)
        row = complete_receipt(); native = row["native_cycles"][0]
        native["before"]["city"] = {}; native["after"]["city"] = {}
        with self.assertRaises(ValueError): reader.verify_receipt(row)
        row = complete_receipt(); row["native_cycles"][0]["after"]["construction"]["source_slots"][0] = '{id:"minecraft:diamond",count:64}'
        with self.assertRaises(ValueError): reader.verify_receipt(row)

    def test_native_cycle_wallet_and_adjusted_payer_deltas_are_recomputed(self):
        for key in ("hunter_wallets", "guild_treasuries", "player_wallets", "buyer_accounts"):
            with self.subTest(key=key):
                row = complete_receipt(); accounts = row["native_cycles"][0]["after"][key]
                actor = next(iter(accounts), "399009d6-4189-4219-9b84-ddb836de82b8")
                accounts[actor] = accounts.get(actor, 0) + 1
                with self.assertRaises(ValueError): reader.verify_receipt(row)
        row = complete_receipt(); row["native_cycles"][0]["buyer_deltas"] = {}
        with self.assertRaises(ValueError): reader.verify_receipt(row)

    def test_per_tick_residuals_and_false_native_operation_ordinals_are_rejected(self):
        row = complete_receipt(); snapshot = row["events"][10]["money"]
        snapshot["whole_money"] += 1; snapshot["owners"]["hunterGold"] += 1
        with self.assertRaises(ValueError): reader.verify_receipt(row)
        for value in (1, True):
            row = complete_receipt(); row["events"][0]["money"]["observed_native_cycles"] = value
            with self.assertRaises(ValueError): reader.verify_receipt(row)
        row = complete_receipt(); row["events"][-1]["money"]["observed_native_cycles"] = 0
        with self.assertRaises(ValueError): reader.verify_receipt(row)

    def test_two_original_wages_cannot_be_replayed_or_inferred_from_a_residual(self):
        for index, key, value in ((0, "amount", 90), (1, "paid_cycle", 1), (1, "worker_after", 291),
                                  (1, "wages_before", 0), (1, "tick", 100), (1, "worker", str(uuid.UUID(int=42)))):
            with self.subTest(key=key):
                row = complete_receipt(); row["wage_receipts"][index][key] = value
                with self.assertRaises(ValueError): reader.verify_receipt(row)
        row = complete_receipt(); row["wage_receipts"].pop()
        with self.assertRaises(ValueError): reader.verify_receipt(row)

    def test_native_deadline_clock_zero_prefix_and_capacity_are_fixed(self):
        changes = (("build_tick_limit", 39756), ("native_ticks_per_second", 100),
                   ("native_cycle_wait_limit", 24001), ("final_cycle", 1))
        for key, value in changes:
            row = complete_receipt(); row[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): reader.verify_receipt(row)
        for phase, key, value in (("reservation", "installed_cells", 1), ("opening", "cursor", 1),
                                  ("opening", "cargo", 34), ("demand", "incremental_paid_sales", 0),
                                  ("capacity_hold", "power_capacity", 7), ("capacity_hold", "reservations_after", 2),
                                  ("capacity_hold", "next_project", True), ("capacity_hold", "land_admissible", False)):
            row = complete_receipt(); row[phase][key] = value
            with self.subTest(phase=phase, key=key), self.assertRaises(ValueError): reader.verify_receipt(row)

    def test_funding_and_labor_cannot_be_replaced_by_balanced_but_wrong_custody(self):
        row = complete_receipt(); row["opening"]["after"]["public"] += 1
        with self.assertRaises(ValueError): reader.verify_receipt(row)
        row = complete_receipt(); row["events"][10]["money"]["supplier_cash"] += 1
        with self.assertRaises(ValueError): reader.verify_receipt(row)
        row = complete_receipt(); row["opening"]["reservation_fingerprint"] = "c" * 64
        with self.assertRaises(ValueError): reader.verify_receipt(row)

    def test_real_shop_purchase_cannot_overdraw_or_invent_inventory(self):
        for key, value in (("wallet_after", 999), ("inventory_after", 2), ("quantity", 2), ("whole_after", 10_000_101)):
            row = complete_receipt(); row["purchases"][6][key] = value; row["first_use"] = deepcopy(row["purchases"][6])
            with self.subTest(key=key), self.assertRaises(ValueError): reader.verify_receipt(row)
        row = complete_receipt(); row["purchases"][6].update(wallet_before=0, wallet_after=-4); row["first_use"] = deepcopy(row["purchases"][6])
        with self.assertRaises(ValueError): reader.verify_receipt(row)

    def test_resident_arrival_requires_unbroken_actual_movement_and_original_route(self):
        for mutation in ("missing_tick", "jump", "early_elapsed", "route", "wallet"):
            row = complete_receipt()
            if mutation == "missing_tick": row["resident_movement"].pop(3)
            elif mutation == "jump": row["resident_movement"][3]["position"][0] += 10
            elif mutation == "early_elapsed": row["resident_movement"][3]["elapsed"] = row["resident"]["duration"]
            elif mutation == "route": row["resident"]["route_manifest"][0] = "growth/" + "c" * 64
            else: row["resident"]["final_wallet"] += 1
            with self.subTest(mutation=mutation), self.assertRaises(ValueError): reader.verify_receipt(row)

    def test_complete_synthetic_custody_events_reconcile_exact_contract(self):
        result = reader.verify_events(event_receipt(), 100, 20_000, 10_000_000)
        self.assertEqual((result["paid_steps"], result["native_cells"], result["actual_pickups"]), (651, 654, 117))
        self.assertEqual(result["ordered_items_sha256"], "db489566046c554a2383bbfd82ef1ce64c2119656188ea6b71dbba4d103a17b3")

    def test_negative_coordinate_midpoint_retains_the_original_native_kiosk(self):
        result = reader.verify_events(event_receipt(negative_z=True), 100, 20_000, 10_000_000)
        self.assertEqual(result["ordered_items_sha256"], "876a93ba4b8e7648a6e9b11c525a339f3630f3ef9d78f0a6ea11cad3d708fc71")
        self.assertEqual(result["kiosk_local_z"], 11)
        rows = event_receipt()
        for row in rows:
            for cell in row.get("cells", []): cell["position"][2] -= 16
        with self.assertRaises(ValueError): reader.verify_events(rows, 100, 20_000, 10_000_000)

    def test_missing_replayed_and_non_native_events_rejected(self):
        for operation in (lambda rows: rows.pop(), lambda rows: rows.append(deepcopy(rows[-1])),
                          lambda rows: rows.__setitem__(1, deepcopy(rows[0]))):
            rows = event_receipt(); operation(rows)
            with self.assertRaises(ValueError): reader.verify_events(rows, 100, 20_000, 10_000_000)
        rows = event_receipt(); rows[0]["type"] = "declared_pickup"
        with self.assertRaises(ValueError): reader.verify_events(rows, 100, 20_000, 10_000_000)

    def test_cargo_source_slot_money_and_single_step_custody_cannot_change(self):
        for index, key, value in ((0, "cargo_after", 35), (0, "escrow_after", 5650), (0, "cursor_after", 1),
                                  (1, "cargo_after", 34), (1, "escrow_after", 5649), (1, "money", 10_000_001),
                                  (1, "cursor_after", 2), (1, "commissioned", True)):
            with self.subTest(index=index, key=key):
                rows = event_receipt(); rows[index][key] = value
                with self.assertRaises(ValueError): reader.verify_events(rows, 100, 20_000, 10_000_000)

    def test_material_order_cannot_be_replaced_by_the_same_total_bill(self):
        rows = event_receipt(); placements = [row for row in rows if row["type"] == "placement"]
        placements[0]["item"], placements[34]["item"] = placements[34]["item"], placements[0]["item"]
        with self.assertRaises(ValueError): reader.verify_events(rows, 100, 20_000, 10_000_000)

    def test_paid_cells_and_two_native_door_halves_are_not_counts_only(self):
        for mutation in ("duplicate", "missing_half", "wrong_half"):
            with self.subTest(mutation=mutation):
                rows = event_receipt(); placements = [row for row in rows if row["type"] == "placement"]
                door = next(row for row in placements if row["item"] == "minecraft:iron_door")
                if mutation == "duplicate": placements[1]["cells"] = deepcopy(placements[0]["cells"])
                elif mutation == "missing_half": door["cells"].pop()
                else: door["cells"][1]["position"][0] += 1
                with self.assertRaises(ValueError): reader.verify_events(rows, 100, 20_000, 10_000_000)

    def test_native_paid_cadence_and_integral_values_are_strict(self):
        rows = event_receipt(); rows[2]["paid_tick"] -= 1
        with self.assertRaises(ValueError): reader.verify_events(rows, 100, 20_000, 10_000_000)
        for index, key, value in ((0, "cargo_before", False), (1, "cursor_after", 1.0), (1, "money", 10_000_000.0),
                                  (1, "paid_tick", True), (1, "native_cell_count", True), (-1, "escrow_after", False)):
            with self.subTest(index=index, key=key):
                rows = event_receipt(); rows[index][key] = value
                with self.assertRaises(ValueError): reader.verify_events(rows, 100, 20_000, 10_000_000)

    def test_one_exact_executed_native_case_required(self):
        self.assertEqual(reader.verify_xml(xml())["cases"], 1)
        self.assertEqual(reader.verify_xml(xml())["selector"], reader.SELECTOR)
        for raw in (
            b'<testsuite tests="0"/>',
            xml().replace(reader.SELECTOR.encode(), b"anothercase"),
            xml().replace(b'huntersgates:empty', b"replacement:template"),
            xml().replace(b'tests="1"', b'tests="2"'),
            xml().replace(b'</testsuite>', xml().split(b'>', 1)[1].split(b'</testsuite>')[0] + b'</testsuite>'),
        ):
            with self.subTest(raw=raw):
                with self.assertRaises(ValueError): reader.verify_xml(raw)

    def test_skip_failure_error_and_nonexecuted_cases_rejected(self):
        for tag in ("failure", "error", "skipped", "disabled"):
            with self.subTest(tag=tag):
                case = f'<testcase classname="huntersgates:empty" name="{reader.SELECTOR}"><{tag}/></testcase>'
                with self.assertRaises(ValueError): reader.verify_xml(xml(case))
                attribute = {"failure": "failures", "error": "errors", "skipped": "skipped", "disabled": "disabled"}[tag]
                zero = f'{attribute}="0"'.encode()
                raw = xml().replace(zero, f'{attribute}="1"'.encode()) if zero in xml() else xml().replace(b'<testsuite ', b'<testsuite disabled="1" ')
                with self.assertRaises(ValueError): reader.verify_xml(raw)
        for attribute in ('status="notrun"', 'result="suppressed"'):
            case = f'<testcase classname="huntersgates:empty" name="{reader.SELECTOR}" {attribute}/>'
            with self.assertRaises(ValueError): reader.verify_xml(xml(case))

    def test_duplicate_json_keys_and_nonfinite_numbers_rejected(self):
        for raw in (b'{"passed": false, "passed": true}', b'{"row":{"cursor":0,"cursor":651}}',
                    b'{"walked":NaN}', b'{"walked":Infinity}', b'[]'):
            with self.subTest(raw=raw):
                with self.assertRaises(ValueError): reader.read_json(raw)

    def test_original_evidence_must_be_nonempty_regular_file(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            path = root / "empty.json"; path.touch()
            with self.assertRaises(ValueError): reader.bounded(path)
            path.write_bytes(b"{}")
            link = root / "alias.json"; link.symlink_to(path)
            with self.assertRaises(ValueError): reader.bounded(link)
            with self.assertRaises(ValueError): reader.bounded(path, 1)

    def test_manifest_matches_exact_input_bytes_and_qualification(self):
        before = manifest()
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "frozen.json"; path.write_text(json.dumps(before))
            with patch.object(reader, "source_manifest", return_value=deepcopy(before)):
                result = reader.verify_source(Path(temp), path)
                self.assertEqual(result["source_mode"], "exact_prepublication_input_hashes")
                self.assertFalse(result["worktree_clean"])
            changed = deepcopy(before)
            changed["sha256"]["tools/verify_growth_journey.py"] = "d" * 64
            with patch.object(reader, "source_manifest", return_value=changed):
                with self.assertRaises(ValueError): reader.verify_source(Path(temp), path)

    def test_missing_scenario_or_reader_source_cannot_qualify(self):
        for name in ("tools/verify_growth_journey.py", "tests/test_growth_journey_evidence.py",
                     "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyGrowthJourneyGameTests.java"):
            before = manifest(); del before["sha256"][name]
            with self.subTest(name=name), tempfile.TemporaryDirectory() as temp:
                path = Path(temp) / "frozen.json"; path.write_text(json.dumps(before))
                with patch.object(reader, "source_manifest", return_value=deepcopy(before)):
                    with self.assertRaises(ValueError): reader.verify_source(Path(temp), path)


if __name__ == "__main__":
    unittest.main()
