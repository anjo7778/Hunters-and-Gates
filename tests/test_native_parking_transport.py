"""Strict checker controls only; these dictionaries are never native acceptance receipts."""
from copy import deepcopy
from fractions import Fraction
import json
from pathlib import Path
import struct
import sys
import tempfile
import tomllib
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_parking_transport as proof
import run_native_parking_transport as runner


def uid(number):
    return f"00000000-0000-4000-8000-{number:012d}"


def clock(tick):
    day, within = divmod(tick, 126000)
    phases = (("DAYLIGHT", 0, 72000, 0, 12000, 1042983595), ("SUNSET", 72000, 6000, 12000, 1000, 1042983595),
              ("NIGHT", 78000, 42000, 13000, 10000, 1047777085), ("SUNRISE", 120000, 6000, 23000, 1000, 1042983595))
    phase, start, duration, solar, span, rate = next(row for row in phases if row[1] <= within < row[1] + row[2])
    fraction = Fraction(within-start, duration)
    projection = fraction * span
    daytime = day*24000 + solar + projection.numerator//projection.denominator
    remainder = projection - projection.numerator//projection.denominator
    bits = min(0x3f7fffff, struct.unpack(">I", struct.pack(">f", float(remainder.numerator)/float(remainder.denominator)))[0])
    return {"game_time": tick, "transport_seconds": tick//20, "day_time": daytime,
            "native_rate_bits": rate, "native_fraction_bits": bits, "healthy": True, "enabled": True, "paused": False,
            "settings_revision": 2, "epoch": uid(99), "position": {"solar_day": day, "phase": phase,
            "numerator": str(fraction.numerator), "denominator": str(fraction.denominator)},
            "ecology_day": day+int(daytime%24000 >= 18000), "calendar_published": True, "daylight_cycle": True}


