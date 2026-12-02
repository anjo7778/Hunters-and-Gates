"""Synthetic protocol controls for complete native city support evidence.

These small inputs and fixture encoders test validation rules. They are never
treated as Minecraft generation, block-predicate, screenshot or acceptance proof.
The module imports neither rendered verifier nor their test fixtures.
"""
from copy import deepcopy
import hashlib
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import city_physical_evidence as physical

MISSING = -(1 << 31)


def synthetic_facts(specifications=None):
    specifications = specifications or [(0, 0, [0, 0, 1, 0]), (0, 1, [20, 0, 21, 0]), (0, 2, [40, 0, 40, 0])]
    return {"geometry_fingerprint": "a" * 64, "fingerprint": "b" * 64,
            "sites": [{"country_id": country, "city_id": city, "chunk_bounds": bounds}
                      for country, city, bounds in specifications],
            "decisions": [{"country_id": country, "city_id": city, "outcome": "READY"}
                          for country, city, _ in specifications]}


def _fixture_coverage(facts, selected):
    admitted = {(d["country_id"], d["city_id"]) for d in facts["decisions"] if d["outcome"] in ("READY", "RELOCATED")}
    remaining = [site for site in facts["sites"] if (site["country_id"], site["city_id"]) in admitted]
    requested = admitted if selected is None else {(0, city) for city in selected}
    groups = []
    while remaining:
        group = [remaining.pop()]
        while True:
            connected = []
            for candidate in remaining:
                a = candidate["chunk_bounds"]
                for member in group:
                    b = member["chunk_bounds"]
                    if max(a[0] - b[2], b[0] - a[2], a[1] - b[3], b[1] - a[3]) <= 11:
                        connected.append(candidate)
                        break
            if not connected:
                break
            group.extend(connected)
            remaining = [site for site in remaining if site not in connected]
        if any((site["country_id"], site["city_id"]) in requested for site in group):
            groups.append(group)
    protected, hashes = set(), []
    for group in groups:
        cells = set()
        for site in group:
            west, north, east, south = site["chunk_bounds"]
            cells |= {(x, z) for x in range(west, east + 1) for z in range(north, south + 1)}
        canonical = f"canonical_native_city_v1\n{facts['geometry_fingerprint']}\n{facts['fingerprint']}\n"
        canonical += "".join(f"{x},{z}\n" for x, z in sorted(cells, key=lambda p: (p[1], p[0])))
        hashes.append(hashlib.sha256(canonical.encode()).hexdigest())
        protected |= cells
    observed = set(protected)
    for x, z in protected:
        observed.update((xx, zz) for xx in range(x - 1, x + 2) for zz in range(z - 1, z + 2))
    return protected, observed, sorted(hashes)


def _foundation(kind="street", floors=None, anchors=None, ground=71):
    if floors is None:
        floors = [MISSING if kind == "not_constructed" else 71] * 256
    if anchors is None:
        anchors = [MISSING if floor == MISSING else 69 for floor in floors]
    supported = [(f, a) for f, a in zip(floors, anchors) if f != MISSING]
    steps = []
    for z in range(16):
        for x in range(16):
            for xx, zz in ((x + 1, z), (x, z + 1)):
                if xx < 16 and zz < 16 and floors[z * 16 + x] != MISSING and floors[zz * 16 + xx] != MISSING:
                    steps.append(abs(floors[z * 16 + x] - floors[zz * 16 + xx]))
    return {"kind": kind, "ground_y": MISSING if kind == "not_constructed" else ground,
            "native_floor_y_by_zx": floors, "original_anchor_y_by_zx": anchors,
            "anchor_blocks_at_native_completion_by_zx": [None if a == MISSING else "minecraft:stone" for a in anchors],
            "supported_columns": len(supported), "new_foundation_blocks": sum(f - a - 1 for f, a in supported),
            "replaced_fluid_blocks": 0, "minimum_original_anchor_y": min((a for _, a in supported), default=MISSING),
            "maximum_anchor_gap_depth": max((f - a - 1 for f, a in supported), default=0),
            "final_support_blocks_checked": sum(f - a for f, a in supported), "failed_support_columns": 0,
            "actual_floor_min_y": min((f for f, _ in supported), default=MISSING),
            "actual_floor_max_y": max((f for f, _ in supported), default=MISSING),
            "two_block_clear_columns": len(supported), "three_block_clear_columns": len(supported),
            "wet_clearance_columns": 0, "maximum_adjacent_floor_step": max(steps, default=0),
            "adjacent_floor_steps_over_one": sum(step > 1 for step in steps)}


