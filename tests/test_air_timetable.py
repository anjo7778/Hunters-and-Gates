"""Synthetic validator contracts only; these never certify native flight."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
import verify_air_timetable as gate


def wait_for_leg(leg,elapsed=500):
    vehicle=leg["native_vehicle"];sid="10";origin=leg["origin_platform"];destination=leg["destination_platform"];route=leg["native_route"]
    tick=leg["start_tick"]-elapsed//50;entry=1_000_000;models=["mtr:a320"]
    row={"siding":sid,"depot":"20","native_transport_mode":"AIRPLANE","manual":False,"max_vehicles":2,"repeat_infinitely":False,"use_real_time":False,
         "models":models,"circuit_millis":400_000,"repeat_millis":600_000,"departures":[0],"maximum_gap_millis":600_000,"serves_itinerary":True,
         "active_at_entry":True,"routes":[{"route":route,"platforms":[origin,destination,origin]}]}
    full={"vehicle":vehicle,"siding":sid,"on_route":True,"path_sections":12,"models":models,"head":[0,384,0],
          "current_platform":origin,"next_platform":destination,"current_route":route,"next_route":"0","door_multiplier":1}
    compact={k:deepcopy(full[k]) for k in gate.COMPACT}
    final=deepcopy(row);final["active_at_capture"]=final.pop("active_at_entry")
    offsets=[*range(0,elapsed,120_000),elapsed]
    return {"boarding_wall_limit_millis":2700000,"entry_wall_delay_millis":0,"boarding_wall_elapsed_millis":elapsed,"schema":1,"policy":gate.POLICY,"native_transport_mode":"AIRPLANE","quantum_millis":50,"stop_grace_millis":10000,"stall_wall_limit_millis":240000,"fixture_total_limit_millis":2700000,
        "plan_fingerprint":"a"*64,"origin_platform":origin,"destination_platform":destination,"native_route":route,"entry_server_tick":tick,"entry_native_millis":entry,
        "component_section_count":32,"schedules":[row],"final_schedules":[final],"entry_fleet":[full],"final_fleet":[deepcopy(full)],
        "rotation_millis":1_010_050,"residual_millis":410_050,"budget_millis":1_420_100,"budget_ticks":28_402,"deadline_native_millis":entry+1_420_100,
        "progress":[{"server_tick":tick+offset//50,"native_millis":entry+offset,"wall_elapsed_millis":offset,"riding_native_vehicle":vehicle if offset==elapsed else "","native_fleet":[deepcopy(compact)]} for offset in offsets],
        "schedule_revalidations":len(offsets),"boarded_native_vehicle":vehicle,"boarded_server_tick":leg["start_tick"],"boarded_native_millis":entry+elapsed}


def example():
    leg={"mode":"FLIGHT","native_vehicle":"123","native_model":"mtr:a320","origin_platform":"11","destination_platform":"12","native_route":"71","start_tick":200,
         "alighting":{"native_vehicle":"123","destination_platform":"12"}}
    return wait_for_leg(leg),leg

class NativeAirTimetableContractTest(unittest.TestCase):
    def check(self,wait,leg):return gate.validate(wait,leg,0)
    def test_private_offer_wait_spans_purchase_without_a_new_entry_or_deadline(self):
        wait, leg = example()
        purchase = wait["entry_server_tick"] + 1
        original = deepcopy(wait)
        with self.assertRaisesRegex(ValueError, "AIR wait entry tick"):
            gate.validate(wait, leg, purchase)
        gate.validate(wait, leg, purchase, offer_before_purchase=True)
        self.assertEqual(wait, original)

    def test_private_offer_cannot_reset_its_original_wait_after_purchase(self):
        wait, leg = example()
        with self.assertRaisesRegex(ValueError, "AIR wait entry tick"):
            gate.validate(wait, leg, wait["entry_server_tick"] - 1, offer_before_purchase=True)
        wait["deadline_native_millis"] += 50
        with self.assertRaises(ValueError):
            gate.validate(wait, leg, 195, offer_before_purchase=True)

    def test_valid_synthetic_contract_retains_original_max_two(self):
        wait,leg=example();self.assertEqual(self.check(wait,leg)["budget_millis"],1420100)
    def test_realistic_wait_can_exceed_four_minutes_without_accelerating_time(self):
        wait,leg=example();leg["start_tick"]=10_000;wait=wait_for_leg(leg,300_000)
        self.assertEqual(self.check(wait,leg)["progress_samples"],4)
    def test_lazy_native_pool_addition_preserves_bound_and_model(self):
        wait,leg=example();extra=deepcopy(wait["progress"][-1]["native_fleet"][0]);extra.update(vehicle="124",on_route=False)
        wait["progress"][-1]["native_fleet"].append(extra)
        body=deepcopy(wait["final_fleet"][0]);body.update(vehicle="124",on_route=False);wait["final_fleet"].append(body)
        self.assertEqual(self.check(wait,leg)["observed_native_identities"],2)
    def test_actual_boarded_body_can_join_the_original_pool_after_wait_entry(self):
        wait,leg=example()
        wait["entry_fleet"][0]["vehicle"]="122"
        wait["progress"][0]["native_fleet"][0]["vehicle"]="122"
        standby=deepcopy(wait["final_fleet"][0]);standby.update(vehicle="122",on_route=False)
        wait["final_fleet"].insert(0,standby)
        wait["progress"][-1]["native_fleet"].insert(0,{k:deepcopy(standby[k]) for k in gate.COMPACT})
        self.assertEqual(self.check(wait,leg)["observed_native_identities"],2)
    def test_native_wait_policy_mode_and_fixed_guard_cannot_be_relabeled(self):
        changes=[lambda w:w.update(policy="finite_native_train_rotation_v1"),lambda w:w.update(native_transport_mode="TRAIN"),lambda w:w.update(stall_wall_limit_millis=240001),lambda w:w.update(fixture_total_limit_millis=4500000),lambda w:w.update(fixture_total_limit_millis=6300000),lambda w:w.update(boarding_wall_limit_millis=6300000),lambda w:w.update(fixture_total_limit_millis=7200000),lambda w:w.update(boarding_wall_limit_millis=7200000),lambda w:w.update(plan_fingerprint="bad")]
        for change in changes:
            with self.subTest(change=change):
                wait,leg=example();change(wait)
                with self.assertRaises(ValueError):self.check(wait,leg)
    def test_changed_paid_route_platform_or_aircraft_fails(self):
        for key,value in [("mode","FERRY"),("origin_platform","99"),("destination_platform","99"),("native_route","99"),("native_vehicle","124"),("native_model","different")]:
            with self.subTest(key=key):
                wait,leg=example();leg[key]=value
                with self.assertRaises(ValueError):self.check(wait,leg)
    def test_capacity_and_frozen_schedule_cannot_change(self):
        changes=[lambda w:w["schedules"][0].update(max_vehicles=1),lambda w:w["final_schedules"][0].update(max_vehicles=3),lambda w:w["final_schedules"][0].update(circuit_millis=400001),lambda w:w["final_schedules"][0].update(models=["different"]),lambda w:w["final_schedules"][0]["departures"].append(0)]
        for change in changes:
            with self.subTest(change=change):
                wait,leg=example();change(wait)
                with self.assertRaises(ValueError):self.check(wait,leg)
    def test_three_native_bodies_cannot_hide_in_original_max_two_pool(self):
        wait,leg=example();base=wait["progress"][-1]["native_fleet"][0]
        for vid in ("124","125"):
            body=deepcopy(base);body.update(vehicle=vid,on_route=False);wait["progress"][-1]["native_fleet"].append(body)
        with self.assertRaises(ValueError):self.check(wait,leg)
    def test_second_active_native_aircraft_and_replaced_model_fail(self):
        for active,models in [(True,["mtr:a320"]),(False,["other"])]:
            wait,leg=example();body=deepcopy(wait["progress"][-1]["native_fleet"][0]);body.update(vehicle="124",on_route=active,models=models);wait["progress"][-1]["native_fleet"].append(body)
            with self.assertRaises(ValueError):self.check(wait,leg)
    def test_permanent_stall_or_late_clock_observation_cannot_revive_wait(self):
        for wall,native in [(240001,1_000_000),(240001,1_000_500)]:
            wait,leg=example();wait["progress"][-1].update(wall_elapsed_millis=wall,native_millis=native)
            if native==wait["entry_native_millis"]:
                wait["progress"][-1]["server_tick"]=wait["entry_server_tick"]
                wait["boarded_server_tick"]=wait["entry_server_tick"];wait["boarded_native_millis"]=native
            with self.assertRaisesRegex(ValueError,"240-second clock-stall"):self.check(wait,leg)
    def test_deadline_budget_and_native_quantum_cannot_change(self):
        changes=[lambda w:w.update(deadline_native_millis=w["deadline_native_millis"]+50),lambda w:w.update(budget_millis=w["budget_millis"]+50),lambda w:w["progress"][-1].update(native_millis=1_001_000),lambda w:w["progress"][0].update(wall_elapsed_millis=1)]
        for change in changes:
            wait,leg=example();change(wait)
            with self.assertRaises(ValueError):self.check(wait,leg)
    def test_actual_boarding_and_final_native_fleet_are_mandatory(self):
        changes=[lambda w:w["progress"][-1].update(riding_native_vehicle=""),lambda w:w.update(boarded_native_vehicle="124"),lambda w:w.update(final_fleet=[]),lambda w:w["final_fleet"][0].update(on_route=False),lambda w:w["progress"][0].update(riding_native_vehicle="123")]
        for change in changes:
            wait,leg=example();change(wait)
            with self.assertRaises(ValueError):self.check(wait,leg)
    def test_missing_original_component_and_native_models_fail(self):
        for key in ("schedules","entry_fleet","final_schedules"):
            wait,leg=example();wait[key]=[]
            with self.assertRaises(ValueError):self.check(wait,leg)

    def test_oversized_real_timetable_cannot_exceed_approved_air_cap(self):
        wait,leg=example()
        for key in ("schedules","final_schedules"):wait[key][0]["circuit_millis"]=2_700_000
        with self.assertRaisesRegex(ValueError,"45-minute cap"):self.check(wait,leg)

    def test_boarded_native_body_itself_must_match_paid_route_and_destination(self):
        for key in ("next_platform","current_route"):
            wait,leg=example();wait["final_fleet"][0][key]="99"
            with self.assertRaisesRegex(ValueError,"Actual boarded AIR body"):self.check(wait,leg)

    def test_air_wall_cap_and_initial_observation_delay_cannot_be_omitted(self):
        changes=[lambda w:w.update(boarding_wall_limit_millis=2700001),lambda w:w.update(boarding_wall_elapsed_millis=2700001),
                 lambda w:w.pop("boarding_wall_elapsed_millis"),lambda w:w.update(entry_wall_delay_millis=100)]
        for change in changes:
            wait,leg=example();change(wait)
            with self.assertRaises(ValueError):self.check(wait,leg)