def fixture():
    source = "a"*40
    ordinary, provider = proof.runtime_pins()
    manifest = {"schema": 1, "source_commit": source, "source_tree": "b"*40, "run_id": uid(1), "runtime_profile": proof.PROFILE,
                "source_sha256": {"fixture-source": "a"*64}, "compiled_sha256": {path: "b"*64 for path in proof.REQUIRED_COMPILED},
                "runtime_sha256": {k: v["sha256"] for k, v in ordinary.items()},
                "provider_sha256": {k: v["sha256"] for k, v in provider.items()}, "built_runtime_sha256": {proof.BUILT_PROVIDER: "c"*64}}
    binding = {"provider": "huntersgates:cityworld", "dimension": "minecraft:overworld", "seed": 9,
               "version": "7.3.1", "configuration": "d"*64}
    endpoints = [{"id": "native-parking/"+str(i+1)*64, "lot_id": f"huntersgates:cityworld/minecraft:overworld/9/lot/{4*i}/0",
                  "native_type": "ParkingLot", "country": 0, "city": i, "chunk": [4*i, 0],
                  "service": [64*i+8, 70, 8], "berth": [64*i+.5, 70, .5], "evidence": "e"*64} for i in (0, 1)]
    infrastructure = {"fingerprint": "f"*64, "source": "native_parking_endpoint_v1", "schema": 3,
                      "commissioner": uid(2), "endpoints": endpoints, "initial_capital": 1000000}
    journeys = []
    balance = 1000
    for i, fare in enumerate((5, 7)):
        journeys.append({"ticket": uid(10+i), "route": "taxi-route-"+str(i), "origin": endpoints[i]["id"],
                         "destination": endpoints[1-i]["id"], "path_fingerprint": "native-"+"a"*64, "route_distance": 64,
                         "fare": fare, "balance_before": balance, "balance_after": balance-fare, "vehicle": uid(20+i),
                         "entity": uid(30+i), "ticks": 60, "travelled": 56, "maximum_step": 1.2,
                         "start_position": endpoints[i]["berth"], "end_position": endpoints[1-i]["berth"],
                         "arrival_status": "ARRIVED", "rider_continuous": True})
        balance -= fare
    stack = {"item": "minecraft:diamond", "count": 13, "name": "Native parking parcel "+uid(1)}
    saved = {"actor": uid(2), "parcel": uid(40), "freight_ticket": uid(41), "route": "freight-route",
             "route_distance": 64, "route_fingerprint": "native-"+"b"*64,
             "route_references": ["cell/0/0", "point/0/0/0", "point/1/64/0",
                                  "native-road/v1/"+proof.binding_fingerprint(binding)+"/3", "native-surface/v1/"+"b"*64],
             "vehicle": uid(42), "entity": uid(43), "generation": 1, "position": [16.5, 70, .5], "progress": 16,
             "elapsed": 20, "parcel_item": "exact named ItemStack SNBT checker fixture", "parcel_stack": stack,
             "parcel_status": "IN_TRANSIT", "trip_status": "TRAVELLING", "balance": 985, "initial_wallet": 1000,
             "charged_fares": 15, "freight_fare": 3, "escrow": 3, "manifest": infrastructure["fingerprint"]}
    owners = {name: "d"*64 for name in proof.OWNER_NAMES | {"playerdata/"+uid(2)+".dat"}}
    reports = []
    for index, phase in enumerate(("fresh", "reopen")):
        common = {"schema": 1, "status": "passed", "phase": phase, "source": source, "run_id": uid(1),
                  "session": uid(50+index), "process_id": 100+index, "started_utc": "2026-12-04T20:00:00Z", "failure": None}
        report = {**common, "checks": sorted(proof.REQUIRED[phase]), "chunks": [[0, 0], [4, 0]], "binding": deepcopy(binding),
                  "infrastructure": deepcopy(infrastructure), "journeys": deepcopy(journeys), "custody": {"saved": deepcopy(saved), "final": None}}
        stop = {**common, "owners_sha256": deepcopy(owners), "report_sha256": "e"*64, "level_file_sha256": "f"*64}
        reports.extend((report, stop))
    fresh, fresh_stop, reopen, reopen_stop = reports
    fresh["living_time"] = {"command_permission_level": 4, "duration_command_result": 1, "enable_command_result": 1,
                            "settings": {"daylight_minutes": 60, "night_minutes": 35, "sunrise_minutes": 5, "sunset_minutes": 5},
                            "start": clock(120), "after_motion": clock(180), "before_stop": clock(400), "movement_ticks": 60,
                            "permission_denial": {"permission_level": 2, "command": "hunterclock enable", "rejected": True,
                                                  "before": clock(100), "after": clock(100)}}
    fresh_stop["living_time"] = clock(400)
    reopen["living_time"] = {"cold_start": clock(400), "after_reopen_ticks": clock(600)}
    reopen_stop["living_time"] = clock(600)
    reopen["loaded_owner_sha256"] = deepcopy(owners)
    reopen["startup"] = {"launch_sha256": "a"*64, "input_level_sha256": fresh_stop["level_file_sha256"],
                         "startup_level_sha256": "b"*64, "captured_utc": "2026-12-04T20:00:02Z"}
    reopen["offscreen_hold"] = {"ticks": 40, "players": 0, "entity": saved["entity"], "vehicle": saved["vehicle"],
                               "before_position": saved["position"], "after_position": saved["position"], "final_speed": 0}
    for field in ("progress", "elapsed", "escrow", "balance"):
        reopen["offscreen_hold"]["before_"+field] = reopen["offscreen_hold"]["after_"+field] = saved[field]
    reopen["custody"]["final"] = {"balance": 985, "escrow": 0, "parcel_status": "CLAIMED", "parcel_item": "",
                                   "claimed_stack": saved["parcel_item"], "claimed_stack_summary": deepcopy(stack),
                                   "duplicate_claim_denied": True, "trip_retired": True, "trip_status": "ARRIVED",
                                   "travelled": 48, "maximum_step": 1.2, "entity": saved["entity"], "vehicle": saved["vehicle"]}
    return manifest, reports, source


