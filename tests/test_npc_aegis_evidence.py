"""Fail-closed receipts for the real NPC first-discovery acceptance path."""
import copy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import uuid

from tools.verify_npc_aegis_acquisition import verify_entrant_target_scope, CHECKPOINTS, CHECKPOINT_FILE_LIMIT, CHECKPOINT_NBT_BUDGET, FLAGS, TEST, WORLD, verify_evidence, verify_run, shared
from tools.verify_npc_core_pickup import verify_core_pickup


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
               npc_altar_geometry_policy="original_native_body_pick_and_bounded_ordinary_navigation",
               npc_altar_geometry_unavailable_observations=0, npc_altar_geometry_recoveries=0,
               first_unavailable_altar_geometry={}, first_altar_geometry_recovery_elapsed_ticks=-1,
               npc_altar_stand_off_moves=0, maximum_altar_player_stand_off_step=0,
               maximum_altar_finder_stand_off_step=0, first_altar_stand_off={}, last_altar_stand_off={},
               native_combat_tick_limit=10_000, native_npc_attack_limit=400,
               boss_initial_health=4000.0, native_npc_damage=4000.0, encounter="boss_0", marker="lair/boss",
               inventory_sha256="a" * 64, unique_ledger_sha256="b" * 64,
               funded_escrow_sha256="c" * 64, restored_escrow_sha256="d" * 64, npc_ledger_checkpoint_sha256="e" * 64)
    names = ("fresh_world_run", "native_player_participant", "npc_profile", "npc_raid_body", "native_returning_presence",
             "instance", "boss", "original_source_gate", "original_core_drop", "original_frame_lot", "actual_replacement_original", "unique_identity")
    row.update({name: str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/" + name)) for name in names})
    row.update(discovery_finder=row["npc_profile"], final_owner=row["native_player_participant"])
    row["native_altar_defense"] = {
        "schema": 1, "scope": "original_native_stationary_altar_defense", "fresh_world_run": row["fresh_world_run"],
        "full_acceptance": False, "source_commit": "a" * 40, "native_combat_tick_limit": 10_000, "native_cinematic_wait_ticks": 0,
        "attempts": 0, "completed_invariant_checks": 0, "native_damage_hits": 0, "native_damage": 0,
        "first_attack": {}, "last_attack": {},
        "reward_ledger_checks": 0, "native_normal_deaths": 0,
        "first_native_normal_death": {}, "last_native_normal_death": {},
        "discovery_encounter_controls": {
            "scope": "read_only_original_native_authorization", "instance": row["instance"], "boss": row["boss"],
            "boss_encounter": "boss_0", "boss_native_role": True,
            "boss_player_authorized": True, "boss_npc_authorized": True,
            "normal": str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/normal")),
            "normal_encounter": "lair_adds", "normal_marker": "lair_0_0", "normal_native_role": False,
            "normal_player_authorized": False, "normal_npc_authorized": False, "reward_ledgers_unchanged": True,
        },
    }
    return row


def original_core_collection(row, *, combat=True):
    """Synthetic reader controls, not a claimed native pickup."""
    body, finder, drop = (row[key] for key in ("npc_raid_body", "npc_profile", "original_core_drop"))
    target = {"present":False}
    if combat:
        target = {"present":True, "id":str(uuid.uuid5(uuid.NAMESPACE_URL, "native-pickup-target")),
                  "type":"entity.slrdungeons.first_draft", "alive":True, "removed":False,
                  "health":250.0, "maximum_health":5000.0, "position":[2.0,98.0,3.0]}
    native = {"body":body, "position":[1.0,98.0,2.0], "motion":[.1,0.0,.1], "pose":"STANDING",
              "yaw":20.0, "pitch":0.0, "no_ai":False, "alive":True, "removed":False,
              "health":1000.0, "maximum_health":1000.0, "absorption":0.0, "target":target,
              "navigation":{"done":False, "stuck":False, "has_path":True, "nodes":3, "next_node":1,
                            "can_reach":True, "distance_to_target":0.0, "target":[2,98,3]}}
    comparison = {"before":native, "after":copy.deepcopy(native), "same_target_object":True,
                  "same_navigation_object":True, "same_path_object":True, "unchanged":True}
    pickup = {"schema":1, "scope":"actual_production_original_core_transfer", "game_time":1000,
              "body":body, "finder":finder, "original_drop":drop, "combat_target_alive":combat,
              "collector_returned":True, "snapshot_reads_do_not_replay_authority":True, "navigation_move_calls":0,
              "body_state":comparison,
              "production_guards":{"pickup_delay":False, "distance_squared":1.0, "line_of_sight":True,
                                   "identity":True, "owner_returns":[finder,finder]},
              "drop_before":{"id":drop, "position":[2.0,98.0,2.0], "removed":False, "alive":True,
                             "count":1, "item":"huntersgates:aegis_core", "exact_loaded_entity":True, "original_lot_present":False},
              "drop_after":{"id":drop, "position":[2.0,98.0,2.0], "removed":True, "alive":False,
                            "count":0, "item":"minecraft:air"}, "lots_before":3, "lots_after":4,
              "lot":{"present":True, "id":drop, "owner_kind":"HUNTER", "owner":finder, "status":"STORED",
                     "count":1, "exact_original_stack":True, "exact_original_encoding":True},
              "replay":{"scope":"removed_original_refusal_check", "accepted":False, "body_unchanged":True,
                        "drop_unchanged":True, "lots_before":4, "lots_after":4, "commerce_changes_before":30,
                        "commerce_changes_after":30, "same_original_lot":True}}
    wait = {"game_time":980, "distance_squared":9.0, "navigation_move_calls":0, "preserved":True,
            "body":copy.deepcopy(comparison)} if combat else {}
    return {"schema":1, "scope":"original-native-npc-aegis-phase0-collection", "source_commit":"a"*40,
            "body":body, "finder":finder, "original_drop":drop, "observation_errors":0, "collected":True,
            "byte_limit":65536, "original_escrow_tick_calls":14, "native_post_hook_calls":280,
            "call_counts":{"collectCore:true":1}, "pickup":pickup, "combat_navigation_waits":int(combat),
            "combat_navigation_failures":0, "first_combat_navigation_wait":wait,
            "last_combat_navigation_wait":copy.deepcopy(wait)}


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
    scans, blocked = [], []
    for index in range(4):
        altar = str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/original-altar/" + str(index)))
        scans.append({"altar":altar, "altar_index":index, "ready":True,
                      "candidates":{"positions":49, "outside_native_reach":9, "unclear_candidate":16,
                                    "unclear_swept_path":22, "native_pick_blocked":2, "ray_pairs":4, "selectable":0}})
        for aim in ("nearest_inset_body_point", "body_center"):
            blocked.append({"altar":altar, "altar_index":index, "candidate":[4099.2,97.38,4261.5],
                            "aim_mode":aim, "eye":[4099.2,99.0,4261.5], "end":[4102.2,99.0,4261.5], "range":3.0,
                            "block_type":"BLOCK", "block_hit":[4100.0,99.0,4261.5],
                            "block_position":[4100,99,4261], "block_face":"WEST", "block_inside":False,
                            "native_entity_hit":False, "selected_original_altar":False})
    row.update(npc_altar_geometry_unavailable_observations=3, npc_altar_geometry_recoveries=1,
               first_altar_geometry_recovery_elapsed_ticks=306,
               first_unavailable_altar_geometry={
                   "elapsed_ticks":300, "combat_elapsed_ticks":100,
                   "instance":row["instance"], "npc_body":row["npc_raid_body"],
                   "player":row["native_player_participant"], "boss":row["boss"],
                   "altar":scans[1]["altar"], "altar_index":1, "altar_count":4,
                   "original_altar":True, "altar_loaded":True, "altar_removed":False,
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
                   "selection_policy":"original_native_body_pick_and_bounded_ordinary_navigation",
                   "native_player_range":3.0, "original_capped_range":3.0,
                   "live_altar_count":4, "ready_altar_count":4, "altar_scans":scans,
                   "candidates":{"positions_per_altar_max":49, "positions":196, "unready_altars":0,
                                 "outside_native_reach":36, "unclear_candidate":64, "unclear_swept_path":88,
                                 "native_pick_blocked":8, "ray_pairs":16, "ray_pairs_max":392, "selectable":0},
                   "first_blocked_native_returns":blocked,
               })
    return row


def observed_altar_stand_off():
    row = observed_altar_geometry_wait()
    step = {"game_time":1200, "move":1, "elapsed_ticks":300, "combat_elapsed_ticks":100,
            "instance":row["instance"], "player":row["native_player_participant"],
            "npc_body":row["npc_raid_body"], "boss":row["boss"],
            "player_before":[4099.0,98.0,4260.0], "player_after":[4095.0,98.0,4260.0],
            "finder_before":[4100.0,98.0,4260.0], "finder_after":[4095.0,98.0,4260.0],
            "player_displacement":4.0, "finder_displacement":5.0, "player_step_cap":4,
            "finder_step_claimed_to_obey_player_cap":False,
            "altar_distance_score_before":10.0, "altar_distance_score_after":50.0,
            "boss_position":[4102.0,97.0,4261.0], "boss_alive":True,
            "native_window_open":False, "ticket_count":12}
    row.update(npc_altar_stand_off_moves=1, maximum_altar_player_stand_off_step=4.0,
               maximum_altar_finder_stand_off_step=5.0,
               first_altar_stand_off=step, last_altar_stand_off=copy.deepcopy(step))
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
        profile='pack-no-cities-no-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz'
        prefix='addon/src/main/java/com/huntersandgates/'
        sources=set(shared.MANIFEST_SOURCES)|{
            'addon/gradle.properties',prefix+'equipment/UniqueAegisService.java',
            prefix+'society/commerce/NpcAegisEscrow.java',prefix+'society/commerce/CommerceService.java',
            prefix+'society/mixin/AegisNativePartyWitnessMixin.java',
            'addon/src/main/resources/huntersgates.society.mixins.json',
            'addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java',
            'addon/src/gameTest/java/com/huntersandgates/test/NpcCorePickupCheck.java',
            'addon/src/gameTest/java/com/huntersandgates/test/NpcCoreCollectionObservation.java',
            'addon/src/gameTest/java/com/huntersandgates/test/mixin/NpcCoreEscrowObservationMixin.java',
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
        (directory/'npc-core-collection-observation.json').write_text(json.dumps(original_core_collection(row)))
        (directory/'npc-aegis-acquisition-source.json').write_text(json.dumps(manifest))
        return manifest

    def test_complete_native_journey_accepts(self):
        row = original_evidence()
        self.assertEqual(verify_evidence(row), row)

    def test_native_core_pickup_accepts_combat_and_ordinary_idle_without_fabricating_combat(self):
        row = original_evidence()
        combat = original_core_collection(row)
        self.assertTrue(verify_core_pickup(combat, row, require_combat=True, source_commit="a"*40))
        idle = original_core_collection(row, combat=False)
        self.assertFalse(verify_core_pickup(idle, row))
        with self.assertRaises(ValueError):
            verify_core_pickup(idle, row, require_combat=True)
        with self.assertRaises(ValueError):
            verify_core_pickup(combat, row, source_commit="b"*40)

    def test_native_core_pickup_refuses_widened_geometry_delay_or_ownership(self):
        row = original_evidence()
        for key, bad in (("pickup_delay",True), ("distance_squared",4.00001), ("distance_squared",float("nan")),
                         ("line_of_sight",False), ("identity",False), ("owner_returns",[]),
                         ("owner_returns",[row["npc_profile"],row["native_player_participant"]])):
            document = original_core_collection(row);document["pickup"]["production_guards"][key] = bad
            with self.subTest(key=key,bad=bad), self.assertRaises(ValueError):
                verify_core_pickup(document,row)
        document = original_core_collection(row);document["pickup"]["drop_before"]["position"][0] += .1
        with self.assertRaises(ValueError):verify_core_pickup(document,row)

    def test_native_core_pickup_refuses_any_target_ai_navigation_motion_or_health_change(self):
        row = original_evidence()
        for key,bad in (("no_ai",True),("health",999.0),("position",[1.01,98.0,2.0]),("motion",[0.0,0.0,0.0]),
                        ("target",{"present":False}),("navigation",{"has_path":False})):
            document=original_core_collection(row);document["pickup"]["body_state"]["after"][key]=bad
            with self.subTest(key=key),self.assertRaises(ValueError):verify_core_pickup(document,row)
        for key in ("same_target_object","same_navigation_object","same_path_object","unchanged"):
            document=original_core_collection(row);document["pickup"]["body_state"][key]=False
            with self.subTest(key=key),self.assertRaises(ValueError):verify_core_pickup(document,row)
        document=original_core_collection(row);document["pickup"]["navigation_move_calls"]=1
        with self.assertRaises(ValueError):verify_core_pickup(document,row)

    def test_native_core_pickup_refuses_duplicate_originals_wrong_lots_or_mutating_replay(self):
        row=original_evidence()
        changes=(("drop_before","original_lot_present",True),("drop_before","exact_loaded_entity",False),
                 ("drop_before","id",row["boss"]),("drop_after","count",1),("drop_after","removed",False),
                 ("lot","owner",row["native_player_participant"]),("lot","count",2),
                 ("lot","exact_original_stack",False),("lot","exact_original_encoding",False),
                 ("replay","accepted",True),("replay","body_unchanged",False),("replay","same_original_lot",False),
                 ("replay","lots_after",5),("replay","commerce_changes_after",31))
        for section,key,bad in changes:
            document=original_core_collection(row);document["pickup"][section][key]=bad
            with self.subTest(section=section,key=key),self.assertRaises(ValueError):verify_core_pickup(document,row)
        document=original_core_collection(row);document["pickup"]["lots_after"]=5
        with self.assertRaises(ValueError):verify_core_pickup(document,row)

    def test_distant_combat_navigation_must_remain_native_in_every_observed_wait(self):
        row=original_evidence()
        for key,bad in (("distance_squared",4.0),("navigation_move_calls",1),("preserved",False)):
            document=original_core_collection(row);document["last_combat_navigation_wait"][key]=bad
            with self.subTest(key=key),self.assertRaises(ValueError):verify_core_pickup(document,row)
        document=original_core_collection(row);document["combat_navigation_failures"]=1
        with self.assertRaises(ValueError):verify_core_pickup(document,row)
        document=original_core_collection(row);document["last_combat_navigation_wait"]["body"]["after"]["no_ai"]=True
        with self.assertRaises(ValueError):verify_core_pickup(document,row)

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
                "first_altar_geometry_recovery_elapsed_ticks", "npc_altar_stand_off_moves",
                "maximum_altar_player_stand_off_step", "maximum_altar_finder_stand_off_step",
                "first_altar_stand_off", "last_altar_stand_off")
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

    def test_altar_candidate_geometry_is_finite_and_complete_scan_buckets_close(self):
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
        for key,value in (("positions",197), ("outside_native_reach",-1), ("unclear_candidate",True),
                          ("unclear_swept_path",87), ("native_pick_blocked",7), ("selectable",1),
                          ("ray_pairs",15), ("ray_pairs",394), ("positions_per_altar_max",50),
                          ("ray_pairs_max",393), ("invented_bucket",0)):
            with self.subTest(counter=key,value=value):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"]["candidates"][key]=value
                with self.assertRaises(ValueError):verify_evidence(row)


    def test_altar_scan_cannot_borrow_another_altar_counts_or_forge_rays(self):
        # Whole-scan totals still match after this swap; each original altar
        # must nevertheless account for its own positions.
        row=observed_altar_geometry_wait();scans=row["first_unavailable_altar_geometry"]["altar_scans"]
        scans[0]["candidates"]["outside_native_reach"] += 1
        scans[1]["candidates"]["outside_native_reach"] -= 1
        with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"ready":False}, {"ready":1}, {"altar_index":1},
                        {"altar":original_evidence()["boss"]}):
            with self.subTest(scan=changed):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"]["altar_scans"][0].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        row=observed_altar_geometry_wait();first=row["first_unavailable_altar_geometry"]
        first["altar_scans"][0]["candidates"]["ray_pairs"] += 2
        first["candidates"]["ray_pairs"] += 2
        with self.assertRaises(ValueError):verify_evidence(row)
        # Maximum legal search: four originals, 49 rejected positions each,
        # both actual body aims for each position. No budget extension.
        row=observed_altar_geometry_wait();first=row["first_unavailable_altar_geometry"]
        for scan in first["altar_scans"]:
            scan["candidates"].update(outside_native_reach=0, unclear_candidate=0, unclear_swept_path=0,
                                      native_pick_blocked=49, ray_pairs=98)
        first["candidates"].update(outside_native_reach=0, unclear_candidate=0, unclear_swept_path=0,
                                   native_pick_blocked=196, ray_pairs=392)
        self.assertEqual(verify_evidence(row), row)
        for changed in ({"ray_pairs":394}, {"positions":245}, {"ray_pairs_max":490}):
            with self.subTest(over_budget=changed):
                invalid=copy.deepcopy(row);invalid["first_unavailable_altar_geometry"]["candidates"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(invalid)

    def test_unready_original_altar_cannot_invent_candidate_or_ray_work(self):
        row=observed_altar_geometry_wait();first=row["first_unavailable_altar_geometry"]
        removed=first["altar_scans"][0]["candidates"].copy()
        first["altar_scans"][0]["ready"]=False
        first["altar_scans"][0]["candidates"]={key:0 for key in removed}
        first["ready_altar_count"]=3;first["candidates"]["unready_altars"]=1
        for key,value in removed.items():first["candidates"][key]-=value
        first["first_blocked_native_returns"]=[sample for sample in first["first_blocked_native_returns"] if sample["altar_index"] != 0]
        self.assertEqual(verify_evidence(row), row)
        first["altar_scans"][0]["candidates"]["ray_pairs"]=2
        with self.assertRaises(ValueError):verify_evidence(row)

    def test_altar_policy_and_native_body_reach_are_not_substitutable(self):
        for policy in ("recheck_native_geometry_within_original_combat_budget", "eye_point", ""):
            for target in ("row", "first"):
                with self.subTest(policy=policy,target=target):
                    row=observed_altar_geometry_wait()
                    if target == "row":row["npc_altar_geometry_policy"]=policy
                    else:row["first_unavailable_altar_geometry"]["selection_policy"]=policy
                    with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"original_capped_range":3.01}, {"native_player_range":2.5},
                        {"native_player_range":4.0, "original_capped_range":4.0},
                        {"original_capped_range":float("inf")}, {"native_player_range":0},
                        {"original_capped_range":True}, {"live_altar_count":5},
                        {"ready_altar_count":3}, {"altar_scans":[]}):
            with self.subTest(changed=changed):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        row=observed_altar_geometry_wait()
        row["first_unavailable_altar_geometry"]["native_player_range"]=4.0
        self.assertEqual(verify_evidence(row), row)  # Still capped at the original three metres.

    def test_bounded_native_pick_returns_cannot_hide_selected_or_out_of_ray_results(self):
        for changed in ({"selected_original_altar":True}, {"range":3.01},
                        {"altar":original_evidence()["boss"]}, {"altar_index":4},
                        {"aim_mode":"invented"}, {"block_type":"ENTITY"}, {"block_face":"SIDE"},
                        {"block_inside":1}, {"block_position":[4100.0,99,4261]},
                        {"block_hit":[4100.0,100.0,4261.5]}, {"end":[4103.2,99.0,4261.5]},
                        {"eye":[4099.2,100.0,4261.5]}, {"native_entity_hit":1},
                        {"hit_entity":original_evidence()["boss"]}):
            with self.subTest(returned=changed):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"]["first_blocked_native_returns"][0].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for action in ("omit", "duplicate", "wrong_second_aim"):
            with self.subTest(action=action):
                row=observed_altar_geometry_wait();samples=row["first_unavailable_altar_geometry"]["first_blocked_native_returns"]
                if action == "omit":samples.pop()
                elif action == "duplicate":samples.append(copy.deepcopy(samples[0]))
                else:samples[1]["aim_mode"]=samples[0]["aim_mode"]
                with self.assertRaises(ValueError):verify_evidence(row)
        # A real nearer entity can block an otherwise unobstructed block ray.
        row=observed_altar_geometry_wait();first=row["first_unavailable_altar_geometry"]
        sample=first["first_blocked_native_returns"][0]
        sample.update(block_type="MISS", block_hit=sample["end"].copy(), block_position=[4102,99,4261],
                      native_entity_hit=True, hit_entity=row["boss"], hit_entity_type="entity.slrdungeons.native_boss",
                      entity_hit_position=[4100.0,99.0,4261.5], hit_entity_bounds=first["boss_bounds"].copy())
        self.assertEqual(verify_evidence(row), row)
        # The same receipt cannot label the selected original altar as blocked.
        sample["hit_entity"]=sample["altar"]
        with self.assertRaises(ValueError):verify_evidence(row)
        sample["hit_entity"]=row["boss"];sample["entity_hit_position"]=[4103.0,99.0,4261.5]
        with self.assertRaises(ValueError):verify_evidence(row)


    def test_coincident_original_native_aim_is_blocked_without_fabricating_a_ray(self):
        row=observed_altar_geometry_wait();first=row["first_unavailable_altar_geometry"]
        # Current candidate eye is the original altar body centre. Both native
        # prospective aims normalize to zero; neither can authorize an attack.
        for sample in first["first_blocked_native_returns"][2:4]:
            sample.update(candidate=[4102.5,97.38,4261.5], eye=[4102.5,99.0,4261.5],
                          end=[4102.5,99.0,4261.5], block_type="MISS", block_hit=[4102.5,99.0,4261.5],
                          block_position=[4102,99,4261], native_entity_hit=True,
                          hit_entity=sample["altar"], hit_entity_type="entity.minecraft.interaction",
                          entity_hit_position=[4102.5,99.0,4261.5], hit_entity_bounds=first["altar_bounds"].copy())
        self.assertEqual(verify_evidence(row), row)
        for changed in ({"block_hit":[4102.6,99.0,4261.5]}, {"entity_hit_position":[4102.6,99.0,4261.5]},
                        {"block_type":"BLOCK"}, {"block_hit":[4102.5000001,99.0,4261.5]},
                        {"selected_original_altar":True}, {"end":[4102.6,99.0,4261.5]}):
            with self.subTest(forged_zero_return=changed):
                invalid=copy.deepcopy(row);invalid["first_unavailable_altar_geometry"]["first_blocked_native_returns"][2].update(changed)
                with self.assertRaises(ValueError):verify_evidence(invalid)

    def test_ordinary_stand_off_keeps_original_player_cap_and_discloses_finder_distance(self):
        row=observed_altar_stand_off()
        self.assertEqual(verify_evidence(row), row)
        self.assertEqual(row["maximum_altar_finder_stand_off_step"], 5.0)
        for changed in ({"npc_altar_stand_off_moves":501}, {"maximum_altar_player_stand_off_step":4.01},
                        {"maximum_altar_finder_stand_off_step":4.0}, {"first_altar_stand_off":{}},
                        {"npc_altar_stand_off_moves":0}, {"maximum_altar_player_stand_off_step":float("nan")}):
            with self.subTest(changed=changed):
                invalid=copy.deepcopy(row);invalid.update(changed)
                with self.assertRaises(ValueError):verify_evidence(invalid)
        for changed in ({"native_window_open":True}, {"boss_alive":False}, {"player_step_cap":5},
                        {"finder_step_claimed_to_obey_player_cap":True}, {"ticket_count":17},
                        {"player_displacement":3.0}, {"finder_displacement":4.0},
                        {"player":row["npc_profile"]}, {"altar_distance_score_after":10.0}):
            with self.subTest(step=changed):
                invalid=copy.deepcopy(row)
                invalid["first_altar_stand_off"].update(changed);invalid["last_altar_stand_off"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(invalid)
        invalid=copy.deepcopy(row);invalid["npc_altar_stand_off_moves"]=2
        invalid["last_altar_stand_off"].update(move=2, game_time=1202, elapsed_ticks=302, combat_elapsed_ticks=102)
        with self.assertRaises(ValueError):verify_evidence(invalid)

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
            self.assertEqual((result['expected'],result['passed'],len(files)),(1,1,10))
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

    def test_exact_source_rejects_foreign_native_receipts(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)/WORLD;self.complete_receipt(directory)
            self.assertEqual(verify_run(directory,expected_source="a"*40)[0]["passed"],1)
            with self.assertRaises(ValueError):verify_run(directory,expected_source="b"*40)
            pickup=directory/"npc-core-collection-observation.json"
            original=pickup.read_text();foreign=json.loads(original)
            foreign["source_commit"]="b"*40;pickup.write_text(json.dumps(foreign))
            with self.assertRaises(ValueError):verify_run(directory,expected_source="a"*40)
            pickup.write_text(original)
            self.assertEqual(verify_run(directory,expected_source="a"*40)[0]["passed"],1)


class EntrantTargetScopeTests(unittest.TestCase):
    INSTANCE = "68338de8-1dcc-4357-8801-f9fa44259843"
    TARGET = "32574121-44f4-44d4-9123-c6860ee33932"

    def target_guard(self):
        # Original 6cef Ubuntu facts: the hall marker is outside, while its exact
        # same-instance runtime-spawned body is the live hostile target in the lair.
        return dict(eligible=True, reason="eligible", target=self.TARGET, tier="NORMAL",
                    origin_instance=self.INSTANCE, origin_encounter="r8:hall_pack:hall_pack_wave",
                    origin_marker="hall_0_0", origin_marker_in_original_lair=False,
                    tracking_is_post_boss_origin_requirement=False,
                    instance_matches=True, origin_encounter_present=True, origin_marker_unique=True,
                    post_boss=True, nonboss=True, current_finder_target=True, alive=True,
                    exact_loaded=True, entity_ticking=True, same_lair=True, native_hostile=True)

    def verify(self, guard):
        verify_entrant_target_scope(guard, instance=self.INSTANCE, target=self.TARGET)

    def test_same_instance_hall_origin_is_admitted_without_rewriting_location(self):
        for marker_inside in (False, True):
            with self.subTest(marker_inside=marker_inside):
                guard = self.target_guard()
                guard["origin_marker_in_original_lair"] = marker_inside
                before = copy.deepcopy(guard)
                self.verify(guard)
                self.assertEqual(guard, before)
                self.assertIs(guard["origin_marker_in_original_lair"], marker_inside)

    def test_current_body_and_original_provenance_guards_remain_mandatory(self):
        for key in ("instance_matches", "origin_encounter_present", "origin_marker_unique",
                    "post_boss", "nonboss", "current_finder_target", "alive", "exact_loaded",
                    "entity_ticking", "same_lair", "native_hostile"):
            for invalid in (False, None, 1):
                with self.subTest(key=key, invalid=invalid):
                    guard = self.target_guard()
                    guard[key] = invalid
                    with self.assertRaises(ValueError):
                        self.verify(guard)

    def test_wrong_instance_target_boss_or_fabricated_admission_is_rejected(self):
        for key, value in (("origin_instance", str(uuid.uuid4())), ("target", str(uuid.uuid4())),
                           ("tier", "BOSS"), ("tier", None), ("eligible", False),
                           ("reason", "original_marker_outside_lair"),
                           ("tracking_is_post_boss_origin_requirement", True)):
            with self.subTest(key=key, value=value):
                guard = self.target_guard()
                guard[key] = value
                with self.assertRaises(ValueError):
                    self.verify(guard)

    def test_marker_location_cannot_be_omitted_or_replaced_with_truthy_metadata(self):
        for missing, value in ((True, None), (False, None), (False, 0), (False, 1), (False, "false")):
            with self.subTest(missing=missing, value=value):
                guard = self.target_guard()
                if missing:
                    del guard["origin_marker_in_original_lair"]
                else:
                    guard["origin_marker_in_original_lair"] = value
                with self.assertRaises(ValueError):
                    self.verify(guard)


if __name__ == "__main__":
    unittest.main()
