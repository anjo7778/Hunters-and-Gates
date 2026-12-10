"""Synthetic independent-reader controls only; never native acceptance evidence."""
from copy import deepcopy
import json
from pathlib import Path
import sys
import tempfile
import unittest
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_municipal_commissioning as gate
from verify_city_smoke import _invalid_constant, _read_file, _unique_object


def synthetic():
    """Construct bounded parser input, never a claimed generated-world run."""
    operator, customer = str(UUID(int=1)), str(UUID(int=2))
    def facility(kind, x, ordinal=0, policy="modern_furnished_v5_utilities"):
        return {"id": f"f/0/0/{kind.lower()}/{ordinal}", "kind": kind, "country": 0, "city": 0,
                "policy": policy, "entrance": [x + 15, 72, 0], "bounds": [x, 67, 0, x + 31, 129, 31]}
    source, supplier = facility("GOVERNMENT", 0), facility("WORKSHOP", 100, policy="modern_furnished_v5_utility_supplier")
    shop, hospital, home, residence = facility("SUPERMARKET", 200), facility("HOSPITAL", 300), facility("HOUSE", 400, 1), facility("PENTHOUSE", 500)
    def inventory(x, z, block="barrel", bank=None):
        result = {"position": [x, 72, z], "loaded": True, "ticking": True,
                  "block": "minecraft:" + block, "items": [], "metadata": []}
        if bank is not None:
            result.update(bank=bank, burn_time=0, cook_time=0, lit=False)
        return result
    def utility(facility, supplied=False):
        return {"facility": facility["id"], "power": "SUPPLIED" if supplied else "GENERATION_IDLE",
                "power_available": supplied, "power_capacity": 8 if supplied else 0, "power_allocated": 7 if supplied else 0,
                "water": "SUPPLIED" if supplied else "POWER_OFFLINE", "water_available": supplied,
                "water_capacity": 15 if supplied else 0, "water_allocated": 13 if supplied else 0}
    worker = {"id": operator, "home": home["id"], "employer": supplier["id"], "routine": "WORKING",
              "location": supplier["id"], "destination": "", "trip": "", "health": 20, "gold": 200,
              "last_routine_slot": 0, "last_paid_cycle": -1,
              "body": {"uuid": operator, "entity_id": 10, "position": [112, 72, 10], "alive": True}}
    initial = {"game_tick": 100, "day_tick": 0, "cycle": 1, "last_simulation_tick": 0,
               "initial_world_day": 0, "world_age_initialized": True, "do_daylight_cycle": False, "mob_griefing": True,
               "source_ready": True, "supplier_ready": True,
               "source_stock": inventory(6, 28), "supplier_stock": inventory(106, 12), "filter": inventory(16, 24),
               "furnaces": [inventory(16 + 2 * i, 17, "furnace", i) for i in range(3)],
               "clean": [0] * 5, "waste": [0] * 5, "yard_original_cells": [True] * 63,
               "yard_loaded_cells": [True] * 63, "reserve_source_cells": [True] * 6, "reserve_loaded_cells": [True] * 6,
               "depletion_mask": "0", "plant_jobs": [], "repair_jobs": [], "workers": [worker],
               "accounts": {"treasury": 10000, "supplier_cash": 5000, "supplier_sales": 0, "supplier_wages": 0,
                            "total_gold": 15200, "initial_capital": 15200, "external_inflow": 0, "external_outflow": 0},
               "source_owner": {"kind": "PUBLIC", "id": str(UUID(int=3)), "locked": False, "renter": ""},
               "supplier_owner": {"kind": "PUBLIC", "id": str(UUID(int=3)), "locked": False, "renter": ""},
               "shop": utility(shop), "hospital": utility(hospital),
               "generation": {"loaded": True, "intact_mask": 7, "burning_mask": 0, "active_mask": 0},
               "observer": {"uuid": customer, "position": [210, 72, 0], "spectator": False}}
    initial["supplier_stock"]["items"] = [{"slot": 0, "item": "minecraft:iron_pickaxe", "count": 1, "damage": 0, "plain": True}]
    def progress(tick):
        value = deepcopy(initial)
        value["game_tick"] = tick
        if tick >= 24000:
            value.update(cycle=2, last_simulation_tick=24000)
        value["depletion_mask"] = str((1 << 12) | (1 << 36) | (1 << 48))
        for index in (12, 36, 48):
            value["yard_original_cells"][index] = False
        value["reserve_source_cells"][0] = False
        value["supplier_stock"]["items"][0]["damage"] = 3
        value["supplier_stock"]["items"][0]["plain"] = False
        return value
    input_carry, fuel_carry, refill, burn, filled = [progress(tick) for tick in (120, 140, 24060, 24080, 24100)]
    for observation, work, item in ((input_carry, "INPUT", "minecraft:oak_log"), (fuel_carry, "FUEL", "minecraft:coal")):
        observation["plant_jobs"] = [{"facility": source["id"], "supplier": supplier["id"], "worker": operator,
                                       "work": work, "bank": 0, "item": item, "phase": "CARRY", "count": 1}]
    pending_refill = {"id": str(UUID(int=4)), "facility": source["id"], "work": "WATER_REFILL", "observed_cycle": 1,
                      "blocks": [{"position": [8, 72, 16], "block": "minecraft:water_cauldron", "properties": {"level": "3"}}]}
    refill["repair_jobs"] = [{**deepcopy(pending_refill), "worker": operator,
                               "cargo": {"item": "minecraft:water_bucket", "supplier": supplier["id"], "carrier": operator}}]
    schedule_progress = []
    for tick in (140, 160, 24000):
        schedule_progress.append({"game_tick": tick, "day_tick": 0, "cycle": 2 if tick == 24000 else 1,
                                  "last_simulation_tick": 24000 if tick == 24000 else 0, "initial_world_day": 0,
                                  "do_daylight_cycle": False, "mob_griefing": True,
                                  "world_age_initialized": True, "entry_tick": 140, "deadline_tick": 24140,
                                  "wall_elapsed_millis": (tick - 140) * 50, "job_ids": [] if tick == 140 else [pending_refill["id"]]})
    burn["furnaces"][0].update(lit=True, burn_time=1500, cook_time=100)
    burn["generation"].update(burning_mask=1, active_mask=1)
    filled["clean"][0] = 3
    latest = progress(24300)
    latest["clean"] = [3] * 5
    latest["furnaces"][0].update(lit=True, burn_time=1400, cook_time=50)
    latest["generation"].update(burning_mask=1, active_mask=1)
    latest["shop"], latest["hospital"] = utility(shop, True), utility(hospital, True)
    latest["accounts"].update(supplier_sales=10, treasury=9990, supplier_cash=5010)
    def service(name, facility, tick, gold):
        before = {"uuid": customer, "game_tick": tick, "gold": gold, "bread": 0 if name == "grocery" else 1,
                  "health": 20 if name == "grocery" else 12, "max_health": 20, "alive": True,
                  "spectator": False, "position": [facility["entrance"][0], 72, 0],
                  "observer_guard_active": False, "entity_invulnerable": False, "ability_invulnerable": False}
        after = deepcopy(before)
        after.update(game_tick=tick + 2, gold=gold - (4 if name == "grocery" else 40), health=20, bread=1)
        before_utility, after_utility = deepcopy(latest), deepcopy(latest)
        for snapshot, person in ((before_utility, before), (after_utility, after)):
            snapshot["game_tick"] = person["game_tick"]
            snapshot["observer"]["position"] = person["position"]
        return {"facility": facility["id"], "counter_access": True, "before": before, "after": after,
                "utilities_before": before_utility, "utilities_after": after_utility}
    commissioning = {"schema": 1, "policy": gate.POLICY, "infrastructure": "a" * 64, "source": source, "supplier": supplier,
                     "shop": shop, "hospital": hospital, "residences": [home], "original_residents": [operator],
                     "original_operators": [operator], "entry": initial, "latest": latest,
                     "refill_schedule": {"policy": "native_society_refill_eligibility_v2", "native_cycle_ticks": 24000,
                                         "stall_timeout_millis": 240000, "entry_tick": 140, "deadline_tick": 24140,
                                         "first_jobs_tick": 160, "eligible_tick": 24000, "original_jobs": [deepcopy(pending_refill)],
                                         "progress": schedule_progress},
                     "sample_interval_ticks": 20, "retained_limit": 32, "observations_total": 7, "observations": [initial, latest],
                     "yard_positions": [[116 + i, 72, 11 + 4 * row] for row in range(4) for i in range(12)]
                     + [[116 + i, 72, 27] for i in range(7)] + [[120 + i, 72, 25] for i in range(8)],
                     "reserve_positions": [[100 + x, 70, z] for z in (16, 18) for x in (7, 9, 11)],
                     "witnesses": {"finite_extraction": deepcopy(input_carry), "input_carry": input_carry, "fuel_carry": fuel_carry, "refill_carry": refill,
                                   "native_burn": burn, "filled_cistern": filled},
                     "native_worker_movement": {operator: {"policy": gate.WALK_POLICY, "distance": 8, "maximum_step": 4, "witness_completed": True, "witness_distance": 8, "samples": [
                         {"game_tick": tick, "entity_id": 10, "uuid": operator, "position": [x, 72, 10], "passenger": False,
                          "vehicle": "", "native_ticks": tick, "entity_ticking": True, "on_foot_segment": 1}
                         for tick, x in ((100, 100), (120, 104), (140, 108))]}},
                     "readiness": [{"phase": phase, "observation": deepcopy(latest)} for phase in
                                   ("initial generated startup", "before grocery", "before medical")],
                     "services": {"grocery": service("grocery", shop, 24240, 1000), "medical": service("medical", hospital, 24260, 996)}}
    history = []
    for index, (stage, powered) in enumerate((("showcase", True), ("reopened", False))):
        cells = [{"position": [500 + x, 71 + h, z], "block": "minecraft:redstone_lamp", "lit": powered, "native_signal": False}
                 for h in range(4, 50, 5) for x in range(4, 29, 8) for z in range(4, 29, 8)]
        history.append({"stage": stage, "raw_sha256": ("c" if powered else "b") * 64, "canonical_sha256": "d" * 64,
                        "lamps": {"facility": residence["id"], "policy": residence["policy"], "game_tick": 25000 + index * 100,
                                  "settling_since": 24960 + index * 100, "power": "SUPPLIED" if powered else "GENERATION_IDLE",
                                  "power_available": powered, "matches_live_supply": True, "cells": cells,
                                  "observer": {"uuid": customer, "spectator": True, "position": [515.5, 133, -26]}}})
    scan = {"kind": "PENTHOUSE", "bounds": residence["bounds"], "entrance": residence["entrance"], "sha256": "b" * 64,
            "canonical_sha256": "d" * 64, "normalization": "exact_authored_v5_residential_lit_only", "lamp_state_history": history}
    return {"status": "passed", "error": None, "world": {"identities": {"facilities": "a" * 64}},
            "municipal_commissioning": commissioning, "services": {"purchased_property": residence["id"]}, "facilities": {residence["id"]: scan}}


