"""Synthetic parser controls only; these are never native restart evidence."""
from copy import deepcopy
import gzip
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_development_restart as reader
from test_development_restart_evidence import receipts as original_receipts
from test_growth_journey_evidence import complete_receipt
from test_confirmed_cargo_restart_evidence import Longs, raw_nbt


def receipts():
    cut, resume, host = deepcopy(original_receipts())
    journey = complete_receipt()
    identity = dict(target=reader.GROWTH_TARGET, supplier=reader.GROWTH_SUPPLIER, anchor=reader.GROWTH_SUPPLIER,
        reservation_fingerprint="d" * 64, project_reservation_fingerprint="d" * 64,
        infrastructure_fingerprint="a" * 64, generation_fingerprint="a" * 64,
        growth_fingerprint="e" * 64, road_fingerprint="b" * 64, road_palette="legacy_concrete_half_steps_v2",
        growth_reservations=1, search_cursor=17, growth_search=[dict(country=0, city=0, kind="SHOP", cursor=17)],
        frontage=[-2, 72, 7], entrance=[0, 73, 7], footprint=[0, 0, 15, 15], ground_y=72,
        facing="WEST", template_policy="modern_furnished_city_extension_v1",
        development_ids=["f/0/0/shop/0", reader.GROWTH_TARGET],
        original_shop=dict(facility="f/0/0/shop/0", steps=393, cursor=393, cargo=0, escrow=0,
                           commissioned=True, observed_sales=128, property=True, business=True))
    cells = []
    for event in journey["events"]:
        if event["type"] != "placement": continue
        step = event["cursor_before"]
        for cell in event["cells"]:
            cells.append(dict(step=step, item=event["item"], position=deepcopy(cell["position"]), paid=step == 0,
                block=event["item"] if step == 0 else "minecraft:air", properties={},
                expected_block=event["item"], block_entity=False))
    admission = {key: deepcopy(journey[key]) for key in ("prerequisite", "demand", "reservation", "opening")}
    admission.update(purchases=deepcopy(journey["purchases"][:6]), events=deepcopy(journey["events"][:2]),
                     wage_receipts=deepcopy(journey["wage_receipts"][:1]), pickups=1, observed_cursor=1)
    common = dict(scenario="growth", target=reader.GROWTH_TARGET, supplier=reader.GROWTH_SUPPLIER, anchor=reader.GROWTH_SUPPLIER,
        expected_steps=651, expected_commitment=5651, build_tick_limit=23999, resume_tick_limit=2400,
        source_items=617, source_materials=deepcopy(reader.GROWTH_SOURCE), growth=identity,
        road_chunk_proofs={"0": "b" * 64}, native_cells=cells, growth_admission=admission,
        saved_presence=dict(density=1, person_cursor=9),
        money=10_000_000, build_started=90, build_cycle=1)
    cut.update(deepcopy(common)); resume.update(deepcopy(common)); host["scenario"] = "growth"
    cut.update(cursor=1, cargo=33, cargo_item="minecraft:smooth_stone", escrow=5650, saved_time=142, last_placement=141)
    resume.update(cursor=34, cargo=0, cargo_item="", escrow=5617, initial_cursor=1, initial_cargo=33,
        initial_escrow=5650, initial_money=cut["money"], boot_time=142, saved_time=803, normal_view_materialized_tick=143,
        last_placement=802, exact_saved_growth_loaded=True, exact_saved_native_cells_loaded=True,
        loaded_immutable_road_view_reattached=True, native_growth_access_ready_after_reload=True,
        native_growth_activation=dict(tick=143, wait_ticks=1, chunk_count=120, entities_loaded=120, entity_ticking=120,
                                      person_cursor=9, density=1, saved_feet_entities_loaded=True, saved_feet_entity_ticking=True),
        placements=[dict(tick=162 + i * 20, paid_tick=162 + i * 20, cursor=2 + i, cargo=32 - i,
                         escrow=5649 - i, money=cut["money"], item="minecraft:smooth_stone",
                         position=deepcopy(cells[1 + i]["position"])) for i in range(33)])
    for cell in resume["native_cells"]:
        if cell["step"] < 34: cell.update(paid=True, block="minecraft:smooth_stone")
    return cut, resume, host