def _terrain(before, after):
    changes = [b - a for a, b in zip(before, after) if a != MISSING and b != MISSING]
    return {"original_surface_y_by_zx": before, "final_surface_y_by_zx": after,
            "original_wet_columns": 0, "final_wet_columns": 0,
            "cut_columns": sum(v < 0 for v in changes), "raised_columns": sum(v > 0 for v in changes),
            "maximum_cut": max([0] + [-v for v in changes]), "maximum_raise": max([0] + changes),
            "missing_solid_surface_columns": 256 - len(changes)}


def _refresh(report):
    """Independent synthetic tally using block-grid neighbors, not verifier helpers."""
    rows = {(row["chunk_x"], row["chunk_z"]): row for row in report["chunks"].values()}
    protected = {key for key, row in rows.items() if row["protected_city_chunk"]}
    foundations = [rows[key]["foundation"] for key in protected]
    report["support_columns_checked"] = sum(row["supported_columns"] for row in foundations)
    report["support_blocks_checked"] = sum(row["final_support_blocks_checked"] for row in foundations)
    for field, kind in (("building_chunks", "building"), ("street_chunks", "street"), ("native_excluded_chunks", "not_constructed")):
        report[field] = sum(row["kind"] == kind for row in foundations)
    for when in ("original", "final"):
        report[f"{when}_surface_wet_columns"] = sum(row["terrain"][f"{when}_wet_columns"] for row in rows.values())
    exterior, joins = [], []
    for cx, cz in protected:
        own = rows[cx, cz]["foundation"]
        for z in range(16):
            for x in range(16):
                floor = own["native_floor_y_by_zx"][z * 16 + x]
                if floor == MISSING:
                    continue
                for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    if 0 <= x + dx < 16 and 0 <= z + dz < 16:
                        continue
                    bx, bz = cx * 16 + x + dx, cz * 16 + z + dz
                    neighbor = bx // 16, bz // 16
                    index = (bz % 16) * 16 + bx % 16
                    if neighbor not in protected:
                        surface = rows[neighbor]["terrain"]["final_surface_y_by_zx"][index]
                        if surface != MISSING:
                            exterior.append(abs(floor - surface))
                    elif dx + dz == 1 and own["kind"] == rows[neighbor]["foundation"]["kind"] == "street":
                        other = rows[neighbor]["foundation"]["native_floor_y_by_zx"][index]
                        if other != MISSING:
                            joins.append(abs(floor - other))
    report["edge_metrics"] = {"city_boundary_columns": len(exterior),
        "maximum_city_floor_to_exterior_surface_step": max(exterior, default=0),
        "exterior_fluid_at_or_above_city_floor_columns": 0, "street_chunk_join_pairs": len(joins),
        "maximum_street_chunk_join_step": max(joins, default=0), "street_chunk_join_steps_over_one": sum(v > 1 for v in joins),
        "acceptance": "reported actual grade/water/clearance metrics; parks, stairs and native structures do not share a universal flatness threshold"}