def synthetic_full_refill_window():
    """Maximum accepted parser envelope, not a claimed native sampling trace."""
    def shift(value):
        if type(value) is dict:
            return {key: item + 100 if key in {"last_simulation_tick", "settling_since"}
                    or key == "game_tick" and item >= 24000 else shift(item) for key, item in value.items()}
        if type(value) is list:
            return [shift(item) for item in value]
        return value
    # Keep the existing custody, service and lamp observations after eligibility,
    # while placing a full native cycle between the entry and final sample.
    result = shift(synthetic())
    value = result["municipal_commissioning"]
    schedule = value["refill_schedule"]
    original = schedule["original_jobs"][0]
    jobs = []
    for index, x in enumerate((8, 10, 12, 14, 22), 4):
        job = deepcopy(original)
        job["id"] = str(UUID(int=index))
        job["blocks"][0]["position"][0] = x
        jobs.append(job)
    start, first_jobs, deadline = 100, 110, 24100
    # The reader permits 1,203 samples; this exercises that exact bound without
    # claiming that every accepted sample spacing is produced by the live loop.
    ticks = sorted([*range(start, deadline + 1, 20), 110, 130])
    schedule.update(entry_tick=start, deadline_tick=deadline, first_jobs_tick=first_jobs,
                    eligible_tick=deadline, original_jobs=jobs, progress=[
        {"game_tick": tick, "day_tick": 0, "cycle": 2 if tick == deadline else 1,
         "last_simulation_tick": deadline if tick == deadline else start, "initial_world_day": 0,
         "do_daylight_cycle": False, "mob_griefing": True, "world_age_initialized": True,
         "entry_tick": start, "deadline_tick": deadline, "wall_elapsed_millis": (tick - start) * 50,
         "job_ids": [job["id"] for job in jobs] if tick >= first_jobs else []} for tick in ticks])
    return result


