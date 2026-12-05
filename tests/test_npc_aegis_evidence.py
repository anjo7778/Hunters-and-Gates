"""Fail-closed receipts for the real NPC first-discovery acceptance path."""
import copy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import uuid

from tools.verify_npc_aegis_acquisition import CHECKPOINTS, CHECKPOINT_FILE_LIMIT, CHECKPOINT_NBT_BUDGET, FLAGS, TEST, WORLD, verify_evidence, verify_run, shared


def original_evidence():
    row = {flag: True for flag in FLAGS}
    row.update(schema=1, test=TEST, world_directory=WORLD, scope="native_npc_first_aegis_acquisition", status="pass",
               npc_system_or_god_access_granted=False, npc_rank="S", seven_elapsed_gameplay_days=False,
               native_resale_cycle_threshold=7, native_cycle_before=1, native_cycle_after=19, fixture_loaded_chunks=12,
               native_return_injured=False, native_return_injury_days=0, native_return_recovery_cycles=0,
               native_return_recovery_owner="IndependentHunterPopulation.advanceDay",
               native_recovery_cycle_before=1, native_recovery_cycle_after=1, native_frame_listing_cycle=1,
               native_checkpoint_file_limit=CHECKPOINT_FILE_LIMIT, native_checkpoint_nbt_budget=CHECKPOINT_NBT_BUDGET,
               native_checkpoint_reads={name: {"compressed_bytes":1_000_000, "nbt_accounted_bytes":37_000_000,
                                              "native_hunter_profiles":2819} for name in CHECKPOINTS},
               peak_fixture_loaded_chunks=15, original_helper_entry_chunks=2, navigation_tickets_released=8,
               controlled_navigation_steps=70, maximum_player_navigation_step=4.0,
               helper_survival_control="exact_native_body_incoming_damage_cancellation",
               helper_survival_interventions=20, helper_survival_damage_types=["mob"],
               gate_unload_elapsed_ticks=120, core_pickup_elapsed_ticks=800,
               cycle_control="HunterSocietySavedData.nextSimulationCycle + existing CommerceService.advance", actual_death_events=1, actual_drop_events=1,
               native_npc_refusals=1, npc_power=100_000, actual_player_altar_strikes=12, native_npc_attacks=30,
               native_npc_damage_hits=30, actual_funded_frame_price=20, final_revision=4, native_elapsed_ticks=1600,
               npc_melee_geometry_policy="recheck_native_geometry_within_original_combat_budget",
               npc_melee_geometry_unavailable_observations=0, npc_melee_geometry_recoveries=0,
               first_unavailable_melee_geometry={}, first_melee_geometry_recovery_elapsed_ticks=-1,
               npc_altar_geometry_policy="recheck_native_geometry_within_original_combat_budget",
               npc_altar_geometry_unavailable_observations=0, npc_altar_geometry_recoveries=0,
               first_unavailable_altar_geometry={}, first_altar_geometry_recovery_elapsed_ticks=-1,
               native_combat_tick_limit=10_000, native_npc_attack_limit=400,
               boss_initial_health=4000.0, native_npc_damage=4000.0, encounter="boss_0", marker="lair/boss",
               inventory_sha256="a" * 64, unique_ledger_sha256="b" * 64,
               funded_escrow_sha256="c" * 64, restored_escrow_sha256="d" * 64, npc_ledger_checkpoint_sha256="e" * 64)
    names = ("fresh_world_run", "native_player_participant", "npc_profile", "npc_raid_body", "native_returning_presence",
             "instance", "boss", "original_source_gate", "original_core_drop", "original_frame_lot", "actual_replacement_original", "unique_identity")
    row.update({name: str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/" + name)) for name in names})
    row.update(discovery_finder=row["npc_profile"], final_owner=row["native_player_participant"])
    helpers = [{"body": str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/helper-body/" + str(index))),
                "profile": str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/helper-profile/" + str(index))),
                "profile_created_by_fixture": True,
                "prior_no_ai": False, "before_restore_no_ai": index != 6, "after_restore_no_ai": False,
                "alive": index != 6, "same_loaded_original": index != 6, "canonical_profile": True,
                "original_party": True, "unique_original_roster_row": True,
                "result": "retired_original" if index == 6 else "restored_original_state"} for index in range(7)]
    row["nonwinning_helper_ai"] = {
        "pause_scope": "original_boss_combat",
        "restoration_policy": "captured_original_state_after_attributed_death_and_authority_controls",
        "captured_elapsed_ticks": 100, "verified_death_elapsed_ticks": 700, "restored_elapsed_ticks": 701,
        "original_party": str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/original-party")),
        "retired_control_body": helpers[-1]["body"], "records": helpers,
    }
    return row


def observed_geometry_wait():
    row = original_evidence()
    row.update(npc_melee_geometry_unavailable_observations=3, npc_melee_geometry_recoveries=1,
               first_melee_geometry_recovery_elapsed_ticks=303,
               first_unavailable_melee_geometry={
                   "elapsed_ticks":300, "combat_elapsed_ticks":100,
                   "npc_body":row["npc_raid_body"], "boss":row["boss"],
                   "npc_position":[4312.7,99.0,4104.5], "player_position":[4313.7,99.0,4104.5],
                   "boss_position":[4310.5,99.0,4104.5], "boss_eye":[4310.5,100.65,4104.5],
                   "npc_eye_height":1.62, "player_eye_height":1.62,
                   "lair_min":[4280,90,4080], "lair_max":[4340,110,4140],
                   "boss_alive":True, "boss_no_ai":False, "npc_body_loaded":True,
                   "altar_open":True, "native_protected":False,
                   "candidates":{"npc_positions":24, "npc_outside_room":0, "npc_outside_reach":4,
                                 "npc_collision":8, "npc_eye_ray_blocked":10, "npc_positions_clear":2,
                                 "player_outside_room":3, "player_collision":13, "candidate_pairs":0},
               })
    return row


def observed_altar_geometry_wait():
    """Synthetic parser control; these coordinates do not claim a native run."""
    row = original_evidence()
    row.update(npc_altar_geometry_unavailable_observations=3, npc_altar_geometry_recoveries=1,
               first_altar_geometry_recovery_elapsed_ticks=306,
               first_unavailable_altar_geometry={
                   "elapsed_ticks":300, "combat_elapsed_ticks":100,
                   "instance":row["instance"], "npc_body":row["npc_raid_body"],
                   "player":row["native_player_participant"], "boss":row["boss"],
                   "altar":str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/original-altar")),
                   "altar_index":1, "altar_count":4, "original_altar":True, "altar_loaded":True, "altar_removed":False,
                   "npc_position":[4100.0,98.0,4260.0], "player_position":[4099.0,98.0,4260.0],
                   "boss_position":[4102.0,97.0,4261.0], "altar_position":[4102.5,98.0,4261.5],
                   "npc_eye":[4100.0,99.62,4260.0], "player_eye":[4099.0,99.62,4260.0],
                   "boss_eye":[4102.0,103.0,4261.0], "altar_eye":[4102.5,99.0,4261.5],
                   "npc_bounds":[4099.7,98.0,4259.7,4100.3,99.8,4260.3],
                   "player_bounds":[4098.7,98.0,4259.7,4099.3,99.8,4260.3],
                   "boss_bounds":[4100.0,97.0,4259.0,4104.0,105.0,4263.0],
                   "altar_bounds":[4102.0,98.0,4261.0,4103.0,100.0,4262.0],
                   "player_pose":"STANDING", "npc_eye_height":1.62, "player_eye_height":1.62,
                   "lair_min":[4072,96,4246], "lair_max":[4102,109,4276],
                   "boss_alive":True, "boss_no_ai":False, "npc_body_loaded":True,
                   "altar_open":False, "native_window_ticks_left":0,
                   "candidates":{"positions":27, "outside_room":9, "outside_eye_reach":0,
                                 "player_collision":7, "eye_ray_blocked":11, "clear":0},
               })
    return row


class NpcAegisEvidenceTests(unittest.TestCase):
    def complete_receipt(self, directory):
        directory.mkdir()
        row=original_evidence()
        (directory/'gametest-results.xml').write_text(
            f'<testsuite><testcase name="{TEST}" classname="huntersgates:empty"/></testsuite>')
        (directory/'fresh-world.marker').write_text(row['fresh_world_run']+'\n')
        for name, key in (
            ('npc-aegis-acquired-inventory.nbt','inventory_sha256'),
            ('world/data/huntersgates_unique_aegis.dat','unique_ledger_sha256'),
            ('npc-aegis-funded-escrow.nbt','funded_escrow_sha256'),
            ('npc-aegis-restored-escrow.nbt','restored_escrow_sha256'),
            ('npc-aegis-restored-ledger.dat','npc_ledger_checkpoint_sha256'),
        ):
            path=directory/name;path.parent.mkdir(parents=True,exist_ok=True)
            raw=('original verifier-test receipt bytes '+name).encode();path.write_bytes(raw)
            row[key]=hashlib.sha256(raw).hexdigest()
            if path.name in CHECKPOINTS:row['native_checkpoint_reads'][path.name]['compressed_bytes']=len(raw)
        profile='pack-no-cities-no-transport-society-legacy-city-provider-no-tacz'
        prefix='addon/src/main/java/com/huntersandgates/'
        sources=set(shared.MANIFEST_SOURCES)|{
            'addon/gradle.properties',prefix+'equipment/UniqueAegisService.java',
            prefix+'society/commerce/NpcAegisEscrow.java',prefix+'society/commerce/CommerceService.java',
            prefix+'society/mixin/AegisNativePartyWitnessMixin.java',
            'addon/src/main/resources/huntersgates.society.mixins.json',
            'addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java',
        }
        compiled_prefix='addon/build/classes/java/gameTest-'+profile+'/com/huntersandgates/test/'
        compiled={
            'addon/build/classes/java/main/com/huntersandgates/equipment/NativeAegisDiscovery.class',
            'addon/build/classes/java/main/com/huntersandgates/society/mixin/AegisNativePartyWitnessMixin.class',
            compiled_prefix+'NativeSocietyGodAcquisitionGameTests.class',
            compiled_prefix+'NativeSocietyNpcAegisAcquisitionGameTests.class',
            compiled_prefix+'mixin/DiagnosticGameTestFilterMixin.class',
        }
        manifest={'schema':1,'fresh_world_run':row['fresh_world_run'],'runtime_profile':profile,
                  'source_files':{path:hashlib.sha256(path.encode()).hexdigest() for path in sources},
                  'compiled_files':{path:hashlib.sha256(path.encode()).hexdigest() for path in compiled}}
        (directory/'npc-aegis-acquisition-evidence.json').write_text(json.dumps(row))
        (directory/'npc-aegis-acquisition-source.json').write_text(json.dumps(manifest))
        return manifest

    def test_complete_native_journey_accepts(self):
        row = original_evidence()
        self.assertEqual(verify_evidence(row), row)

    def test_originally_disabled_helper_restores_true_instead_of_enabling_ai(self):
        row = original_evidence()
        helper = row["nonwinning_helper_ai"]["records"][0]
        helper.update(prior_no_ai=True, after_restore_no_ai=True)
        self.assertEqual(verify_evidence(row), row)
        helper["after_restore_no_ai"] = False
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_native_selected_canonical_population_helper_is_disclosed_without_replacement(self):
        row = original_evidence()
        helper = row["nonwinning_helper_ai"]["records"][0]
        helper["profile_created_by_fixture"] = False
        self.assertEqual(verify_evidence(row), row)
        for invalid in (None, 0, "false"):
            helper["profile_created_by_fixture"] = invalid
            with self.subTest(invalid=invalid), self.assertRaises(ValueError): verify_evidence(row)

    def test_unavailable_or_changed_originals_are_observed_without_an_ai_write(self):
        for key, result in (("same_loaded_original", "original_unavailable"),
                            ("canonical_profile", "canonical_identity_changed"),
                            ("original_party", "canonical_identity_changed"),
                            ("unique_original_roster_row", "canonical_identity_changed")):
            with self.subTest(key=key):
                row = original_evidence()
                helper = row["nonwinning_helper_ai"]["records"][0]
                helper.update({key: False, "result": result, "after_restore_no_ai": True})
                self.assertEqual(verify_evidence(row), row)
                helper["after_restore_no_ai"] = False
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_restoration_requires_declared_boss_scope_and_the_original_death_boundary(self):
        for changed in ({"pause_scope": "always_paused"}, {"restoration_policy": "enable_all_helpers"},
                        {"captured_elapsed_ticks": 121}, {"captured_elapsed_ticks": True},
                        {"verified_death_elapsed_ticks": 120}, {"verified_death_elapsed_ticks": 800},
                        {"restored_elapsed_ticks": 700}, {"restored_elapsed_ticks": 801},
                        {"original_party": original_evidence()["instance"]}):
            with self.subTest(changed=changed):
                row = original_evidence()
                row["nonwinning_helper_ai"].update(changed)
                with self.assertRaises(ValueError): verify_evidence(row)
        row = original_evidence()
        del row["nonwinning_helper_ai"]
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_seven_original_identity_records_cannot_omit_duplicate_or_substitute_actors(self):
        for size in (0, 6, 8):
            row = original_evidence()
            records = row["nonwinning_helper_ai"]["records"]
            row["nonwinning_helper_ai"]["records"] = (records + [copy.deepcopy(records[0])])[:size]
            with self.subTest(size=size), self.assertRaises(ValueError): verify_evidence(row)
        for key in ("body", "profile"):
            for substitute in ("npc_raid_body", "npc_profile", "native_player_participant", "boss", "original_core_drop"):
                row = original_evidence()
                row["nonwinning_helper_ai"]["records"][0][key] = row[substitute]
                with self.subTest(key=key, substitute=substitute), self.assertRaises(ValueError): verify_evidence(row)
            row = original_evidence()
            records = row["nonwinning_helper_ai"]["records"]
            records[1][key] = records[0][key]
            with self.subTest(duplicate=key), self.assertRaises(ValueError): verify_evidence(row)

    def test_restoration_rejects_unproved_identity_and_prior_state_changes(self):
        for changed in ({"alive": False}, {"same_loaded_original": False}, {"canonical_profile": False},
                        {"original_party": False}, {"unique_original_roster_row": False},
                        {"prior_no_ai": True}, {"before_restore_no_ai": False}, {"after_restore_no_ai": True},
                        {"same_loaded_original": 1}, {"prior_no_ai": 0}, {"result": "recreated_original"}):
            with self.subTest(changed=changed):
                row = original_evidence()
                row["nonwinning_helper_ai"]["records"][0].update(changed)
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_retired_control_body_cannot_be_restored_replaced_or_omitted(self):
        row = original_evidence()
        retired = row["nonwinning_helper_ai"]["records"][-1]
        retired.update(alive=True, same_loaded_original=True, before_restore_no_ai=True, result="restored_original_state")
        with self.assertRaises(ValueError): verify_evidence(row)
        row = original_evidence()
        row["nonwinning_helper_ai"]["retired_control_body"] = str(uuid.uuid4())
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_an_all_skipped_receipt_cannot_claim_actual_state_restoration(self):
        row = original_evidence()
        for helper in row["nonwinning_helper_ai"]["records"][:-1]:
            helper.update(same_loaded_original=False, result="original_unavailable", after_restore_no_ai=True)
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_bounded_geometry_waits_disclose_only_observed_native_recoveries(self):
        row = observed_geometry_wait()
        self.assertEqual(verify_evidence(row), row)
        row.update(npc_melee_geometry_recoveries=0, first_melee_geometry_recovery_elapsed_ticks=-1)
        self.assertEqual(verify_evidence(row), row)
        # An encounter with no missing geometry keeps an explicitly empty receipt.
        self.assertEqual(verify_evidence(original_evidence()), original_evidence())

    def test_geometry_waits_cannot_widen_bounds_or_substitute_original_observations(self):
        for changed in ({"npc_melee_geometry_policy":"force boss movement"},
                        {"native_combat_tick_limit":10_001}, {"native_npc_attack_limit":401},
                        {"npc_melee_geometry_unavailable_observations":True},
                        {"npc_melee_geometry_unavailable_observations":10_001},
                        {"npc_melee_geometry_recoveries":4}, {"first_unavailable_melee_geometry":{}},
                        {"first_melee_geometry_recovery_elapsed_ticks":300},
                        {"first_melee_geometry_recovery_elapsed_ticks":1601}):
            with self.subTest(changed=changed):
                row=observed_geometry_wait();row.update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"npc_body":original_evidence()["npc_profile"]},
                        {"boss":original_evidence()["original_source_gate"]}, {"boss_alive":False},
                        {"boss_no_ai":True}, {"npc_body_loaded":False}, {"native_protected":1},
                        {"altar_open":None}, {"elapsed_ticks":119}, {"combat_elapsed_ticks":10_000},
                        {"boss_position":[0.0,float("nan"),0.0]}, {"boss_eye":[1.0,2.0]},
                        {"lair_min":[4341,90,4080]}, {"npc_eye_height":0}, {"candidates":{}}):
            with self.subTest(snapshot=changed):
                row=observed_geometry_wait();row["first_unavailable_melee_geometry"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for key,value in (("npc_positions",25),("candidate_pairs",1),("npc_eye_ray_blocked",9),
                          ("player_collision",12),("npc_outside_room",-1)):
            with self.subTest(counter=key,value=value):
                row=observed_geometry_wait();row["first_unavailable_melee_geometry"]["candidates"][key]=value
                with self.assertRaises(ValueError):verify_evidence(row)
        for row in (original_evidence(), observed_geometry_wait()):
            row["npc_melee_geometry_recoveries"]=0
            row["first_melee_geometry_recovery_elapsed_ticks"]=303
            with self.assertRaises(ValueError):verify_evidence(row)
        row=original_evidence();row["first_unavailable_melee_geometry"]=observed_geometry_wait()["first_unavailable_melee_geometry"]
        with self.assertRaises(ValueError):verify_evidence(row)

    def test_altar_waits_accept_only_observed_search_recoveries(self):
        row = observed_altar_geometry_wait()
        self.assertEqual(verify_evidence(row), row)
        # Real native phase/window progress can finish the journey without
        # another successful search; no same-altar continuation is fabricated.
        row.update(npc_altar_geometry_recoveries=0, first_altar_geometry_recovery_elapsed_ticks=-1)
        self.assertEqual(verify_evidence(row), row)
        self.assertEqual(verify_evidence(original_evidence()), original_evidence())
        row=observed_altar_geometry_wait()
        row.update(npc_altar_geometry_unavailable_observations=1, npc_altar_geometry_recoveries=0,
                   first_altar_geometry_recovery_elapsed_ticks=-1)
        row["first_unavailable_altar_geometry"]["combat_elapsed_ticks"]=9_999
        row["first_unavailable_altar_geometry"]["elapsed_ticks"]=10_100
        row.update(core_pickup_elapsed_ticks=10_101, native_elapsed_ticks=10_200)
        self.assertEqual(verify_evidence(row), row)

    def test_altar_receipt_fields_are_mandatory_even_without_a_wait(self):
        fields=("npc_altar_geometry_policy", "npc_altar_geometry_unavailable_observations",
                "npc_altar_geometry_recoveries", "first_unavailable_altar_geometry",
                "first_altar_geometry_recovery_elapsed_ticks")
        for factory in (original_evidence, observed_altar_geometry_wait):
            for key in fields:
                with self.subTest(factory=factory.__name__, missing=key):
                    row=factory();row.pop(key)
                    with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"npc_altar_geometry_recoveries":1},
                        {"first_altar_geometry_recovery_elapsed_ticks":306},
                        {"first_unavailable_altar_geometry":observed_altar_geometry_wait()["first_unavailable_altar_geometry"]}):
            with self.subTest(changed=changed):
                row=original_evidence();row.update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)

    def test_altar_waits_cannot_expand_original_budget_or_invent_recovery_time(self):
        for changed in ({"npc_altar_geometry_policy":"move original altar"},
                        {"native_combat_tick_limit":10_001}, {"native_npc_attack_limit":401},
                        {"npc_altar_geometry_unavailable_observations":True},
                        {"npc_altar_geometry_unavailable_observations":5_001},
                        {"npc_altar_geometry_unavailable_observations":251},
                        {"npc_altar_geometry_recoveries":4}, {"first_unavailable_altar_geometry":{}},
                        {"first_altar_geometry_recovery_elapsed_ticks":300},
                        {"first_altar_geometry_recovery_elapsed_ticks":301},
                        {"first_altar_geometry_recovery_elapsed_ticks":800},
                        {"first_altar_geometry_recovery_elapsed_ticks":1601},
                        {"npc_altar_geometry_recoveries":0, "first_altar_geometry_recovery_elapsed_ticks":306}):
            with self.subTest(changed=changed):
                row=observed_altar_geometry_wait();row.update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"elapsed_ticks":119}, {"elapsed_ticks":800},
                        {"combat_elapsed_ticks":10_000}, {"combat_elapsed_ticks":301}):
            with self.subTest(snapshot=changed):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        row=observed_altar_geometry_wait()
        row.update(core_pickup_elapsed_ticks=10_101, native_elapsed_ticks=10_200,
                   first_altar_geometry_recovery_elapsed_ticks=10_100)
        row["first_unavailable_altar_geometry"].update(elapsed_ticks=10_098, combat_elapsed_ticks=9_998)
        with self.assertRaises(ValueError):verify_evidence(row)

    def test_altar_snapshot_keeps_original_live_native_identities_and_window(self):
        first=observed_altar_geometry_wait()["first_unavailable_altar_geometry"]
        for key in first:
            with self.subTest(missing=key):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"].pop(key)
                with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"instance":original_evidence()["original_source_gate"]},
                        {"npc_body":original_evidence()["npc_profile"]},
                        {"player":original_evidence()["native_returning_presence"]},
                        {"boss":original_evidence()["original_source_gate"]},
                        {"altar":original_evidence()["boss"]}, {"altar":"replacement"},
                        {"altar_count":0}, {"altar_count":5}, {"altar_index":-1}, {"altar_index":4},
                        {"original_altar":False}, {"altar_loaded":False}, {"altar_removed":True},
                        {"boss_alive":False}, {"boss_no_ai":True}, {"npc_body_loaded":False},
                        {"altar_open":True}, {"native_window_ticks_left":1},
                        {"player_pose":""}, {"npc_eye_height":0}, {"player_eye_height":float("inf")}):
            with self.subTest(snapshot=changed):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)

    def test_altar_candidate_geometry_is_finite_and_all_27_buckets_close(self):
        first=observed_altar_geometry_wait()["first_unavailable_altar_geometry"]
        for key in ("npc_position", "player_position", "boss_position", "altar_position",
                    "npc_eye", "player_eye", "boss_eye", "altar_eye", "lair_min", "lair_max",
                    "npc_bounds", "player_bounds", "boss_bounds", "altar_bounds"):
            for value in ([], [0, 1], [float("nan")] * len(first[key]), [True] * len(first[key])):
                with self.subTest(key=key,value=value):
                    row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"][key]=value
                    with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"player_bounds":[1,2,3,1,2,3]}, {"altar_bounds":[2,2,2,1,1,1]},
                        {"lair_min":[4103,96,4246]}, {"lair_min":[4072.0,96,4246]}):
            with self.subTest(snapshot=changed):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for key,value in (("positions",28), ("outside_room",-1), ("outside_eye_reach",True),
                          ("player_collision",8), ("eye_ray_blocked",10), ("clear",1), ("invented_bucket",0)):
            with self.subTest(counter=key,value=value):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"]["candidates"][key]=value
                with self.assertRaises(ValueError):verify_evidence(row)
        row=observed_altar_geometry_wait()
        row["first_unavailable_altar_geometry"]["candidates"].update(eye_ray_blocked=10, clear=1)
        with self.assertRaises(ValueError):verify_evidence(row)

    def test_every_native_and_negative_observation_is_required(self):
        for flag in FLAGS:
            with self.subTest(flag=flag):
                row = original_evidence()
                row[flag] = False
                with self.assertRaises(ValueError):
                    verify_evidence(row)

    def test_reward_and_custody_identity_cannot_be_substituted(self):
        for changed in (
            {"npc_system_or_god_access_granted": True}, {"seven_elapsed_gameplay_days": True},
            {"native_resale_cycle_threshold": 1}, {"native_cycle_after": 3}, {"npc_rank": "God"},
            {"fixture_loaded_chunks": 0}, {"fixture_loaded_chunks": 17},
            {"peak_fixture_loaded_chunks": 17}, {"peak_fixture_loaded_chunks": 11},
            {"original_helper_entry_chunks": 5}, {"navigation_tickets_released": -1},
            {"controlled_navigation_steps": 0}, {"maximum_player_navigation_step": 10.0},
            {"helper_survival_control": ""}, {"helper_survival_interventions": 0}, {"helper_survival_damage_types": []},
            {"helper_survival_damage_types": ["mob", "mob"]},
            {"gate_unload_elapsed_ticks": 0}, {"core_pickup_elapsed_ticks": 120},
            {"actual_death_events": 0}, {"actual_drop_events": 2}, {"actual_death_events": True},
            {"native_npc_refusals": 0}, {"actual_player_altar_strikes": 0}, {"native_npc_damage_hits": 0},
            {"native_npc_damage": 0.0}, {"native_npc_damage": float("nan")},
            {"actual_funded_frame_price": 0}, {"final_revision": 2}, {"native_elapsed_ticks": 16_001},
            {"scope": "native_god_acquisition"}, {"world_directory": "gametest-world"}, {"encounter": ""},
            {"inventory_sha256": ""}, {"unique_ledger_sha256": "old-original"},
            {"funded_escrow_sha256": ""}, {"restored_escrow_sha256": ""}, {"npc_ledger_checkpoint_sha256": ""},
        ):
            with self.subTest(changed=changed):
                row = original_evidence()
                row.update(changed)
                with self.assertRaises(ValueError):
                    verify_evidence(row)

        for target, source in (("discovery_finder", "native_player_participant"), ("final_owner", "npc_profile"),
                               ("npc_raid_body", "npc_profile"), ("native_returning_presence", "npc_raid_body"),
                               ("original_core_drop", "original_frame_lot")):
            with self.subTest(target=target):
                row = copy.deepcopy(original_evidence())
                row[target] = row[source]
                with self.assertRaises(ValueError):
                    verify_evidence(row)

    def test_each_intermediate_native_file_must_retain_its_original_bytes(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)/WORLD;self.complete_receipt(directory)
            result,files=verify_run(directory)
            self.assertEqual((result['expected'],result['passed'],len(files)),(1,1,9))
            for name in ('npc-aegis-funded-escrow.nbt','npc-aegis-restored-escrow.nbt','npc-aegis-restored-ledger.dat'):
                with self.subTest(name=name):
                    path=directory/name;original=path.read_bytes();path.unlink()
                    with self.assertRaises(ValueError):verify_run(directory)
                    path.write_bytes(b'substituted checkpoint bytes')
                    with self.assertRaises(ValueError):verify_run(directory)
                    path.write_bytes(original)
            self.assertEqual(verify_run(directory)[0]['passed'],1)

    def test_controlled_recovery_requires_actual_injury_and_native_finite_duration(self):
        for injury_days in (0,1,7):
            row=original_evidence()
            row.update(native_return_injured=True,native_return_injury_days=injury_days,
                       native_return_recovery_cycles=max(1,injury_days),native_recovery_cycle_after=1+max(1,injury_days),
                       native_frame_listing_cycle=1+max(1,injury_days))
            self.assertEqual(verify_evidence(row),row)
        for changed in ({"native_return_injured":1},{"native_return_injury_days":1},
                        {"native_return_recovery_cycles":1},{"native_return_recovery_owner":"direct injury reset"},
                        {"native_return_injured":True,"native_return_injury_days":8,"native_return_recovery_cycles":8},
                        {"native_recovery_cycle_after":2},{"native_frame_listing_cycle":0},
                        {"native_recovery_cycle_before":0}):
            with self.subTest(changed=changed):
                row=original_evidence();row.update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)

    def test_full_native_checkpoint_read_limits_and_original_size_are_mandatory(self):
        for changed in ({"native_checkpoint_file_limit":CHECKPOINT_FILE_LIMIT+1},
                        {"native_checkpoint_nbt_budget":2**63-1},{"native_checkpoint_reads":{}}):
            with self.subTest(changed=changed):
                row=original_evidence();row.update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for name in CHECKPOINTS:
            for key,value in (("compressed_bytes",0),("compressed_bytes",CHECKPOINT_FILE_LIMIT+1),
                              ("nbt_accounted_bytes",CHECKPOINT_NBT_BUDGET+1),("native_hunter_profiles",7)):
                with self.subTest(name=name,key=key,value=value):
                    row=original_evidence();row['native_checkpoint_reads'][name][key]=value
                    with self.assertRaises(ValueError):verify_evidence(row)
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)/WORLD;self.complete_receipt(directory)
            path=directory/'npc-aegis-acquisition-evidence.json';original=json.loads(path.read_text())
            for name in CHECKPOINTS:
                row=copy.deepcopy(original);row['native_checkpoint_reads'][name]['compressed_bytes']+=1
                path.write_text(json.dumps(row))
                with self.assertRaises(ValueError):verify_run(directory)
            path.write_text(json.dumps(original));self.assertEqual(verify_run(directory)[0]['passed'],1)

    def test_native_admission_source_config_and_compiled_witness_cannot_be_omitted(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)/WORLD;manifest=self.complete_receipt(directory)
            target=directory/'npc-aegis-acquisition-source.json'
            for group,path in (
                ('source_files','addon/gradle.properties'),
                ('source_files','addon/src/main/java/com/huntersandgates/society/mixin/AegisNativePartyWitnessMixin.java'),
                ('source_files','addon/src/main/resources/huntersgates.society.mixins.json'),
                ('compiled_files','addon/build/classes/java/main/com/huntersandgates/society/mixin/AegisNativePartyWitnessMixin.class'),
            ):
                with self.subTest(group=group,path=path):
                    incomplete=copy.deepcopy(manifest);incomplete[group].pop(path)
                    target.write_text(json.dumps(incomplete))
                    with self.assertRaises(ValueError):verify_run(directory)
            target.write_text(json.dumps(manifest))
            self.assertEqual(verify_run(directory)[0]['passed'],1)

    def test_npc_source_gate_rejects_old_and_other_runtime_profiles(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)/WORLD;manifest=self.complete_receipt(directory)
            target=directory/'npc-aegis-acquisition-source.json'
            self.assertEqual(verify_run(directory)[0]['passed'],1)
            original=manifest['runtime_profile']
            for profile in (
                'pack-no-cities-no-transport-society-no-tacz',
                'pack-no-cities-no-transport-society-city-provider-preview-no-tacz',
                'pack-no-cities-no-transport-society-city-provider-preview-tellus-terrain-no-tacz',
                'pack-no-cities-no-transport-society-legacy-city-provider-currency-candidate-no-tacz',
                'pack-no-cities-no-transport-society-legacy-city-provider-tacz',
                'pack-no-cities-no-transport-no-society-legacy-city-provider-no-tacz',
            ):
                with self.subTest(profile=profile):
                    changed=copy.deepcopy(manifest);changed['runtime_profile']=profile
                    changed['compiled_files']={path.replace('gameTest-'+original+'/', 'gameTest-'+profile+'/'):digest
                                               for path,digest in manifest['compiled_files'].items()}
                    target.write_text(json.dumps(changed))
                    with self.assertRaisesRegex(ValueError,'wrong pinned runtime profile'):
                        verify_run(directory)
            target.write_text(json.dumps(manifest))
            self.assertEqual(verify_run(directory)[0]['passed'],1)


if __name__ == "__main__":
    unittest.main()
