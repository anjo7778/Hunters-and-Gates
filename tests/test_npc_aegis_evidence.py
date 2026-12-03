"""Fail-closed receipts for the real NPC first-discovery acceptance path."""
import copy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import uuid

from tools.verify_npc_aegis_acquisition import FLAGS, TEST, WORLD, verify_evidence, verify_run, shared


def original_evidence():
    row = {flag: True for flag in FLAGS}
    row.update(schema=1, test=TEST, world_directory=WORLD, scope="native_npc_first_aegis_acquisition", status="pass",
               npc_system_or_god_access_granted=False, npc_rank="S", seven_elapsed_gameplay_days=False,
               native_resale_cycle_threshold=7, native_cycle_before=1, native_cycle_after=19, fixture_loaded_chunks=12,
               peak_fixture_loaded_chunks=15, original_helper_entry_chunks=2, navigation_tickets_released=8,
               controlled_navigation_steps=70, maximum_player_navigation_step=4.0,
               helper_survival_control="exact_native_body_incoming_damage_cancellation",
               helper_survival_interventions=20, helper_survival_damage_types=["mob"],
               gate_unload_elapsed_ticks=120, core_pickup_elapsed_ticks=800,
               cycle_control="HunterSocietySavedData.nextSimulationCycle + existing CommerceService.advance", actual_death_events=1, actual_drop_events=1,
               native_npc_refusals=1, npc_power=100_000, actual_player_altar_strikes=12, native_npc_attacks=30,
               native_npc_damage_hits=30, actual_funded_frame_price=20, final_revision=4, native_elapsed_ticks=1600,
               boss_initial_health=4000.0, native_npc_damage=4000.0, encounter="boss_0", marker="lair/boss",
               inventory_sha256="a" * 64, unique_ledger_sha256="b" * 64,
               funded_escrow_sha256="c" * 64, restored_escrow_sha256="d" * 64, npc_ledger_checkpoint_sha256="e" * 64)
    names = ("fresh_world_run", "native_player_participant", "npc_profile", "npc_raid_body", "native_returning_presence",
             "instance", "boss", "original_source_gate", "original_core_drop", "original_frame_lot", "actual_replacement_original", "unique_identity")
    row.update({name: str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/" + name)) for name in names})
    row.update(discovery_finder=row["npc_profile"], final_owner=row["native_player_participant"])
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
        profile='pack-no-cities-no-transport-society-no-tacz'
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


if __name__ == "__main__":
    unittest.main()