def synthetic_physical_output(facts, selected_site_ids=None, reopened_keys=None, observed_full_results=None, native_samples=None):
    """Shared synthetic negative-fixture encoder; this is never runtime evidence."""
    protected, observed, domains = _fixture_coverage(facts, selected_site_ids)
    chunks = {}
    first = min(protected, key=lambda p: (p[1], p[0]))
    for x, z in sorted(observed, key=lambda p: (p[1], p[0])):
        owns = (x, z) in protected
        row = {"chunk_x": x, "chunk_z": z, "protected_city_chunk": owns,
               "terrain": _terrain([70] * 256, [71 if owns else 70] * 256)}
        if owns:
            kind = "building" if (x, z) == first else "street"
            row.update(native_city=True, native_building=kind == "building", direct_structure_avoidance=False,
                       foundation=_foundation(kind))
        chunks[f"{x},{z}"] = row
    for key, sample in (native_samples or {}).items():
        row = chunks[key]
        if not row["protected_city_chunk"]:
            raise ValueError("Synthetic native sample is outside the protected city proof")
        city, building = sample["native_city"], sample["native_building"] is not None
        ground = sample["ground_y"]
        kind = ("building" if building else "street") if city else "not_constructed"
        foundation = _foundation(kind, floors=[ground] * 256, anchors=[ground - 2] * 256, ground=ground) if city else _foundation(kind)
        row.update(native_city=city, native_building=building, direct_structure_avoidance=False, foundation=foundation)
        row["terrain"] = _terrain([70] * 256, [ground if city else 70] * 256)
    report = {"schema": 1, "status": "passed", "minimum_build_y": -64, "maximum_build_y_exclusive": 320,
        "selected_domain_ids": domains, "protected_chunks": len(protected), "observed_city_and_rim_chunks": len(observed),
        "captured_original_chunks": len(observed), "captured_native_selections": len(protected),
        "completed_native_foundations": len(protected),
        "observed_existing_full_results": len(protected) if observed_full_results is None else observed_full_results,
        "additional_chunk_requests": 0, "additional_tickets": 0, "duplicates": 0, "error_count": 0, "errors": [],
        "stopped": True, "reopened_chunks": {}, "all_selected_writer_batches_complete": True,
        "original_anchor_source": "dry full sturdy positions captured in actual CARVERS chunks before every FEATURES operation",
        "failed_support_columns": 0, "failure_examples": [], "chunks": chunks,
        "surface_metric": "highest dry full sturdy block excluding leaves/logs; water above it; full native columns before FEATURES and after all selected writers, not sampled generator heights",
        "scope": "every column of complete selected protected footprints and their one-chunk writer rim; original floor/anchor planes survive in plain metadata; no extra chunk/FULL requests or tickets"}
    _refresh(report)
    for key in sorted(reopened_keys or ()):
        foundation = chunks[key]["foundation"]
        report["reopened_chunks"][key] = {"in_scope": True, "support_columns_checked": foundation["supported_columns"],
            "support_blocks_checked": foundation["final_support_blocks_checked"], "failed_support_columns": 0,
            "failure_examples": [], "passed": True}
    return report


class CityPhysicalEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.facts = synthetic_facts()
        self.report = synthetic_physical_output(self.facts)

    def reject(self, mutate, report=None, facts=None, **kwargs):
        value = deepcopy(self.report if report is None else report)
        mutate(value)
        with self.assertRaises(ValueError):
            physical.validate_physical_output(value, facts or self.facts, **kwargs)

    def test_complete_planes_and_summed_support_are_validated(self):
        result = physical.validate_physical_output(self.report, self.facts)
        self.assertEqual(result["protected_keys"], {"0,0", "1,0", "20,0", "21,0", "40,0"})
        self.assertEqual(result["support_columns_checked"], 5 * 256)
        self.assertEqual(result["support_blocks_checked"], 5 * 512)
        self.assertEqual(self.report["edge_metrics"]["street_chunk_join_pairs"], 16)

    def test_shared_synthetic_encoder_aligns_sample_ownership_and_ground(self):
        samples = {"0,0": {"native_city": True, "native_building": None, "ground_y": 64},
                   "1,0": {"native_city": True, "native_building": "synthetic_building", "ground_y": 70}}
        value = synthetic_physical_output(self.facts, native_samples=samples)
        result = physical.validate_physical_output(value, self.facts)
        self.assertEqual(result["protected_chunks"]["0,0"]["foundation"]["kind"], "street")
        self.assertEqual(result["protected_chunks"]["0,0"]["foundation"]["ground_y"], 64)
        self.assertEqual(result["protected_chunks"]["1,0"]["foundation"]["kind"], "building")

    def test_transitive_domains_include_unselected_peers_without_filling_gaps(self):
        facts = synthetic_facts([(0, 0, [0, 0, 0, 0]), (0, 1, [11, 0, 11, 0]),
                                 (0, 2, [22, 0, 22, 0]), (0, 3, [34, 0, 34, 0])])
        value = synthetic_physical_output(facts, [1])
        result = physical.validate_physical_output(value, facts, [1])
        self.assertEqual(result["protected_keys"], {"0,0", "11,0", "22,0"})
        self.assertNotIn("34,0", result["observed_keys"])
        self.assertNotIn("5,0", result["observed_keys"])
        expected = "canonical_native_city_v1\n" + "a" * 64 + "\n" + "b" * 64 + "\n0,0\n11,0\n22,0\n"
        self.assertEqual(result["domain_ids"], (hashlib.sha256(expected.encode()).hexdigest(),))
        self.reject(lambda v: v["chunks"].pop("0,0"), value, facts, selected_site_ids=[1])

    def test_domain_identity_binds_survey_and_geometry(self):
        for name in ("fingerprint", "geometry_fingerprint"):
            changed = deepcopy(self.facts)
            changed[name] = "c" * 64
            self.reject(lambda v: None, facts=changed)
        self.reject(lambda v: v["selected_domain_ids"].reverse())
        self.reject(lambda v: v["selected_domain_ids"].append(v["selected_domain_ids"][0]))

    def test_schema_status_lifecycle_and_provenance_are_required(self):
        changes = {"schema": True, "status": "capturing", "stopped": False,
                   "all_selected_writer_batches_complete": False, "minimum_build_y": -65,
                   "maximum_build_y_exclusive": 321, "original_anchor_source": "sampled heights",
                   "surface_metric": "nine samples", "scope": "selected examples"}
        for key, value in changes.items():
            with self.subTest(key=key):
                self.reject(lambda v: v.__setitem__(key, value))
        self.reject(lambda v: v.pop("chunks"))
        self.reject(lambda v: v.__setitem__("failure", "hidden failure"))

    def test_all_capture_counters_and_zero_side_effects_are_checked(self):
        for name in ("protected_chunks", "observed_city_and_rim_chunks", "captured_original_chunks", "captured_native_selections",
                     "completed_native_foundations", "support_columns_checked", "support_blocks_checked", "building_chunks",
                     "street_chunks", "native_excluded_chunks", "original_surface_wet_columns", "final_surface_wet_columns"):
            with self.subTest(name=name):
                self.reject(lambda v: v.__setitem__(name, v[name] + 1))
        for name in ("additional_chunk_requests", "additional_tickets", "duplicates", "error_count", "failed_support_columns"):
            self.reject(lambda v: v.__setitem__(name, 1))
            self.reject(lambda v: v.__setitem__(name, False))
        self.reject(lambda v: v.__setitem__("errors", ["lost baseline"]))
        self.reject(lambda v: v.__setitem__("failure_examples", [{"x": 0}]))
        self.reject(lambda v: v.__setitem__("observed_existing_full_results", 0))

    def test_coordinate_coverage_has_no_missing_extra_or_relabelled_rows(self):
        self.reject(lambda v: v["chunks"].pop("-1,-1"))
        self.reject(lambda v: v["chunks"].__setitem__("00,0", v["chunks"].pop("0,0")))
        self.reject(lambda v: v["chunks"]["0,0"].__setitem__("chunk_x", True))
        self.reject(lambda v: v["chunks"]["0,0"].__setitem__("protected_city_chunk", False))
        self.reject(lambda v: v["chunks"]["-1,-1"].__setitem__("foundation", _foundation()))

    def test_floor_anchor_and_registry_planes_have_exact_masks_bounds_and_lengths(self):
        for field in ("native_floor_y_by_zx", "original_anchor_y_by_zx", "anchor_blocks_at_native_completion_by_zx"):
            self.reject(lambda v: v["chunks"]["0,0"]["foundation"][field].pop())
        mutations = (("native_floor_y_by_zx", True), ("native_floor_y_by_zx", 320),
                     ("native_floor_y_by_zx", MISSING), ("original_anchor_y_by_zx", 71),
                     ("original_anchor_y_by_zx", -65), ("original_anchor_y_by_zx", MISSING),
                     ("anchor_blocks_at_native_completion_by_zx", None),
                     ("anchor_blocks_at_native_completion_by_zx", "minecraft:water"),
                     ("anchor_blocks_at_native_completion_by_zx", "INVALID"))
        for field, value in mutations:
            self.reject(lambda v: v["chunks"]["0,0"]["foundation"][field].__setitem__(0, value))

    def test_foundation_totals_depth_and_floor_metrics_are_rederived(self):
        fields = ("supported_columns", "new_foundation_blocks", "minimum_original_anchor_y", "maximum_anchor_gap_depth",
                  "final_support_blocks_checked", "failed_support_columns", "actual_floor_min_y", "actual_floor_max_y",
                  "maximum_adjacent_floor_step", "adjacent_floor_steps_over_one")
        for field in fields:
            self.reject(lambda v: v["chunks"]["0,0"]["foundation"].__setitem__(field, v["chunks"]["0,0"]["foundation"][field] + 1))
        self.reject(lambda v: v["chunks"]["0,0"]["foundation"].__setitem__("replaced_fluid_blocks", 257))

    def test_native_ownership_cannot_disagree_with_construction(self):
        for field, value in (("native_city", False), ("native_building", False), ("direct_structure_avoidance", True), ("native_city", 1)):
            self.reject(lambda v: v["chunks"]["0,0"].__setitem__(field, value))
        self.reject(lambda v: v["chunks"]["0,0"]["foundation"].__setitem__("kind", "not_constructed"))
        self.reject(lambda v: v["chunks"]["0,0"]["foundation"].__setitem__("ground_y", 60))

    def test_terrain_planes_and_cut_raise_counts_are_independent(self):
        for field in ("original_surface_y_by_zx", "final_surface_y_by_zx"):
            self.reject(lambda v: v["chunks"]["0,0"]["terrain"][field].pop())
            self.reject(lambda v: v["chunks"]["0,0"]["terrain"][field].__setitem__(0, 320))
            self.reject(lambda v: v["chunks"]["0,0"]["terrain"][field].__setitem__(0, False))
        for field in ("cut_columns", "raised_columns", "maximum_cut", "maximum_raise", "missing_solid_surface_columns"):
            self.reject(lambda v: v["chunks"]["0,0"]["terrain"].__setitem__(field, v["chunks"]["0,0"]["terrain"][field] + 1))
        self.reject(lambda v: v["chunks"]["0,0"]["terrain"].__setitem__("final_wet_columns", 257))

    def test_edges_are_recomputed_without_accepting_forged_water(self):
        for field in ("city_boundary_columns", "maximum_city_floor_to_exterior_surface_step", "street_chunk_join_pairs",
                      "maximum_street_chunk_join_step", "street_chunk_join_steps_over_one"):
            self.reject(lambda v: v["edge_metrics"].__setitem__(field, v["edge_metrics"][field] + 1))
        self.reject(lambda v: v["edge_metrics"].__setitem__("exterior_fluid_at_or_above_city_floor_columns", 1))
        self.reject(lambda v: v["edge_metrics"].__setitem__("acceptance", "all ground must be flat"))

    def test_exact_reopened_keys_repeat_original_support_proofs(self):
        keys = {"0,0", "1,0", "20,0", "21,0"}
        value = synthetic_physical_output(self.facts, reopened_keys=keys)
        physical.validate_physical_output(value, self.facts, reopened_keys=keys)
        self.reject(lambda v: None, value)
        self.reject(lambda v: v["reopened_chunks"].pop("0,0"), value, reopened_keys=keys)
        for field, changed in (("passed", False), ("in_scope", False), ("support_columns_checked", 255),
                               ("support_blocks_checked", 511), ("failed_support_columns", 1), ("failure_examples", ["gap"])):
            self.reject(lambda v: v["reopened_chunks"]["0,0"].__setitem__(field, changed), value, reopened_keys=keys)
        self.reject(lambda v: None, value, reopened_keys=["0,0", "0,0"])

    def test_reopened_city_cannot_evade_support_by_claiming_native_exclusion(self):
        keys = {"0,0"}
        value = synthetic_physical_output(self.facts, reopened_keys=keys)
        value["chunks"]["0,0"].update(native_city=False, native_building=False,
                direct_structure_avoidance=True, foundation=_foundation("not_constructed"))
        value["reopened_chunks"]["0,0"].update(support_columns_checked=0, support_blocks_checked=0)
        _refresh(value)
        with self.assertRaises(ValueError):
            physical.validate_physical_output(value, self.facts, reopened_keys=keys)

    def test_real_slopes_holes_and_excluded_chunks_do_not_require_universal_flatness(self):
        value = deepcopy(self.report)
        floors = [MISSING if x == 7 else 71 + x // 4 for z in range(16) for x in range(16)]
        value["chunks"]["20,0"]["foundation"] = _foundation(floors=floors)
        value["chunks"]["20,0"]["foundation"]["three_block_clear_columns"] = 0
        value["chunks"]["20,0"]["foundation"]["wet_clearance_columns"] = 16
        excluded = value["chunks"]["40,0"]
        excluded.update(native_city=False, native_building=False, direct_structure_avoidance=True,
                        foundation=_foundation("not_constructed"))
        value["chunks"]["-1,-1"]["terrain"] = _terrain([MISSING] * 256, [MISSING] * 256)
        _refresh(value)
        result = physical.validate_physical_output(value, self.facts)
        self.assertEqual(value["native_excluded_chunks"], 1)
        self.assertGreater(value["edge_metrics"]["maximum_street_chunk_join_step"], 1)
        self.assertEqual(result["protected_chunks"]["20,0"]["foundation"]["supported_columns"], 240)

    def test_clearance_observations_still_need_consistent_bounds(self):
        self.reject(lambda v: v["chunks"]["0,0"]["foundation"].__setitem__("two_block_clear_columns", 255))
        self.reject(lambda v: v["chunks"]["0,0"]["foundation"].__setitem__("wet_clearance_columns", 1))
        self.reject(lambda v: v["chunks"]["0,0"]["foundation"].__setitem__("three_block_clear_columns", 257))

    def test_selection_and_input_geometry_remain_bounded(self):
        for selection in ([], [0], [1, 1], [True], [8], "1"):
            with self.subTest(selection=selection):
                self.reject(lambda v: None, selected_site_ids=selection)
        for bounds in ([0, 0, 1_000_000, 1_000_000], [1, 0, 0, 0], [False, 0, 1, 0]):
            facts = deepcopy(self.facts)
            facts["sites"][0]["chunk_bounds"] = bounds
            self.reject(lambda v: None, facts=facts)
        facts = deepcopy(self.facts)
        facts["decisions"][1]["outcome"] = "UNSUITABLE"
        self.reject(lambda v: None, facts=facts, selected_site_ids=[1])


if __name__ == "__main__":
    unittest.main()