class NativeParkingVerifierTest(unittest.TestCase):
    def check(self, manifest, reports, source):
        return proof.validate(manifest, *reports, source)

    def test_actual_metadata_output_does_not_replace_original_provider_source_attribution(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            for relative in proof.REQUIRED_COMPILED:
                file = root / relative; file.parent.mkdir(parents=True, exist_ok=True); file.write_bytes(b"compiled")
            for kind in ("classes/java", "resources"):
                for name in ("main", "cityProvider-metadata", "cityParkingTest"):
                    file = root / "addon/build" / kind / name / "fixture.bin"
                    file.parent.mkdir(parents=True, exist_ok=True); file.write_bytes(b"compiled")
            required_inputs = ("addon/build.gradle", "addon/gradle.properties", "pack.lock.json",
                               "addon/dependencies.lock.json", "addon/modern-city-dependencies.lock.json",
                               "tools/verify_native_parking_transport.py", "tools/verify_native_parking_commission.py",
                               "tools/run_native_parking_transport.py", "tools/native_parking_profiles.py", proof.BUILT_PROVIDER)
            for relative in required_inputs:
                file = root / relative; file.parent.mkdir(parents=True, exist_ok=True); file.write_bytes(b"input")
            source = root / "addon/src/cityProvider/java/OriginalProvider.java"
            source.parent.mkdir(parents=True); source.write_bytes(b"actual original source")
            with patch.object(proof, "ROOT", root), patch.object(proof, "exact_source", return_value="b"*40), \
                    patch.object(proof, "runtime_pins", return_value=({}, {})):
                manifest = proof.source_manifest("a"*40, proof.PROFILE)
                self.assertIn(source.relative_to(root).as_posix(), manifest["source_sha256"])
                actual = root / "addon/build/resources/cityProvider-metadata/fixture.bin"
                actual.unlink()
                stale = root / "addon/build/resources/cityProvider/fixture.bin"
                stale.parent.mkdir(parents=True); stale.write_bytes(b"compiled")
                with self.assertRaisesRegex(ValueError, "cityProvider-metadata"):
                    proof.source_manifest("a"*40, proof.PROFILE)

    def test_complete_checker_shape_is_internally_consistent(self):
        self.assertEqual([], self.check(*fixture()))

    def test_parking_baseline_excludes_optional_economy_runtimes_by_actual_identity(self):
        ordinary, provider = proof.runtime_pins()
        self.assertTrue(ordinary)
        self.assertTrue(provider)
        self.assertTrue(all(pin.get("runtimeGroup") not in {"food", "currency"} for pin in ordinary.values()))
        self.assertFalse(any(pin.get("projectID") == 269024 for pin in ordinary.values()))
        self.assertTrue(any(pin.get("projectID") == 1686831 for pin in ordinary.values()))
        self.assertTrue(any(pin.get("projectID") == 658286 for pin in ordinary.values()))

    def test_each_original_physical_check_is_mandatory(self):
        for index, phase in ((0, "fresh"), (2, "reopen")):
            for missing in proof.REQUIRED[phase]:
                with self.subTest(phase=phase, missing=missing):
                    manifest, reports, source = fixture(); reports[index]["checks"].remove(missing)
                    self.assertTrue(self.check(manifest, reports, source))

    def test_wrong_profiles_are_rejected_before_build_or_world_preparation(self):
        for wrong in ("pack-cities-transport-society-legacy-city-provider-no-tacz", "full-pack-cityworld-roads-automobility",
                      "pack-cities-transport-society-city-provider-preview-no-tacz",
                      proof.PROFILE.replace("-no-food-mods", "-food-mods"),
                      proof.PROFILE.replace("-no-currency-mod", "-currency-mod"),
                      proof.PROFILE.replace("-preserve-", "-lightmanscurrency-"),
                      proof.PROFILE.replace("-baseline-", "-food-tests-"),
                      proof.PROFILE.replace("-society-", "-no-society-"), proof.PROFILE.replace("-cities-", "-no-cities-"),
                      proof.PROFILE.replace("-transport-", "-no-transport-"), proof.PROFILE.replace("pack-", "minimal-"),
                      proof.PROFILE.replace("-no-tacz", "-tellus-terrain-no-tacz"),
                      proof.PROFILE.replace("-no-tacz", "-currency-candidate-no-tacz"), proof.PROFILE.replace("-no-tacz", "-tacz")):
            with self.subTest(profile=wrong), patch.object(proof, "exact_source", side_effect=AssertionError("must reject before source/build work")):
                with self.assertRaisesRegex(ValueError, "Wrong exact native parking runtime profile"):
                    proof.source_manifest("a"*40, wrong)

    def test_stale_source_missing_compiled_owner_or_changed_runtime_pin_fails(self):
        for kind in ("source", "classes", "runtime", "provider", "staff"):
            with self.subTest(kind=kind):
                manifest, reports, source = fixture()
                if kind == "source": reports[2]["source"] = "9"*40
                elif kind == "classes": manifest["compiled_sha256"].pop(next(iter(proof.REQUIRED_COMPILED)))
                else:
                    field = {"runtime": "runtime_sha256", "provider": "provider_sha256", "staff": "built_runtime_sha256"}[kind]
                    manifest[field] = {}
                self.assertTrue(self.check(manifest, reports, source))

    def test_same_process_missing_stop_or_changed_stop_report_is_rejected(self):
        for kind in ("pid", "session", "stop", "hash"):
            with self.subTest(kind=kind):
                manifest, reports, source = fixture()
                if kind == "pid": reports[2]["process_id"] = reports[3]["process_id"] = reports[0]["process_id"]
                elif kind == "session": reports[3]["session"] = uid(77)
                elif kind == "stop": reports[1]["status"] = "running"
                else: reports[1]["report_sha256"] = "f"*64
                if kind == "hash": self.assertTrue(proof.validate(manifest, *reports, source, {"fresh": "e"*64, "reopen": "e"*64}))
                else: self.assertTrue(self.check(manifest, reports, source))

    def test_synthetic_or_changed_parking_and_bootstrap_cannot_substitute(self):
        for field, value in (("native_type", "SyntheticParking"), ("evidence", ""), ("chunk", [99, 99]), ("id", "legacy/parking")):
            with self.subTest(field=field):
                manifest, reports, source = fixture()
                for index in (0, 2): reports[index]["infrastructure"]["endpoints"][0][field] = value
                self.assertTrue(self.check(manifest, reports, source))
        manifest, reports, source = fixture(); reports[2]["infrastructure"]["initial_capital"] *= 2
        self.assertTrue(self.check(manifest, reports, source))

    def test_taxi_must_charge_once_travel_continuously_and_arrive_with_its_rider(self):
        for field, value in (("balance_after", 1000), ("rider_continuous", False), ("travelled", 51), ("maximum_step", 2),
                             ("ticks", 4001), ("arrival_status", "WAITING"), ("travelled", float("nan"))):
            with self.subTest(field=field):
                manifest, reports, source = fixture()
                for index in (0, 2): reports[index]["journeys"][0][field] = value
                self.assertTrue(self.check(manifest, reports, source))

    def test_canonical_endpoint_order_does_not_choose_the_outward_direction(self):
        manifest, reports, source = fixture()
        for index in (0, 2): reports[index]["infrastructure"]["endpoints"].reverse()
        self.assertEqual([], self.check(manifest, reports, source))
        for wrong in ("same_direction", "same_endpoint", "foreign_endpoint"):
            with self.subTest(defect=wrong):
                manifest, reports, source = fixture()
                for index in (0, 2):
                    outward, back = reports[index]["journeys"]
                    if wrong == "same_direction": back["origin"], back["destination"] = outward["origin"], outward["destination"]
                    elif wrong == "same_endpoint": outward["destination"] = outward["origin"]
                    else: outward["origin"] = "native-parking/"+"9"*64
                self.assertTrue(self.check(manifest, reports, source))

    def test_original_freight_funds_refs_and_live_body_must_survive_reopen(self):
        for field, value in (("entity", uid(88)), ("balance", 1000), ("escrow", 0), ("elapsed", 21),
                             ("parcel_item", "replacement"), ("route_references", ["synthetic"]), ("manifest", "9"*64)):
            with self.subTest(field=field):
                manifest, reports, source = fixture(); reports[2]["custody"]["saved"][field] = value
                self.assertTrue(self.check(manifest, reports, source))
        manifest, reports, source = fixture()
        for index in (0, 2): reports[index]["custody"]["saved"]["manifest"] = "9"*64
        self.assertTrue(self.check(manifest, reports, source))
        manifest, reports, source = fixture()
        for index in (0, 2): reports[index]["custody"]["saved"]["route_references"][-2] = "native-road/v1/"+"0"*64+"/3"
        self.assertTrue(self.check(manifest, reports, source))

    def test_no_player_hold_cannot_advance_fare_escrow_clock_or_native_position(self):
        for field, value in (("ticks", 39), ("players", 1), ("after_progress", 17), ("after_elapsed", 21),
                             ("after_escrow", 0), ("after_balance", 1000), ("after_position", [16.51, 70, .5]), ("final_speed", .02)):
            with self.subTest(field=field):
                manifest, reports, source = fixture(); reports[2]["offscreen_hold"][field] = value
                self.assertTrue(self.check(manifest, reports, source))
        manifest, reports, source = fixture()
        reports[2]["offscreen_hold"].update(before_position=[64, 70, 0], after_position=[64, 70, 0])
        self.assertTrue(self.check(manifest, reports, source))

    def test_missing_or_malformed_owner_objects_fail_closed(self):
        for index in range(4):
            for wrong in (None, [], "passed", 1):
                with self.subTest(index=index, wrong=wrong):
                    manifest, reports, source = fixture(); reports[index] = wrong
                    self.assertTrue(self.check(manifest, reports, source))
        manifest, reports, source = fixture(); manifest["built_runtime_sha256"] = 1
        self.assertTrue(self.check(manifest, reports, source))

    def test_claim_must_preserve_thirteen_named_diamonds_and_deny_duplicates(self):
        for field, value in (("claimed_stack", "other cargo"), ("claimed_stack_summary", {"item": "minecraft:diamond", "count": 12}),
                             ("duplicate_claim_denied", False), ("trip_retired", False), ("trip_status", "WAITING"),
                             ("escrow", 3), ("entity", uid(66)), ("maximum_step", 2), ("balance", 988)):
            with self.subTest(field=field):
                manifest, reports, source = fixture(); reports[2]["custody"]["final"][field] = value
                self.assertTrue(self.check(manifest, reports, source))

    def test_every_original_owner_file_is_required_before_recovery(self):
        for owner in proof.OWNER_NAMES | {"playerdata/"+uid(2)+".dat"}:
            for defect in ("missing", "changed"):
                with self.subTest(owner=owner, defect=defect):
                    manifest, reports, source = fixture()
                    if defect == "missing": reports[2]["loaded_owner_sha256"].pop(owner)
                    else: reports[2]["loaded_owner_sha256"][owner] = "a"*64
                    self.assertTrue(self.check(manifest, reports, source))

    def test_exact_calendar_projection_covers_each_phase_and_midnight(self):
        for tick in (1, 71999, 72000, 77999, 78000, 98999, 99000, 119999, 120000, 125999, 126000, 126001):
            with self.subTest(tick=tick):
                coordinate, civil = proof.living_sample(clock(tick))
                self.assertEqual(coordinate, tick)
                self.assertEqual(civil, clock(tick)["ecology_day"])

    def test_clock_permission_epoch_fraction_cold_start_and_elapsed_domain_are_strict(self):
        defects = ("permission", "denial", "epoch", "fraction", "native_fraction", "rate", "solar", "transport", "offline", "movement", "ecology")
        for defect in defects:
            with self.subTest(defect=defect):
                manifest, reports, source = fixture(); first = reports[0]["living_time"]; second = reports[2]["living_time"]
                if defect == "permission": first["command_permission_level"] = 2
                elif defect == "denial": first["permission_denial"]["after"]["settings_revision"] += 1
                elif defect == "epoch": second["cold_start"]["epoch"] = uid(88)
                elif defect == "fraction": first["after_motion"]["position"]["numerator"] = "99"
                elif defect == "native_fraction": first["after_motion"]["native_fraction_bits"] = 1
                elif defect == "rate": first["after_motion"]["native_rate_bits"] = 1065353216
                elif defect == "solar": first["after_motion"]["day_time"] += 1
                elif defect == "transport": first["after_motion"]["transport_seconds"] = first["after_motion"]["day_time"]//20
                elif defect == "offline": second["cold_start"] = clock(401)
                elif defect == "movement": first["movement_ticks"] -= 1
                else: second["after_reopen_ticks"]["ecology_day"] += 1
                self.assertTrue(self.check(manifest, reports, source))

    def test_world_paths_cannot_escape_or_replace_another_fixture(self):
        with tempfile.TemporaryDirectory() as value, patch.object(proof, "ROOT", Path(value)):
            root = Path(value); (root/"addon/build").mkdir(parents=True)
            permitted = root/"addon/build/city-parking-native-test"
            self.assertEqual(proof.proof_directory(permitted), permitted)
            for bad in (root/"other", root/"addon/build/city-road-native-test", root/"addon/build/city-parking-native-../world"):
                with self.subTest(path=bad), self.assertRaises(ValueError): proof.proof_directory(bad)
            for relative in ("../other.dat", "/etc/passwd", "data\\owner.dat"):
                with self.subTest(relative=relative), self.assertRaises(ValueError): proof.world_file(permitted, relative)

    def test_preparation_retains_every_exact_native_owner_before_reopen(self):
        manifest, reports, source = fixture()
        with tempfile.TemporaryDirectory() as value, patch.object(proof, "ROOT", Path(value)):
            directory = Path(value)/"addon/build/city-parking-native-files"
            directory.mkdir(parents=True)
            for relative in reports[1]["owners_sha256"]:
                path = directory/"world"/relative; path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(("original owner "+relative).encode())
                reports[1]["owners_sha256"][relative] = proof.digest(path)
            (directory/"world/level.dat").write_bytes(b"original native level")
            reports[1]["level_file_sha256"] = proof.digest(directory/"world/level.dat")
            (directory/"city-parking-source.json").write_text(json.dumps(manifest))
            (directory/"city-parking-native.marker").write_text(manifest["run_id"]+"\n")
            (directory/"city-parking-fresh.json").write_text(json.dumps(reports[0]))
            reports[1]["report_sha256"] = proof.digest(directory/"city-parking-fresh.json")
            (directory/"city-parking-fresh-stopped.json").write_text(json.dumps(reports[1]))
            with patch.object(proof, "source_manifest", return_value=deepcopy(manifest)), \
                    patch.object(proof.commissioning, "verify_files", return_value={}):
                runner.checkpoint_reopen_launch(directory, source)
                proof.prepare(directory, source, "reopen", proof.PROFILE)
            for relative, checksum in {**reports[1]["owners_sha256"], "level.dat": reports[1]["level_file_sha256"]}.items():
                self.assertEqual(proof.digest(directory/"original-native-owners"/relative), checksum)
                self.assertEqual((directory/"world"/relative).read_bytes(), (directory/"original-native-owners"/relative).read_bytes())
            # A native owner change before a launch cannot be hidden by the
            # earlier retained copy or a passing self-reported receipt.
            for relative in (*reports[1]["owners_sha256"], "level.dat"):
                with self.subTest(owner=relative):
                    path=directory/"world"/relative; original=path.read_bytes(); path.write_bytes(b"changed")
                    with patch.object(proof, "source_manifest", return_value=deepcopy(manifest)), \
                            patch.object(proof.commissioning, "verify_files", return_value={}), self.assertRaises(ValueError):
                        proof.prepare(directory, source, "reopen", proof.PROFILE)
                    path.write_bytes(original)

    def test_isolated_resources_and_ci_preserve_original_road_bounds_and_steps(self):
        root=Path(__file__).resolve().parents[1]
        resource=root/"addon/src/cityParkingTest/resources"
        metadata=tomllib.loads((resource/"META-INF/neoforge.mods.toml").read_text())
        self.assertEqual(metadata["mods"][0]["modId"], "huntersgates_city_parking_test")
        dependencies={row["modId"]: row for row in metadata["dependencies"]["huntersgates_city_parking_test"]}
        self.assertEqual(dependencies["automobility"]["versionRange"], "[0.5.0.b]")
        self.assertEqual(dependencies["hunter_society"]["versionRange"], "[0.17.0.14]")
        self.assertTrue(all(row["side"]=="SERVER" and row["type"]=="required" for row in dependencies.values()))
        self.assertEqual(metadata["mixins"], [{"config": "huntersgates.city-parking-test.cuts.mixins.json"}])
        old=root/"addon/src/cityRoadTest/resources/data/huntersgates_city_road_test/cityworld/world_settings/native_roads.json"
        new=resource/"data/huntersgates_city_parking_test/cityworld/world_settings/native_parking.json"
        self.assertEqual(json.loads(old.read_text()), json.loads(new.read_text()))
        workflow=(root/".github/workflows/modern-city-overhaul.yml").read_text()
        leaf=workflow.split("  native-street-navigation:",1)[1].split("  native-regressions:",1)[0]
        self.assertIn("timeout-minutes: 35", leaf)
        for task in ("runCityRoadNative", "runCityRoadNativeReopen"):
            self.assertIn("./gradlew --no-daemon -PcityProviderPreview=true -PfullPackRuntime=true -PtransportRuntime=true -PcityPreviewRun=integration :"+task, leaf)
        self.assertLess(leaf.index("verify_native_street_navigation.py"), leaf.index("run_native_parking_transport.py"))
        self.assertIn('verify_native_parking_transport.py --directory addon/build/city-parking-native-integration --expected-source "$GITHUB_SHA"', leaf)
        self.assertIn('addon/build/city-parking-native-integration/original-native-startup/', leaf)


if __name__ == "__main__":
    unittest.main()