class GrowthRestartReaderTests(unittest.TestCase):
    def test_complete_synthetic_pair_retains_narrow_scope_and_original_values(self):
        result = reader.verify_growth_pair(*receipts())
        self.assertEqual(result["paid_placements"], 33)
        self.assertEqual(result["remaining_source_items"], 617)
        self.assertEqual(result["automatic_admission"]["funded_commitment"], 5651)
        self.assertIn("no full-annex", result["scope"])
        original = reader.verify_pair(*original_receipts())
        self.assertEqual(original["paid_placements"], 17)
        self.assertEqual(original["remaining_source_items"], 374)

    def test_growth_metadata_cannot_relax_original_default_or_explicit_reader(self):
        for scenario in (None, "original", "growth", "unknown"):
            cut, resume, host = receipts()
            for row in (cut, resume, host):
                if scenario is None: row.pop("scenario")
                else: row["scenario"] = scenario
            with self.subTest(scenario=scenario), self.assertRaises(ValueError): reader.verify_pair(cut, resume, host)
        cut, resume, host = original_receipts()
        for row in (cut, resume, host): row["scenario"] = "growth"
        with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_growth_requires_explicit_host_and_both_native_scenarios(self):
        for index in range(3):
            for scenario in (None, "original", "unknown"):
                rows = list(receipts())
                if scenario is None: rows[index].pop("scenario")
                else: rows[index]["scenario"] = scenario
                with self.subTest(index=index, scenario=scenario), self.assertRaises(ValueError): reader.verify_growth_pair(*rows)

    def test_early_cut_keeps_original_deadlines_not_full_journey_allowance(self):
        for key, value in (("build_tick_limit", 39755), ("resume_tick_limit", 2401), ("boot_time", 143),
                           ("saved_time", 2542), ("build_cycle", 2), ("tick_rate", 100)):
            cut, resume, host = receipts(); resume[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        cut, resume, host = original_receipts(); cut["build_tick_limit"] = 39755
        with self.assertRaises(ValueError): reader.verify_pair(cut, resume, host)

    def test_cargo_invoice_and_source_cannot_be_replayed_or_substituted(self):
        for key, value in (("cursor", 35), ("cargo", 1), ("escrow", 5618), ("source_items", 618),
                           ("worker_gold", 290), ("wages", 90), ("initial_cargo", 34), ("initial_money", 10_000_001),
                           ("money", 10_000_001), ("cargo_item", "minecraft:smooth_stone")):
            cut, resume, host = receipts(); resume[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        cut, resume, host = receipts(); resume["source_materials"]["minecraft:smooth_stone"] += 1
        with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_actual_native_process_world_and_original_owners_required(self):
        cases = [("pid", 101), ("process_started", "2026-12-06T20:00:00Z"), ("world", "/other/native-world"),
                 ("native_stop_returned", False), ("checkpoint_nbt_sha256", "c" * 64),
                 ("same_logical_worker", "920a220c-c46b-4e93-b9db-697ea45679d0")]
        for key, value in cases:
            cut, resume, host = receipts(); resume[key] = value
            if key == "pid": host["resume_pid"] = value
            with self.subTest(key=key), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        cut, resume, host = receipts(); del resume["owner_sha256"]["data/huntersgates_infrastructure.dat"]
        with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_growth_load_cannot_be_replaced_by_fixture_recreation(self):
        for key in ("exact_saved_services_loaded", "exact_saved_infrastructure_loaded", "native_playerdata_loaded", "original_body_absent",
                    "exact_saved_growth_loaded", "exact_saved_native_cells_loaded", "loaded_immutable_road_view_reattached", "native_growth_access_ready_after_reload"):
            cut, resume, host = receipts(); resume[key] = False
            with self.subTest(key=key), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_activation_requires_all_original_sections_and_saved_feet_ready(self):
        for key, value in (("entities_loaded", 119), ("entity_ticking", 119), ("chunk_count", 0),
                           ("saved_feet_entities_loaded", False), ("saved_feet_entity_ticking", False),
                           ("entities_loaded", 120.0), ("saved_feet_entity_ticking", 1)):
            cut, resume, host = receipts(); resume["native_growth_activation"][key] = value
            with self.subTest(key=key, value=value), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        for missing in ("native_growth_activation", "saved_presence"):
            cut, resume, host = receipts(); del resume[missing]
            with self.subTest(missing=missing), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_native_attachment_cannot_change_presence_or_precede_loaded_state(self):
        for key, value in (("density", 2), ("person_cursor", 10), ("person_cursor", 9.0),
                           ("tick", 141), ("tick", 144), ("tick", 2542), ("wait_ticks", 0)):
            cut, resume, host = receipts(); resume["native_growth_activation"][key] = value
            with self.subTest(key=key, value=value), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        cut, resume, host = receipts(); resume["saved_presence"]["person_cursor"] = 10
        with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        cut, resume, host = receipts()
        for row in (cut, resume): row["saved_presence"]["density"] = 2
        resume["native_growth_activation"]["density"] = 2
        with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_actual_native_presence_owner_and_forced_count_bind_receipt(self):
        with tempfile.TemporaryDirectory() as directory:
            case = Path(directory); cut, resume, host = receipts()
            native_presence_fixture(case, cut, resume)
            result = reader.verify_growth_native_presence(case, cut, resume)
            self.assertEqual((result["original_forced_chunks"], result["person_cursor"], result["density"]), (120, 9, 1))
            for kind in ("cursor", "count"):
                a, b = deepcopy(cut), deepcopy(resume)
                if kind == "cursor":
                    a["saved_presence"]["person_cursor"] = b["saved_presence"]["person_cursor"] = 10
                    b["native_growth_activation"]["person_cursor"] = 10
                else:
                    for key in ("chunk_count", "entities_loaded", "entity_ticking"): b["native_growth_activation"][key] = 119
                # Matching JSON claims cannot replace the immutable native owner.
                reader.verify_growth_activation(a, b)
                with self.subTest(kind=kind), self.assertRaises(ValueError): reader.verify_growth_native_presence(case, a, b)

    def test_changed_native_owner_duplicate_chunks_and_witness_identity_are_rejected(self):
        changes = (lambda witness, owner: witness["chunks"].__setitem__(1, witness["chunks"][0]),
                   lambda witness, owner: witness.update(saved_time=143),
                   lambda witness, owner: witness.update(run="c80c0fe1-0322-4859-973d-c6273c2e8c10"),
                   lambda witness, owner: owner.update(citylife=json.dumps(dict(density=1, personCursor=10)).encode()),
                   lambda witness, owner: witness["services"].update(citylife='{"density":1,"personCursor":9}'))
        for change in changes:
            with tempfile.TemporaryDirectory() as directory:
                case = Path(directory); cut, resume, host = receipts()
                native_presence_fixture(case, cut, resume, change)
                with self.assertRaises(ValueError): reader.verify_growth_native_presence(case, cut, resume)

    def test_saved_search_reservation_road_and_old_shop_are_immutable(self):
        for key, value in (("search_cursor", 18), ("reservation_fingerprint", "f" * 64),
                           ("generation_fingerprint", "f" * 64), ("road_fingerprint", "f" * 64),
                           ("development_ids", [reader.GROWTH_TARGET]), ("entrance", [0, 73, 8])):
            cut, resume, host = receipts(); resume["growth"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        for mutate in (lambda row: row["original_shop"].update(cursor=392),
                       lambda row: row["growth_search"].append(deepcopy(row["growth_search"][0])),
                       lambda row: row.update(search_cursor=8192),
                       lambda row: row.update(project_reservation_fingerprint="f" * 64)):
            cut, resume, host = receipts(); mutate(cut["growth"]); resume["growth"] = deepcopy(cut["growth"])
            with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        cut, resume, host = receipts(); resume["road_chunk_proofs"]["0"] = "f" * 64
        with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_full_native_cells_reject_authored_prefix_foreign_blocks_and_duplicates(self):
        for index, changes in ((34, {"paid": True, "block": "minecraft:smooth_stone"}),
                               (1, {"paid": False, "block": "minecraft:air"}),
                               (50, {"block": "minecraft:gold_block"}), (0, {"block_entity": True}),
                               (0, {"properties": {"made_up": "true"}}), (0, {"position": [1, 72, 0]})):
            cut, resume, host = receipts(); resume["native_cells"][index].update(changes)
            with self.subTest(index=index, changes=changes), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        cut, resume, host = receipts(); resume["native_cells"].append(deepcopy(resume["native_cells"][0]))
        with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_each_payment_binds_exact_original_cell_and_cadence(self):
        for key, value in (("position", [0, 72, 0]), ("item", "minecraft:white_concrete"),
                           ("cargo", 33), ("escrow", 5650), ("paid_tick", 160), ("money", 10_000_001)):
            cut, resume, host = receipts(); resume["placements"][0][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        cut, resume, host = receipts(); resume["placements"].pop()
        with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_automatic_admission_demands_actual_sales_and_treasury_debit(self):
        for mutate in (lambda row: row["demand"].update(incremental_paid_sales=127),
                       lambda row: row["purchases"][0].update(wallet_after=999),
                       lambda row: row["reservation"].update(installed_cells=1),
                       lambda row: row["opening"]["before"].update(public=999999),
                       lambda row: row["opening"].update(reservation_fingerprint="f" * 64),
                       lambda row: row["prerequisite"].update(authored_paid_checkpoint=False),
                       lambda row: row["events"][0].update(cargo_after=35),
                       lambda row: row["events"][1]["money"].update(supplier_cash=999),
                       lambda row: row["wage_receipts"][0].update(amount=90)):
            cut, resume, host = receipts(); mutate(cut["growth_admission"]); resume["growth_admission"] = deepcopy(cut["growth_admission"])
            with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_type_aliases_and_nonfinite_movement_do_not_qualify(self):
        for key, value in (("cursor", 34.0), ("cargo", False), ("initial_cursor", True), ("build_cycle", True),
                           ("money", 10_000_000.0), ("walked", float("inf")), ("largest_step", float("nan"))):
            cut, resume, host = receipts(); resume[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)
        cut, resume, host = receipts(); resume["native_cells"][0]["step"] = False
        with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_search_identity_keeps_original_32_country_9_city_bounds(self):
        for country, city, valid in ((31, 8, True), (32, 8, False), (31, 9, False)):
            cut, resume, host = receipts()
            cut["growth"]["growth_search"].append(dict(country=country, city=city, kind="HOUSE", cursor=8191))
            resume["growth"] = deepcopy(cut["growth"])
            with self.subTest(country=country, city=city):
                if valid: reader.verify_growth_pair(cut, resume, host)
                else:
                    with self.assertRaises(ValueError): reader.verify_growth_pair(cut, resume, host)

    def test_growth_preparation_binds_its_native_and_reader_inputs(self):
        manifest = prepared_growth_manifest()
        reader.verify_growth_manifest(manifest)
        for section, suffix in (("source_files", "NativeSocietyGrowthJourneyGameTests.java"),
                                ("source_files", "test_growth_restart_evidence.py"),
                                ("compiled_files", "InfrastructureGrowthPlanner.class")):
            candidate = deepcopy(manifest)
            key = next(key for key in candidate[section] if key.endswith("/" + suffix)); del candidate[section][key]
            with self.subTest(section=section, suffix=suffix), self.assertRaises(ValueError): reader.verify_growth_manifest(candidate)

    def test_original_json_objects_cannot_hide_duplicate_or_nonfinite_values(self):
        for raw in (b'{"scenario":"original","scenario":"growth"}', b'{"money":NaN}', b'[]'):
            with self.subTest(raw=raw), self.assertRaises(ValueError): reader.read_object(raw)

    def test_run_dispatch_keeps_explicit_scenario_and_original_file_hash_chain(self):
        # Only the already-tested preparation-format reader is stubbed here.
        # The scenario reader, native-file chain, source and host checks execute.
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory); case = root / "native-case"; world = case / "native-world"
            cut, resume, host = receipts()
            payload = b"synthetic owner bytes, not native execution evidence"
            checksum = hashlib.sha256(payload).hexdigest()
            for row in (cut, resume):
                row["world"] = str(world); row["checkpoint_nbt_sha256"] = checksum
                row["owner_sha256"] = dict.fromkeys(row["owner_sha256"], checksum)
            for name in cut["owner_sha256"]:
                for folder in (case / "checkpoint-native-files", world):
                    path = folder / name; path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(payload)
            (case / "checkpoint.nbt").write_bytes(payload)
            native_presence_fixture(case, cut, resume)
            # This dispatcher control retains identical synthetic Society bytes
            # for its final owner; gameplay progression is checked separately.
            (world / "data/hunter_society.dat").write_bytes((case / "checkpoint-native-files/data/hunter_society.dat").read_bytes())
            resume["owner_sha256"]["data/hunter_society.dat"] = cut["owner_sha256"]["data/hunter_society.dat"]
            for name, row in (("checkpoint-result.json", cut), ("resume-result.json", resume)):
                (case / name).write_text(json.dumps(row))
            manifest_path = root / "prepared-source.json"; manifest_path.write_text(json.dumps(prepared_growth_manifest()))
            manifest_hash = reader.digest(manifest_path)
            host.update(schema=1, status="passed", source="a" * 40, source_mode="exact_committed",
                        prepared_manifest_sha256=manifest_hash, before_resume_owner_sha256=cut["owner_sha256"])
            report = root / "host-result.json"
            with patch.object(reader, "verify_manifest", return_value={"sha256": manifest_hash}):
                report.write_text(json.dumps(host))
                self.assertEqual(reader.verify_run(report, "a" * 40)["scenario"], "growth")
                for scenario in (None, "original", "unknown"):
                    candidate = dict(host)
                    if scenario is None: candidate.pop("scenario")
                    else: candidate["scenario"] = scenario
                    report.write_text(json.dumps(candidate))
                    with self.subTest(scenario=scenario), self.assertRaises(ValueError): reader.verify_run(report, "a" * 40)
                report.write_text(json.dumps(host))
                (world / "data/hunter_society.dat").write_bytes(payload + b"changed")
                with self.assertRaises(ValueError): reader.verify_run(report, "a" * 40)


def prepared_growth_manifest():
    source = {f"source/{index}.java": "a" * 64 for index in range(100)}
    compiled = {f"classes/{index}.class": "b" * 64 for index in range(100)}
    for name in ("NativeSocietyGrowthJourneyGameTests.java", "NativeGrowthCycleObservation.java",
                 "InfrastructureGrowthPlanner.java", "InfrastructureSavedData.java", "CityGrowthDevelopment.java",
                 "verify_development_restart.py", "verify_confirmed_cargo_restart.py", "test_growth_restart_evidence.py"):
        source["qualified/" + name] = "a" * 64
    for name in ("NativeSocietyGrowthJourneyGameTests.class", "InfrastructureGrowthPlanner.class"):
        compiled["qualified/" + name] = "b" * 64
    return dict(source_files=source, compiled_files=compiled)


def native_presence_fixture(case, cut, resume, change=None):
    """Minimal native-format witness/owner for reader controls, never execution."""
    services = dict(schema=3, citylife=json.dumps(dict(density=1, personCursor=9)).encode())
    witness = dict(run=cut["run"], scenario="growth", seed=606, saved_time=cut["saved_time"],
                   chunks=Longs(range(120)), services=deepcopy(services))
    owner = deepcopy(services)
    if change: change(witness, owner)
    case.mkdir(parents=True, exist_ok=True)
    witness_file = case / "checkpoint.nbt"
    witness_file.write_bytes(gzip.compress(raw_nbt(witness), mtime=0))
    owner_file = case / "checkpoint-native-files/data/hunter_society.dat"
    owner_file.parent.mkdir(parents=True, exist_ok=True)
    owner_file.write_bytes(gzip.compress(raw_nbt(dict(data=dict(huntersgates_society_services=owner))), mtime=0))
    cut["checkpoint_nbt_sha256"] = resume["checkpoint_nbt_sha256"] = reader.digest(witness_file)
    cut["owner_sha256"]["data/hunter_society.dat"] = reader.digest(owner_file)


if __name__ == "__main__":
    unittest.main()
