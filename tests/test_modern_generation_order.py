"""Negative controls for independent modern block comparisons; no runtime proof."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import compare_modern_generation_order as gate

SOURCE = "a" * 40


def synthetic(direction):
    hashes={name:str(i+1)*64 for i,name in enumerate(("cities","roads","facilities","construction","rail"))}
    manifest=[[x,z] for x in range(30,42) for z in range(30,38)]
    order={"schema":1,"direction":direction,"seed":24,"world_folder":"hunters-gates-modern-smoke-order-24-"+direction,
        "identities":hashes,"fresh_at_level_load":True,"cold_verified":True,"server_stopped":True,
        "minimum_spawn_distance_chunks":30,"minimum_player_distance_chunks":30,"manifest":manifest,
        "request_order":manifest if direction=="forward" else list(reversed(manifest)),"explicit_full_requests":96,
        "retained_tickets":0,"hash_scope":gate.HASH_SCOPE,"feature_order_policy":gate.FEATURE_POLICY,"outer_terrain_policy":gate.TERRAIN_POLICY,
        "native_release_settled":True,"native_manifest_unload_events":96,"native_full_chunks_after_release":0,
        "native_unloaded_manifest":manifest,"native_retained_manifest":[],"native_unknown_request_manifest":[],"native_max_loaded_ticket_level":44,
        "native_unload_wait_ticks":20,"native_chunk_holders_before_release":400,"native_chunk_holders_after_release":60,
        "feature_light_policy":gate.LIGHT_POLICY,
        "feature_order":{"policy":gate.FEATURE_POLICY,"failed":False,"completed_features":108,"admitted_features":108,
                         "native_decorators":108,"observed_block_reads":10000,"observed_block_writes":1000,
                         "maximum_mutable_read_radius":1,"high_held_features":108,"high_held_tickets":500,
                         "original_terrain_captures":943,"loaded_terrain_views":0,"immutable_outer_reads":10,"maximum_outer_read_radius":4,
                         "captured_terrain_sections":943*24,"captured_terrain_block_entities":0,"captured_block_entity_nbt_bytes":0,
                         "captured_attachment_nbt_bytes":943*16000,"largest_attachment_nbt_bytes":16000,
                         "snapshot_capture_nanos":943*1000,"largest_snapshot_capture_nanos":1000,
                         "lighting":{"policy":gate.LIGHT_POLICY,"active_sessions":1,"active_scopes":0,"stopped":False,
                                     "allocated_light_sections":0,"native_empty_sky_value":15,"native_empty_block_value":0,
                                     "completed_native_scopes":108,"observed_native_light_reads":256,"maximum_light_read_radius":1}},
        "released_feature_order":{"policy":gate.FEATURE_POLICY,"active_sessions":0,"held_features":0,"held_tickets":0,
                                  "lighting":{"policy":gate.LIGHT_POLICY,"active_sessions":0,"active_scopes":0}},
        "facilities":[{"id":"f/0/1/airport/0","kind":"AIRPORT","country":0,"city":1,"complete":True},
                      {"id":"f/1/0/rail_station/0","kind":"RAIL_STATION","country":1,"city":0,"complete":True}],
        "chunks":{f"{x},{z}":{"chunk":[x,z],"min_y":-64,"max_y":319,"sha256":"b"*64,
                  "block_counts":{"minecraft:air":98304},"infrastructure_reserved":True,
                  "infrastructure_proof":hashes["facilities"],"construction_proof":"","rail_proof":""} for x,z in manifest},
        "planning_cost":{"native_city_sample_coordinates":80,"native_city_base_height_calls":160,"native_city_sample_nanos":100,
                         "road_sample_coordinates":400,"road_base_height_calls":800,"road_sample_nanos":100,
                         "facilities_planned":70,"road_vertices":500},"full_request_nanos":[100]*96,"elapsed_nanos":20000}
    return {"schema":1,"status":"passed","error":None,"source_commit":SOURCE,
        "screen":"net.minecraft.client.gui.screens.TitleScreen","current_step":"startup",
        "checks":["verify cold modern generation targets","finish actual modern construction order evidence",
                  "generation-order server stopped normally","verify generation-order saved world and released plans","creation screenshot captured"],
        "world":{"seed":24,"countries":2,"country_size":1024,"regional_sites_per_country":1,"rail_omissions":[],"identities":hashes},
        "generation_order":order}


class ModernOrderGateTests(unittest.TestCase):
    def test_opposite_metadata_contract_then_full_height_comparison(self):
        forward=gate.validate(synthetic("forward"),SOURCE,24,"forward")
        reverse=gate.validate(synthetic("reverse"),SOURCE,24,"reverse")
        self.assertEqual(gate.compare(forward,reverse)["status"],"passed")
        reverse=deepcopy(reverse);reverse["chunks"]["30,30"]["sha256"]="c"*64
        result=gate.compare(forward,reverse)
        self.assertEqual(result["status"],"failed")
        self.assertEqual(result["differences"][0]["chunk"],"30,30")

    def test_stale_warm_partial_or_same_order_is_rejected(self):
        changes=[lambda r:r.update(source_commit="b"*40),lambda r:r.update(status="running"),
            lambda r:r["generation_order"].update(cold_verified=False),
            lambda r:r["generation_order"].update(fresh_at_level_load=False),
            lambda r:r["generation_order"].update(server_stopped=False),
            lambda r:r["generation_order"].update(request_order=list(reversed(r["generation_order"]["manifest"]))),
            lambda r:r["generation_order"]["chunks"].pop("30,30"),
            lambda r:r["generation_order"]["chunks"]["30,30"]["block_counts"].update({"minecraft:air":100}),
            lambda r:r["generation_order"]["planning_cost"].update(road_sample_coordinates=4097),
            lambda r:r["generation_order"].update(feature_order_policy="legacy"),
            lambda r:r["generation_order"]["feature_order"].update(failed=True),
            lambda r:r["generation_order"]["feature_order"].update(maximum_mutable_read_radius=2),
            lambda r:r["generation_order"]["feature_order"].update(maximum_outer_read_radius=9),
            lambda r:r["generation_order"].update(outer_terrain_policy="unprepared"),
            lambda r:r["generation_order"]["feature_order"].update(original_terrain_captures=0),
            lambda r:r["generation_order"]["feature_order"].update(captured_terrain_sections=0),
            lambda r:r["generation_order"]["feature_order"].update(captured_terrain_block_entities=1),
            lambda r:r["generation_order"]["feature_order"].update(captured_block_entity_nbt_bytes=1),
            lambda r:r["generation_order"]["feature_order"].update(largest_attachment_nbt_bytes=8*1024*1024+1),
            lambda r:r["generation_order"]["feature_order"].update(captured_attachment_nbt_bytes=1),
            lambda r:r["generation_order"]["feature_order"].update(largest_snapshot_capture_nanos=1),
            lambda r:r["generation_order"].update(feature_light_policy="live_partial_lighting"),
            lambda r:r["generation_order"]["feature_order"]["lighting"].update(observed_native_light_reads=0),
            lambda r:r["generation_order"]["feature_order"]["lighting"].update(native_empty_sky_value=0),
            lambda r:r["generation_order"]["feature_order"]["lighting"].update(allocated_light_sections=1),
            lambda r:r["generation_order"]["feature_order"]["lighting"].update(maximum_light_read_radius=9),
            lambda r:r["generation_order"]["released_feature_order"]["lighting"].update(active_scopes=1),
            lambda r:r["generation_order"]["feature_order"].update(observed_block_reads=0),
            lambda r:r["generation_order"]["feature_order"].update(high_held_features=16385),
            lambda r:r["generation_order"]["released_feature_order"].update(active_sessions=1),
            lambda r:r["generation_order"].update(world_folder="."),
            lambda r:r["generation_order"].update(retained_tickets=1)]
        for change in changes:
            with self.subTest(change=change):
                report=synthetic("forward");change(report)
                with self.assertRaises(ValueError):gate.validate(report,SOURCE,24,"forward")

    def test_changed_plan_and_shared_save_cannot_count_as_independent_worlds(self):
        forward=synthetic("forward")["generation_order"]
        for edit in (lambda r:r.update(world_folder=forward["world_folder"]),
                     lambda r:r["identities"].update(rail="d"*64)):
            reverse=synthetic("reverse")["generation_order"];edit(reverse)
            with self.assertRaises(ValueError):gate.compare(forward,reverse)

    def test_release_without_observed_native_unload_cannot_satisfy_save_lifecycle(self):
        changes=[lambda o:o.update(native_release_settled=False),
                 lambda o:o.update(native_manifest_unload_events=95),
                 lambda o:o.update(native_manifest_unload_events=97),
                 lambda o:o.update(native_full_chunks_after_release=1),
                 lambda o:o.update(native_unload_wait_ticks=0),
                 lambda o:o.pop("native_unload_wait_ticks"),
                 lambda o:o.update(native_chunk_holders_before_release=95),
                 lambda o:o.update(native_chunk_holders_after_release=-1)]
        for change in changes:
            with self.subTest(change=change):
                report=synthetic("forward");change(report["generation_order"])
                with self.assertRaises(ValueError):gate.validate(report,SOURCE,24,"forward")
        # Native player/spawn holders are legitimate; only our exact cold
        # manifest must unload, not every chunk belonging to the real world.
        report=synthetic("forward")
        report["generation_order"]["native_chunk_holders_after_release"]=500
        gate.validate(report,SOURCE,24,"forward")

    def test_original_native_retention_is_preserved_but_fixture_or_foreign_coverage_is_denied(self):
        report=synthetic("forward");order=report["generation_order"]
        order["native_unloaded_manifest"]=order["manifest"][1:]
        order["native_retained_manifest"]=[{"chunk":[30,30],"ticket_source":[30,30],"ticket_type":"player","ticket_level":31}]
        order["native_manifest_unload_events"]=95;order["native_full_chunks_after_release"]=1
        gate.validate(report,SOURCE,24,"forward")
        changes=[lambda o:o["native_retained_manifest"][0].update(ticket_type="huntersgates_modern_order"),
                 lambda o:o["native_retained_manifest"][0].update(ticket_type="unknown"),
                 lambda o:o["native_retained_manifest"][0].update(ticket_source=[0,0]),
                 lambda o:o["native_retained_manifest"][0].update(chunk=[30,31]),
                 lambda o:o["native_retained_manifest"][0].update(ticket_level=45),
                 lambda o:o.update(native_manifest_unload_events=94),
                 lambda o:o.update(native_full_chunks_after_release=2),
                 lambda o:o.update(native_max_loaded_ticket_level=45),
                 lambda o:o.update(native_max_loaded_ticket_level=44.0)]
        for change in changes:
            with self.subTest(change=change):
                changed=deepcopy(report);change(changed["generation_order"])
                with self.assertRaises(ValueError):gate.validate(changed,SOURCE,24,"forward")

    def test_old_unload_witness_cannot_cover_an_unresolved_native_reload(self):
        report=synthetic("forward");order=report["generation_order"]
        order["native_unknown_request_manifest"]=[[30,30]]
        with self.assertRaisesRegex(ValueError,"old unload witness"):
            gate.validate(report,SOURCE,24,"forward")
        # A real original owner still retains the target; its native save is
        # legitimate even while a separate UNKNOWN request overlaps it.
        order["native_unloaded_manifest"]=order["manifest"][1:]
        order["native_retained_manifest"]=[{"chunk":[30,30],"ticket_source":[30,30],"ticket_type":"player","ticket_level":31}]
        gate.validate(report,SOURCE,24,"forward")
        order["native_unknown_request_manifest"]=[[0,0]]
        with self.assertRaisesRegex(ValueError,"old unload witness"):
            gate.validate(report,SOURCE,24,"forward")


if __name__ == "__main__":unittest.main()