class MunicipalCommissioningControls(unittest.TestCase):
    def reject(self, mutate):
        result = synthetic()
        mutate(result)
        with self.assertRaises(ValueError):
            gate.validate(result)

    def test_paid_services_reject_active_or_unreported_observer_protection(self):
        for service in ("grocery", "medical"):
            for boundary in ("before", "after"):
                for key in ("observer_guard_active", "entity_invulnerable", "ability_invulnerable"):
                    with self.subTest(service=service, boundary=boundary, key=key):
                        result=synthetic()
                        result["municipal_commissioning"]["services"][service][boundary][key]=True
                        with self.assertRaises(ValueError):gate.validate(result)
                        del result["municipal_commissioning"]["services"][service][boundary][key]
                        with self.assertRaises(ValueError):gate.validate(result)

    def test_complete_synthetic_reader_input(self):
        self.assertEqual(gate.validate(synthetic())["paid_municipal_services"], 2)

    def test_failed_native_run_is_not_relabelled(self):
        self.reject(lambda r: r.update(status="failed", error="No native bank began burning"))

    def test_missing_native_schedule_cannot_be_bypassed(self):
        self.reject(lambda r: r["municipal_commissioning"].pop("refill_schedule"))

    def test_refill_schedule_entry_cannot_be_refreshed_when_jobs_appear(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][1].update(entry_tick=160, deadline_tick=24160))

    def test_refill_deadline_cannot_extend_past_one_native_cycle(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"].update(deadline_tick=48140))

    def test_refill_maturity_cannot_bypass_unchanged_society_cycle(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][-1].update(cycle=1, last_simulation_tick=0))

    def test_native_refill_cycle_cannot_be_advanced_early(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][-1].update(last_simulation_tick=23999))

    def test_refill_native_game_clock_cannot_move_backwards(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][1].update(game_tick=120))

    def test_refill_native_day_clock_cannot_be_reset(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][1].update(day_tick=1))

    def test_native_refill_uses_game_time_with_frozen_daylight(self):
        result = synthetic()
        schedule = result["municipal_commissioning"]["refill_schedule"]
        self.assertEqual({sample["day_tick"] for sample in schedule["progress"]}, {0})
        self.assertGreater(schedule["progress"][-1]["game_tick"], schedule["progress"][0]["game_tick"])
        self.assertEqual(gate.validate(result)["paid_municipal_services"], 2)

    def test_refill_cannot_enable_daylight_to_qualify(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][1].update(do_daylight_cycle=True))

    def test_later_snapshot_cannot_change_original_frozen_day(self):
        self.reject(lambda r: r["municipal_commissioning"]["latest"].update(day_tick=1))

    def test_missing_actual_daylight_rule_cannot_qualify(self):
        self.reject(lambda r: r["municipal_commissioning"]["entry"].pop("do_daylight_cycle"))

    def test_native_mining_permission_must_exist_at_cold_entry(self):
        self.reject(lambda r: r["municipal_commissioning"]["entry"].update(mob_griefing=False))

    def test_denied_native_mining_cannot_prove_finite_extraction(self):
        self.reject(lambda r: r["municipal_commissioning"]["witnesses"]["finite_extraction"].update(mob_griefing=False))

    def test_native_mining_permission_cannot_toggle_during_refill_wait(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][1].update(mob_griefing=False))

    def test_unrecorded_native_mining_permission_cannot_qualify(self):
        self.reject(lambda r: r["municipal_commissioning"]["witnesses"]["finite_extraction"].pop("mob_griefing"))

    def test_native_cycle_entry_cannot_refresh_without_cycle(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][1].update(last_simulation_tick=160))

    def test_refill_pending_owner_cannot_be_substituted(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["original_jobs"][0].update(facility="f/0/1/government/0"))

    def test_refill_pending_identity_cannot_change_during_wait(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][-1]["job_ids"].__setitem__(0, str(UUID(int=99))))

    def test_refill_references_bind_every_original_in_recorded_order(self):
        result = synthetic_full_refill_window()
        self.assertEqual(gate.validate(result)["paid_municipal_services"], 2)
        refs = result["municipal_commissioning"]["refill_schedule"]["progress"][-1]["job_ids"]
        for bad in (refs[:-1], [*refs[:-1], refs[0]], list(reversed(refs)),
                    [str(UUID(int=99)), *refs[1:]], {"ids": refs}):
            with self.subTest(refs=bad):
                changed = deepcopy(result)
                changed["municipal_commissioning"]["refill_schedule"]["progress"][-1]["job_ids"] = bad
                with self.assertRaisesRegex(ValueError, "pending job references changed"):
                    gate.validate(changed)

    def test_refill_references_cannot_be_omitted(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][1].pop("job_ids"))

    def test_refill_references_cannot_appear_before_original_latch(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][0].update(job_ids=[str(UUID(int=4))]))

    def test_refill_references_cannot_disappear_after_original_latch(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["progress"][1].update(job_ids=[]))

    def test_refill_v2_rejects_inline_and_mixed_identity_rows(self):
        for index, remove_refs in ((0, False), (1, False), (1, True)):
            with self.subTest(index=index, remove_refs=remove_refs):
                result = synthetic()
                schedule = result["municipal_commissioning"]["refill_schedule"]
                row = schedule["progress"][index]
                row["jobs"] = deepcopy(schedule["original_jobs"]) if index else []
                if remove_refs:
                    row.pop("job_ids")
                with self.assertRaisesRegex(ValueError, "mixed inline identities"):
                    gate.validate(result)

    def test_refill_legacy_inline_policy_does_not_qualify_as_v2(self):
        result = synthetic()
        schedule = result["municipal_commissioning"]["refill_schedule"]
        schedule["policy"] = "native_society_refill_eligibility_v1"
        for row in schedule["progress"]:
            row["jobs"] = deepcopy(schedule["original_jobs"]) if row.pop("job_ids") else []
        with self.assertRaisesRegex(ValueError, "Original native refill cadence"):
            gate.validate(result)

    def test_maximum_refill_window_fits_unchanged_full_report_file_budget(self):
        # All inputs remain synthetic metadata controls, never framebuffer or
        # generated-world acceptance evidence. Include the whole current report.
        from test_modern_evidence import SOURCE, synthetic_report
        from test_modern_journeys import synthetic as synthetic_journeys
        import verify_modern_journeys as journeys
        result = synthetic_report()
        municipal, travel = synthetic_full_refill_window(), synthetic_journeys()
        result.update(fixture="modern_complete", fixture_total_limit_millis=4_500_000,
                      municipal_commissioning=municipal["municipal_commissioning"],
                      journeys=travel["journeys"], native_journey_observations=travel["native_journey_observations"])
        result["municipal_commissioning"]["infrastructure"] = result["world"]["identities"]["facilities"]
        result["services"].update(travel["services"])
        result["reload"]["native_fleet"] = result["services"]["native_fleet_saved"][:]
        residence = result["services"]["purchased_property"]
        scan = result["facilities"][residence]
        scan.update(municipal["facilities"][residence])
        bounds = scan["bounds"]
        scan["chunks"] = (bounds[3] // 16 - bounds[0] // 16 + 1) * (bounds[5] // 16 - bounds[2] // 16 + 1)
        schedule = result["municipal_commissioning"]["refill_schedule"]
        self.assertEqual(len(schedule["original_jobs"]), 5)
        self.assertEqual(len(schedule["progress"]), 1203)
        self.assertEqual(schedule["eligible_tick"] - schedule["entry_tick"], 24000)
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "result.json"
            path.write_text(json.dumps(result, indent=2), encoding="utf-8")
            parsed = json.loads(_read_file(path, 64, 2_000_000), object_pairs_hook=_unique_object, parse_constant=_invalid_constant)
            self.assertEqual(journeys.foundation.validate(parsed, SOURCE, 9)["facilities"], 8)
            self.assertEqual(gate.validate(parsed)["paid_municipal_services"], 2)
            self.assertEqual(journeys.validate_journeys(parsed)["passenger_journeys"], 7)
            # Show that the previous repeated-record encoding overflows this
            # same report boundary, rather than testing only a nested object.
            for row in schedule["progress"]:
                row["jobs"] = schedule["original_jobs"] if row.pop("job_ids") else []
            path.write_text(json.dumps(result, indent=2), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Invalid evidence file size"):
                _read_file(path, 64, 2_000_000)

    def test_maximum_refill_sample_limit_remains_unchanged(self):
        result = synthetic_full_refill_window()
        progress = result["municipal_commissioning"]["refill_schedule"]["progress"]
        extra = deepcopy(progress[5])
        extra.update(game_tick=150, wall_elapsed_millis=2500)
        progress.append(extra)
        progress.sort(key=lambda row: row["game_tick"])
        with self.assertRaisesRegex(ValueError, "Native refill progress is absent or unbounded"):
            gate.validate(result)

    def test_refill_can_only_fill_exact_original_cistern(self):
        self.reject(lambda r: r["municipal_commissioning"]["refill_schedule"]["original_jobs"][0]["blocks"][0].update(position=[9, 72, 16]))

    def test_bucket_for_another_job_cannot_prove_original_refill(self):
        self.reject(lambda r: r["municipal_commissioning"]["witnesses"]["refill_carry"]["repair_jobs"][0].update(id=str(UUID(int=99))))

    def test_refill_cargo_cannot_precede_native_eligibility(self):
        self.reject(lambda r: r["municipal_commissioning"]["witnesses"]["refill_carry"].update(game_tick=23999, last_simulation_tick=0))

    def test_missing_pending_jobs_do_not_delay_frozen_entry(self):
        result = synthetic()
        schedule = result["municipal_commissioning"]["refill_schedule"]
        self.assertEqual(schedule["progress"][0]["job_ids"], [])
        self.assertGreater(schedule["first_jobs_tick"], schedule["entry_tick"])
        self.assertEqual(gate.validate(result)["paid_municipal_services"], 2)

    def test_status_only_cannot_replace_native_custody(self):
        self.reject(lambda r: r["municipal_commissioning"].update(witnesses={}))

    def test_seeded_cold_fuel_is_rejected(self):
        self.reject(lambda r: r["municipal_commissioning"]["entry"]["furnaces"][0]["items"].append(
            {"slot": 1, "item": "minecraft:coal", "count": 1, "damage": 0, "plain": True}))

    def test_foreign_component_bearing_cold_tool_is_rejected(self):
        self.reject(lambda r: r["municipal_commissioning"]["entry"]["supplier_stock"]["items"][0].update(plain=False))

    def test_unknown_cold_inventory_is_rejected(self):
        self.reject(lambda r: r["municipal_commissioning"]["entry"]["source_stock"].update(loaded=False))

    def test_unloaded_water_is_not_extraction(self):
        self.reject(lambda r: r["municipal_commissioning"]["witnesses"]["refill_carry"].update(reserve_loaded_cells=[False] * 6))

    def test_original_resource_cell_cannot_move(self):
        self.reject(lambda r: r["municipal_commissioning"]["reserve_positions"][0].__setitem__(0, 999))

    def test_foreign_worker_cannot_witness_original_cargo(self):
        self.reject(lambda r: r["municipal_commissioning"]["witnesses"]["fuel_carry"]["plant_jobs"][0].update(worker=str(UUID(int=99))))

    def test_forged_lit_without_native_burn_is_rejected(self):
        self.reject(lambda r: r["municipal_commissioning"]["witnesses"]["native_burn"]["furnaces"][0].update(burn_time=0))

    def test_stationary_body_does_not_inherit_claimed_distance(self):
        def mutate(r):
            track = next(iter(r["municipal_commissioning"]["native_worker_movement"].values()))
            for sample in track["samples"]:
                sample["position"] = [100, 72, 10]
            track["distance"] = 1000
        self.reject(mutate)

    def test_retained_slow_walk_survives_later_stationary_observations(self):
        result = synthetic()
        value = result["municipal_commissioning"]
        track = next(iter(value["native_worker_movement"].values()))
        track.update(distance=4.8, maximum_step=.2, witness_distance=4.8,
                     samples=[{"game_tick": 100 + index * 20, "entity_id": 10, "uuid": value["original_operators"][0],
                               "position": [100 + index * .6, 72, 10], "passenger": False, "vehicle": "", "entity_ticking": True,
                               "native_ticks": 100 + index * 20, "on_foot_segment": 1} for index in range(9)])
        value["latest"]["workers"][0]["body"].update(entity_id=11, position=[112, 72, 10])
        self.assertEqual(gate.validate(result)["paid_municipal_services"], 2)

    def test_native_walk_requires_actual_on_foot_fields(self):
        for changed in ({"passenger": True}, {"vehicle": str(UUID(int=999))}, {"entity_ticking": False},
                        {"uuid": str(UUID(int=999))}, {"native_ticks": -1}, {"on_foot_segment": 0}):
            with self.subTest(changed=changed):
                self.reject(lambda r: next(iter(r["municipal_commissioning"]["native_worker_movement"].values()))["samples"][1].update(changed))

    def test_native_walk_cannot_bridge_riding_or_stalled_native_ticks(self):
        for changed in ({"on_foot_segment": 2}, {"native_ticks": 100}):
            with self.subTest(changed=changed):
                self.reject(lambda r: next(iter(r["municipal_commissioning"]["native_worker_movement"].values()))["samples"][1].update(changed))

    def test_native_walk_requires_policy_and_observed_passenger_state(self):
        self.reject(lambda r: next(iter(r["municipal_commissioning"]["native_worker_movement"].values())).pop("policy"))
        self.reject(lambda r: next(iter(r["municipal_commissioning"]["native_worker_movement"].values()))["samples"][0].pop("passenger"))

    def test_cleared_on_foot_continuity_does_not_inherit_claimed_distance(self):
        self.reject(lambda r: next(iter(r["municipal_commissioning"]["native_worker_movement"].values())).update(
            distance=1000, witness_completed=False, witness_distance=0, samples=[]))

    def test_different_native_bodies_do_not_prove_one_walk(self):
        def mutate(r):
            track = next(iter(r["municipal_commissioning"]["native_worker_movement"].values()))
            for index, sample in enumerate(track["samples"]):
                sample["entity_id"] = index
        self.reject(mutate)

    def test_unfunded_or_invented_gold_is_rejected(self):
        self.reject(lambda r: r["municipal_commissioning"]["latest"]["accounts"].update(total_gold=15201))

    def test_stale_civic_readiness_cannot_qualify_counter(self):
        self.reject(lambda r: r["municipal_commissioning"]["services"]["grocery"]["utilities_before"].update(game_tick=120))

    def test_power_loss_at_actual_counter_stays_failed(self):
        self.reject(lambda r: r["municipal_commissioning"]["services"]["grocery"]["utilities_before"]["shop"].update(power_available=False, power="GENERATION_IDLE"))

    def test_inexact_grocery_debit_is_rejected(self):
        self.reject(lambda r: r["municipal_commissioning"]["services"]["grocery"]["after"].update(gold=995))

    def test_inexact_medical_settlement_is_rejected(self):
        self.reject(lambda r: r["municipal_commissioning"]["services"]["medical"]["after"].update(health=19))

    def test_unobserved_lamp_cell_cannot_be_normalized(self):
        self.reject(lambda r: next(iter(r["facilities"].values()))["lamp_state_history"][0]["lamps"]["cells"][0]["position"].__setitem__(0, 501))

    def test_non_lamp_replacement_cannot_be_normalized(self):
        self.reject(lambda r: next(iter(r["facilities"].values()))["lamp_state_history"][0]["lamps"]["cells"][0].update(block="minecraft:sea_lantern"))

    def test_lamp_must_follow_actual_supply(self):
        self.reject(lambda r: next(iter(r["facilities"].values()))["lamp_state_history"][0]["lamps"]["cells"][0].update(lit=False))

    def test_lamp_readiness_at_another_view_cannot_qualify(self):
        self.reject(lambda r: next(iter(r["facilities"].values()))["lamp_state_history"][0]["lamps"]["observer"].update(position=[100, 72, 100]))

    def test_non_lit_state_change_still_fails(self):
        self.reject(lambda r: next(iter(r["facilities"].values()))["lamp_state_history"][-1].update(canonical_sha256="e" * 64))

    def test_raw_state_hashes_are_retained(self):
        self.reject(lambda r: next(iter(r["facilities"].values()))["lamp_state_history"][-1].pop("raw_sha256"))


if __name__ == "__main__":
    unittest.main()
