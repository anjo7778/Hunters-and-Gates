"""Reader/runner controls, never substitute native startup or gameplay evidence."""
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
SPEC = importlib.util.spec_from_file_location("construction_pair", ROOT / "tools/run_city_construction_pair.py")
M = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(M)


class StartupObservationTests(unittest.TestCase):
    def valid(self):
        return {"status": "passed", "native_stop_completed": True, "startup_observation": {
            "jvm_uptime_at_server_started_ms": 5000, "level_load_to_server_started_ms": 1000,
            "loaded_chunks_at_server_started": 7}}

    def test_frozen_cache_identity_and_world_inputs(self):
        import hashlib
        with tempfile.TemporaryDirectory() as folder, patch.object(M, "ROOT", Path(folder)):
            root=Path(folder)/"addon"
            def put(relative, data):
                p=root/relative
                p.parent.mkdir(parents=True,exist_ok=True)
                p.write_bytes(data)
                return p
            delegate={"type":"tellus:earth","settings":{"world_scale":30},"biome_source":{"settings":{"world_scale":30}}}
            doc={"dimensions":{"minecraft:overworld":{"generator":{"terrain_delegate":delegate}}}}
            preset=put("src/cityConstructionTest/resources/data/huntersgates/worldgen/world_preset/city_full_native_trial.json",
                       json.dumps(doc).encode())
            catalogue=put("src/main/resources/data/huntersgates/geography/natural-earth-50m.json",b"original")
            name="Tellus-neoforge-1.21.1-0.8.4.jar"
            jar=put(".runtime-libs/"+name,b"fixture")
            dependency=dict(modId="tellus",filename=name,version="0.8.4",sha256=hashlib.sha256(b"fixture").hexdigest())
            put("modern-city-dependencies.lock.json",json.dumps(dict(mods=[dependency])).encode())
            cache=put("cache/version-1/tile",b"correct")
            files=M.cache_snapshot(root/"cache")
            args=("a"*40,"b"*64,"national")
            binding=M.cache_binding(*args,files)
            def check(inputs=args):
                return M.verify_cache_inputs(root/"cache",binding,*inputs)
            self.assertEqual(check(),files)
            for inputs in (("c"*40,args[1],args[2]),(args[0],"c"*64,args[2]),(*args[:2],"control")):
                with self.assertRaises(ValueError):
                    check(inputs)
            for target in (cache,catalogue,jar,preset):
                saved=target.read_bytes()
                target.write_bytes(saved+b" ")
                with self.assertRaises(ValueError):
                    check()
                target.write_bytes(saved)
            properties=put("server.properties",b"level-seed=9\nlevel-type=huntersgates\\:city_full_native_trial\n")
            M.effective_benchmark_world(properties)
            for invalid in (b"level-seed=8\nlevel-type=huntersgates:city_full_native_trial",b"level-seed=9\nlevel-type=minecraft:flat",
                            properties.read_bytes()+b"level-seed=9\n"):
                properties.write_bytes(invalid)
                with self.assertRaises(ValueError):
                    M.effective_benchmark_world(properties)
            with patch.object(M, "MAX_CACHE_ENTRIES", 1), self.assertRaises(ValueError):
                check()
            with patch.object(M, "MAX_CACHE_BYTES", 6), self.assertRaises(ValueError):
                check()
            self.assertEqual(check(),files)

    def test_io_boundaries_and_observed_tick_distribution(self):
        import copy
        phases=[{"phase":"before_level_load"},{"phase":"city_admission"}]
        counts=dict(dataset_reads=1,dataset_writes=0,dataset_read_bytes=321,dataset_write_bytes=0,
                    dataset_read_sum_ns=907,dataset_write_sum_ns=0,tellus_requests_started=2,
                    tellus_requests_finished=1,tellus_reported_bytes=16)
        rows=[dict(sequence=i,phase=phase,io=dict(counts))
              for i,phase in enumerate(["before_level_load","city_admission","physical_construction"],1)]
        base=dict(complete=True,unrecorded_ticks=0,phases=rows,
                  server_tick_pre_to_probe_post_ns=list(range(20,0,-1)))
        def measure(io):
            return M.io_observation({"geographic_io":io},phases)
        result=measure(base)
        self.assertEqual((20,10,19,20),tuple(result[k] for k in ("count","p50_ns","p95_ns","peak_ns")))
        self.assertEqual(list(range(20,0,-1)),base["server_tick_pre_to_probe_post_ns"])
        self.assertEqual(result,measure(dict(base,faults=[],recorded_boundaries=3)))
        for values in (dict(complete=False),dict(unrecorded_ticks=1),dict(phases=rows[:2]),
                       dict(faults=["jfr_data_loss"],recorded_boundaries=3),
                       dict(faults=[],recorded_boundaries=2),dict(faults=[]),dict(recorded_boundaries=3),
                       dict(phases=rows[::-1]),dict(server_tick_pre_to_probe_post_ns=[]),
                       dict(server_tick_pre_to_probe_post_ns=[False]),dict(unrecorded_ticks=False)):
            with self.assertRaises(ValueError):
                measure(dict(base,**values))
        for bad in (dict(dataset_reads=0),dict(tellus_reported_bytes=-1),dict(dataset_read_sum_ns=True),
                    dict(unexpected_filename="private")):
            data=copy.deepcopy(base)
            data["phases"][1]["io"].update(bad)
            with self.assertRaises(ValueError):
                measure(data)

    def test_accepts_only_measured_completed_native_startup(self):
        data = self.valid()
        self.assertEqual(M.startup_observation(data), data["startup_observation"])
        for field in ("status", "native_stop_completed", "startup_observation"):
            changed = self.valid()
            changed.pop(field)
            with self.assertRaises(ValueError):
                M.startup_observation(changed)

    def test_rejects_impossible_or_non_numeric_measurements(self):
        for field, invalid in (("jvm_uptime_at_server_started_ms", 0),
                               ("jvm_uptime_at_server_started_ms", True),
                               ("level_load_to_server_started_ms", -1),
                               ("level_load_to_server_started_ms", 5001),
                               ("loaded_chunks_at_server_started", "7")):
            changed = self.valid()
            changed["startup_observation"][field] = invalid
            with self.assertRaises(ValueError):
                M.startup_observation(changed)

    def test_failed_copy_preserves_original_and_refuses_partial_destination_reuse(self):
        with tempfile.TemporaryDirectory() as folder:
            root=Path(folder);source=root/'original';source.mkdir();(source/'a').write_bytes(b'original');target=root/'copy';before=M.cache_snapshot(source)
            with patch.object(M.shutil,'copy2',side_effect=OSError('controlled copy failure')):
                with self.assertRaises(OSError):M.copy_verified_cache(source,target)
            self.assertEqual(M.cache_snapshot(source),before)
            self.assertTrue(target.is_dir())
            with self.assertRaises(ValueError):M.copy_verified_cache(source,target)

    def test_cache_snapshot_observes_actual_bytes_without_writing(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            self.assertEqual(M.cache_snapshot(root / "cache"), {})
            (root / "cache").mkdir()
            sample = root / "cache/elevation.bin"
            sample.write_bytes(b"original dataset fixture")
            snapshot = M.cache_snapshot(root / "cache")
            self.assertEqual(snapshot["elevation.bin"]["sha256"], M.digest(sample))
            self.assertEqual(sample.read_bytes(), b"original dataset fixture")
            self.assertEqual(list(root.iterdir()), [root / "cache"])

    def test_source_mismatch_precedes_any_native_or_filesystem_mutation(self):
        with patch.object(M.subprocess, "check_output", return_value="b" * 40), \
                patch.object(M, "checked_process") as launch:
            with self.assertRaisesRegex(ValueError, "not this checkout"):
                M.run("a" * 40, Path("missing.jar"), "c" * 64, "example", Path("missing"))
            launch.assert_not_called()

    def test_process_duration_excludes_later_verification_work(self):
        with tempfile.TemporaryDirectory() as folder, \
                patch.object(M.subprocess, "Popen") as popen, \
                patch.object(M.time, "monotonic", side_effect=[10.0, 12.5]):
            popen.return_value.wait.return_value = 0
            duration = M.checked_process(["native-command"], Path(folder) / "native.log", {})
            self.assertEqual(duration, 2.5)
            popen.return_value.wait.assert_called_once_with(timeout=1800)

    def test_verified_cache_copy_is_independent_and_detects_mutation(self):
        with tempfile.TemporaryDirectory() as folder:
            root=Path(folder);source=root/"cold";target=root/"warm"
            source.mkdir();(source/"terrain.bin").write_bytes(b"original geographic bytes")
            original=M.copy_verified_cache(source,target)
            self.assertEqual(original,M.cache_snapshot(target))
            (target/"terrain.bin").write_bytes(b"independent changed bytes")
            self.assertEqual((source/"terrain.bin").read_bytes(),b"original geographic bytes")
            with self.assertRaises(ValueError):M.copy_verified_cache(source,target)

    def test_independent_copy_refuses_nested_destination_before_mutating_original(self):
        with tempfile.TemporaryDirectory() as folder:
            source=Path(folder)/"source";source.mkdir();(source/"original.bin").write_bytes(b"native bytes")
            with self.assertRaisesRegex(ValueError,"independent"):
                M.copy_verified_cache(source,source/"nested")
            self.assertFalse((source/"nested").exists())
            self.assertEqual(list(source.iterdir()),[source/"original.bin"])

    def test_disk_shortage_precedes_creating_a_dataset_copy(self):
        from types import SimpleNamespace
        with tempfile.TemporaryDirectory() as folder:
            source=Path(folder)/"source";source.mkdir();(source/"original.bin").write_bytes(b"native bytes")
            target=Path(folder)/"target"
            with patch.object(M.shutil,"disk_usage",return_value=SimpleNamespace(free=1)):
                with self.assertRaisesRegex(RuntimeError,"disk headroom"):
                    M.copy_verified_cache(source,target)
            self.assertFalse(target.exists())

    def test_redirected_entry_is_rejected_before_dataset_bytes_are_read(self):
        from types import SimpleNamespace
        with tempfile.TemporaryDirectory() as folder:
            root=Path(folder)
            entry=SimpleNamespace(name="redirect",path=str(root/"redirect"),stat=lambda **unused:SimpleNamespace(st_mode=M.stat.S_IFLNK,st_file_attributes=0))
            with patch.object(M.os,"scandir") as scan,patch.object(M,"digest") as read:
                scan.return_value.__enter__.return_value=[entry]
                with self.assertRaisesRegex(ValueError,"redirected"):
                    M.cache_snapshot(root)
                read.assert_not_called()

    def test_warm_benchmark_requires_fresh_matching_world_not_reopen(self):
        import copy
        cold=self.valid();cold.update(mode="fresh",source="a"*40,native_version="pinned",checks=[{"name":"real physical fixture"}],provider_configuration_hash="b"*64)
        warm=copy.deepcopy(cold)
        M.matched_results(cold,warm)
        for field,value in (("mode","reopen"),("source","c"*40),("checks",[]),("provider_configuration_hash","d"*64)):
            changed=copy.deepcopy(warm);changed[field]=value
            with self.assertRaises(ValueError):M.matched_results(cold,changed)

    def test_unclean_source_precedes_native_launch(self):
        with patch.object(M.subprocess, "check_output", side_effect=["a" * 40, " M source.java"]), \
                patch.object(M, "checked_process") as launch:
            with self.assertRaisesRegex(ValueError, "Freeze tracked source"):
                M.run("a" * 40, Path("missing.jar"), "c" * 64, "example", Path("missing"))
            launch.assert_not_called()


    def test_country_plan_distinguishes_intent_from_admission(self):
        active=dict(name="existing_owners_and_final_native_grades_active",city_sites=5,admitted=2)
        policy=dict(name="validated_offline_geographic_country_and_city_footprints",countries=[{}],
                    world_scale=30.0,projection="mercator")
        result=dict(schema=4,geographic_candidate=True,checks=[active,policy])
        measured=M.measured_geography(result,"national")
        self.assertEqual((1,5,2),(measured["countries"],measured["planned_sites"],measured["terrain_admitted"]))
        with self.assertRaises(ValueError):
            M.measured_geography(result,"control")
        for key,wrong in (("projection","legacy"),("world_scale",1),("countries",[{}]*8)):
            with patch.dict(policy,{key:wrong}),self.assertRaises(ValueError):
                M.measured_geography(result,"national")
        active.update(city_sites=32,admitted=9)
        policy["countries"]=[{}]*8
        self.assertEqual(M.measured_geography(result,"control")["terrain_admitted"],9)
        with self.assertRaises(ValueError):
            M.measured_geography(result,"national")

    def test_unknown_country_plan_cannot_start_the_benchmark(self):
        with patch.object(M,"checked_process") as launch,self.assertRaises(ValueError):
            M.run("a"*40,Path("absent.jar"),"d"*64,"plan",Path("absent"),plan="typo")
        launch.assert_not_called()


    def test_log_keeps_partial_measurements_separate_from_qualified_phases(self):
        phases=["before_level_load","country_generation","city_admission","road_network",
                "infrastructure_setup","server_started"]
        with tempfile.TemporaryDirectory() as folder:
            log=Path(folder)/"latest.log"
            def write(phases,mode="fresh",queries=3):
                rows=[]
                for i,(first,following) in enumerate(zip(phases,phases[1:])):
                    row=dict(sequence=i+1,phase=first,next=following,source="a"*40,mode=mode,
                        wall_ns=10,process_cpu_ns=-1,heap_used_bytes=1000,queries=queries,
                        query_sum_ns=18,query_peak_ns=8,repeat_xz=0,known_xz_cumulative=3,unclassified_xz=0,
                        query_failures=0,city_cache_hits=0,city_cache_misses=2,road_cache_hits=1,
                        road_cache_misses=0,PAIRED_COLUMN=1,BRIDGE_HEIGHT=2,WATER_COLUMN=0)
                    rows.append("[server] HG_GEO_PROFILE "+json.dumps(row))
                log.write_text("\n".join(rows))
            write(phases)
            self.assertEqual(5,len(M.startup_phases(log,"a"*40,"warm")))
            for source,mode in (("b"*40,"warm"),("a"*40,"reopen")):
                with self.assertRaises(ValueError):
                    M.startup_phases(log,source,mode)
            for order in ([phases[0],*reversed(phases[1:-1]),phases[-1]],
                          [*phases[:3],"city_admission",*phases[3:]],
                          [*phases[:2],"restore_sites",*phases[2:]]):
                write(order)
                with self.assertRaises(ValueError):
                    M.startup_phases(log,"a"*40,"cold")
            for field in ("sequence","phase_limit_reached"):
                write(phases)
                records=log.read_text().splitlines()
                first=json.loads(records[0].partition("HG_GEO_PROFILE ")[2])
                first[field]=True
                records[0]="HG_GEO_PROFILE "+json.dumps(first)
                log.write_text("\n".join(records))
                with self.assertRaises(ValueError):
                    M.startup_phases(log,"a"*40,"cold")
            write(phases[:-1])
            self.assertEqual(4,len(M.startup_phases(log,"a"*40,"cold",require_complete=False)))
            with self.assertRaises(ValueError):
                M.startup_phases(log,"a"*40,"cold")
            write(phases,queries=4)
            with self.assertRaises(ValueError):
                M.startup_phases(log,"a"*40,"cold")
            write(["before_level_load","restore_sites","server_started"],"reopen")
            self.assertEqual(2,len(M.startup_phases(log,"a"*40,"reopen")))
            write(["before_level_load","city_admission","restore_sites","server_started"],"reopen")
            with self.assertRaises(ValueError):
                M.startup_phases(log,"a"*40,"reopen")


if __name__ == "__main__":
    unittest.main()
