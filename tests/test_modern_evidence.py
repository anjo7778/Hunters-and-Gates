"""Negative controls for the modern-world evidence gate; fixtures are synthetic."""
from copy import deepcopy
import hashlib
import json
import math
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_modern_smoke as modern
from test_city_evidence import framebuffer_png
from test_modern_costs import synthetic_runtime_cost

SOURCE = "abc123" + "0" * 34


def creation_context():
    return {"view": "CountryScreen", "screen": "huntersgates_countries", "page": "CREATION",
            "creation": True, "physical_cities": True, "result_status": "draft_applied", "world_frame": 0}


def synthetic_scene(scan, facility, frame=100):
    """Synthetic native operands for reader controls, never rendered evidence."""
    target = scan["scene_target"]
    camera = [target["aim"][0], target["aim"][1] + 24, -26.0]
    delta = [target["aim"][i] - camera[i] for i in range(3)]
    length = math.sqrt(sum(v * v for v in delta))
    look = [v / length for v in delta]
    cx, cz = math.floor(camera[0] / 16), math.floor(camera[2] / 16)
    tx, tz = target["position"][0] // 16, target["position"][2] // 16
    bounds = scan["bounds"]
    sections = []
    for y in range(bounds[1] // 16, bounds[4] // 16 + 1):
        for z in range(bounds[2] // 16, bounds[5] // 16 + 1):
            for x in range(bounds[0] // 16, bounds[3] // 16 + 1):
                native_range = max(abs(x - cx) - 1, 0) ** 2 + max(abs(z - cz) - 1, 0) ** 2 < 25
                sections.append({"section": [x, y, z], "in_view_distance": native_range,
                                 "in_frustum": True, "full": native_range, "empty": False,
                                 "compiled": native_range})
    return {"facility": facility, "scan_sha256": scan["sha256"], "ready": True,
            "world_frame": frame, "camera_position": camera, "camera_look": look,
            "camera_type": "FIRST_PERSON", "render_distance": 5, "observer_raise_requests": 0,
            "target": deepcopy(target), "target_matches": True, "target_compiled": True,
            "target_in_frustum": True, "aim_dot": 1.0,
            "line_of_sight": {"type": "BLOCK", "position": list(target["position"])},
            "ray_chunks": [{"chunk": [x, z], "full": True}
                           for z in range(min(cz, tz), max(cz, tz) + 1)
                           for x in range(min(cx, tx), max(cx, tx) + 1)],
            "sections": sections}


def synthetic_report():
    identities = {key: str(index + 1) * 64 for index, key in enumerate(sorted(modern.IDENTITIES))}
    scans = {}
    for index, kind in enumerate(modern.KINDS):
        asset = modern.BLUEPRINTS[kind]
        width, depth = asset["footprint_blocks"]
        low, high = asset["reserved_y_relative_to_ground"]
        palette = {"minecraft:smooth_stone": width * depth, "minecraft:lectern": 1,
                   "minecraft:white_concrete": 5, "minecraft:light_blue_stained_glass": 5}
        if kind == "PENTHOUSE":
            palette.update({"minecraft:light_blue_bed": 10, "minecraft:barrel": 5, "minecraft:furnace": 5})
        if kind == "TRAINING_CENTER":
            palette.update({"minecraft:reinforced_deepslate": 10, "minecraft:lodestone": 5})
        target = [width // 2, 71 if kind == "PARKING" else 74, 2]
        scans["f/0/0/" + kind.lower() + "/0"] = {
            "kind": kind, "complete": True, "entrance_clear": True,
            "entrance": [width // 2, 72, 0], "bounds": [0, 71 + low, 0, width - 1, 71 + high, depth - 1],
            "block_count": width * depth * (high - low + 1), "sha256": str(index + 1) * 64,
            "chunks": width * depth // 256, "palette": palette,
            "scene_target": {"position": target, "block": "minecraft:white_concrete",
                             "state": "Block{minecraft:white_concrete}", "aim": [v + .5 for v in target]},
        }
    return {
        "schema": 1, "status": "passed", "error": None, "source_commit": SOURCE,
        "current_step": "startup", "screen": "net.minecraft.client.gui.screens.TitleScreen",
        "recorded_at": "2026-12-02T00:00:00Z", "explicit_chunk_requests": 120,
        "runtime_cost": synthetic_runtime_cost(),
        "checks": [*modern.CHECKS, *("verify actual completed " + kind for kind in modern.KINDS),
                   *(name + " screenshot captured" for name in modern.IMAGES)],
        "world": {"seed": 9, "countries": 2, "country_size": 1024, "regional_sites_per_country": 1,
                  "showcase_country": 0, "admitted_sites": [{"country": 0, "city": 0, "capital": True}, {"country": 1, "city": 1, "capital": False}],
                  "identities": identities, "facilities": 136, "coastal_sites": 0,
                  "road_vertices": 800, "native_rail_segments": 90,
                  "rail_omissions": [], "coastal_exclusions": []},
        "facilities": scans,
        "services": {"purchased_property": "f/0/0/penthouse/0", "price": 90000,
                     "gold_after_purchase": 910000, "gold_saved": 909952,
                     "native_stations": 4, "native_platforms": 4, "native_routes": 8,
                     "native_depots": 2, "native_sidings": 2,
                     "native_fleet_saved": ["121", "122"], "game_time_saved": 2000,
                     "native_clock_saved": 1000000},
        "reload": {"identities": deepcopy(identities), "wallet": 909952, "deed_preserved": True,
                   "city_terrain_resampled": False, "native_fleet": ["121", "122"],
                   "game_tick_delta": 30, "native_millis_delta": 1500},
    }


class ModernEvidenceTests(unittest.TestCase):
    def test_complete_journey_checks_have_a_finite_fixture_specific_envelope(self):
        report = synthetic_report()
        report.update(fixture="modern_complete", fixture_total_limit_millis=7_200_000)
        report["checks"].extend("bounded full fixture action " + str(i)
                                for i in range(1376 - len(report["checks"])))
        self.assertEqual(modern.validate(report, SOURCE, 9)["facilities"], 8)
        oversized = deepcopy(report)
        oversized["checks"].extend("excess action " + str(i) for i in range(1537 - len(oversized["checks"])))
        with self.assertRaisesRegex(ValueError, "Completed checks must be bounded"):
            modern.validate(oversized, SOURCE, 9)
        for budget in (None, True, 2_700_000, 4_499_999, 4_500_000, 4_500_001, 6_299_999, 6_300_000, 6_300_001, 7_199_999, 7_200_001):
            changed = deepcopy(report); changed["fixture_total_limit_millis"] = budget
            with self.assertRaisesRegex(ValueError, "120-minute"):
                modern.validate(changed, SOURCE, 9)
        missing = deepcopy(report); missing["checks"].remove("fresh world joined")
        with self.assertRaisesRegex(ValueError, "missing or duplicated"):
            modern.validate(missing, SOURCE, 9)

    def test_ordinary_evidence_does_not_inherit_the_larger_complete_fixture_envelope(self):
        report = synthetic_report()
        report["checks"].extend("ordinary overflow " + str(i)
                                for i in range(1001 - len(report["checks"])))
        with self.assertRaisesRegex(ValueError, "Completed checks must be bounded"):
            modern.validate(report, SOURCE, 9)

    def test_facility_image_labels_bind_the_actual_scanned_kind(self):
        # Exercise the metadata binding after the separate pixel verifier. The
        # mocked captures are a negative control, never native image evidence.
        report = synthetic_report()
        report["screenshots"] = {}
        for name in modern.IMAGES:
            capture = {"filename": name + ".png", "width": 1280, "height": 720,
                       "view": "CityTerminalScreen", "world_frame": 100}
            if name in {kind.lower() for kind in modern.KINDS}:
                capture.update(view="unmodified generated facility", facility="f/0/0/" + name + "/0")
                capture["scene_readiness"] = synthetic_scene(report["facilities"][capture["facility"]], capture["facility"])
            elif name == "creation":
                capture.update(creation_context())
            report["screenshots"][name] = capture
        with tempfile.TemporaryDirectory() as temporary, patch.object(
                modern, "_capture", side_effect=lambda evidence, capture, name: capture):
            evidence = Path(temporary)
            (evidence / "result.json").write_text(json.dumps(report), encoding="utf-8")
            self.assertEqual(modern.verify(evidence, SOURCE, 9)["facilities"], 8)
            report["screenshots"]["rail_station"]["facility"] = "f/0/0/bus_terminal/0"
            report["screenshots"]["bus_terminal"]["facility"] = "f/0/0/rail_station/0"
            (evidence / "result.json").write_text(json.dumps(report), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "label does not match its actual scanned kind"):
                modern.verify(evidence, SOURCE, 9)
            report["screenshots"]["rail_station"]["facility"] = "f/0/0/rail_station/0"
            report["screenshots"]["bus_terminal"]["facility"] = "f/0/0/bus_terminal/0"
            report["screenshots"]["supermarket"].pop("scene_readiness")
            (evidence / "result.json").write_text(json.dumps(report), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Native gallery scene readiness must be an object"):
                modern.verify(evidence, SOURCE, 9)

    def test_complete_synthetic_metadata_is_not_accepted_as_actual_image_evidence(self):
        # validate only checks metadata. The public verify entry point additionally
        # requires every real decoded framebuffer file; these fixtures are not proof.
        facts = modern.validate(synthetic_report(), SOURCE, 9)
        self.assertEqual(facts["facilities"], 8)
        self.assertEqual(facts["native_vehicles"], 2)
        with tempfile.TemporaryDirectory() as temporary:
            report=synthetic_report();report["screenshots"]={name:{"filename":name+".png"} for name in modern.IMAGES}
            report["screenshots"]["creation"].update(creation_context())
            evidence=Path(temporary);(evidence/"result.json").write_text(json.dumps(report),encoding="utf-8")
            with self.assertRaisesRegex(ValueError,"Missing regular evidence file"):
                modern.verify(evidence,SOURCE,9)

    def test_stale_incomplete_or_out_of_order_runs_fail(self):
        changes = [lambda r: r.update(source_commit="d" * 40),
                   lambda r: r.update(status="running"),
                   lambda r: r.update(error="construction failed"),
                   lambda r: r["checks"].remove("fresh world joined"),
                   lambda r: r["checks"].reverse(),
                   lambda r: r["checks"].append("fresh world joined")]
        for change in changes:
            with self.subTest(change=change):
                report = synthetic_report(); change(report)
                with self.assertRaises(ValueError): modern.validate(report, SOURCE, 9)

    def test_no_duplicate_regenerated_or_offline_catchup_fleet_can_pass(self):
        changes = [lambda r: r["services"].update(native_fleet_saved=[]),
                   lambda r: r["reload"].update(native_fleet=["121", "121"]),
                   lambda r: r["reload"].update(native_fleet=["121", "123"]),
                   lambda r: r["reload"].update(native_millis_delta=7000),
                   lambda r: r["reload"].update(native_fleet=[121, 122])]
        for change in changes:
            with self.subTest(change=change):
                report = synthetic_report(); change(report)
                with self.assertRaises(ValueError): modern.validate(report, SOURCE, 9)

    def test_required_geometry_and_furnished_property_cannot_be_waived(self):
        changes = [lambda r: r["world"].update(rail_omissions=["unconnected station"]),
                   lambda r: r["world"].update(coastal_exclusions=[{"country": 0, "city": 0, "reason": "no_reserved_site"}]),
                   lambda r: r["facilities"]["f/0/0/penthouse/0"]["palette"].pop("minecraft:barrel"),
                   lambda r: r["facilities"]["f/0/0/airport/0"].update(block_count=1),
                   lambda r: r["facilities"]["f/0/0/rail_station/0"].update(entrance_clear=False),
                   lambda r: r["reload"]["identities"].update(rail="b" * 64)]
        for change in changes:
            with self.subTest(change=change):
                report = synthetic_report(); change(report)
                with self.assertRaises(ValueError): modern.validate(report, SOURCE, 9)

    def test_only_specific_conditional_waterfront_omissions_are_allowed(self):
        report = synthetic_report()
        report["world"]["coastal_exclusions"] = [
            {"country": 0, "city": 0, "kind": "PORT", "reason": "no_safe_access"},
            {"country": 0, "city": 0, "kind": "ISLAND_ESTATE", "reason": "no_coastal_water"},
        ]
        modern.validate(report, SOURCE, 9)
        for change in (
            lambda r: r["world"]["coastal_exclusions"][1].update(reason="no_safe_access"),
            lambda r: r["world"]["coastal_exclusions"][1].update(reason="no_reserved_site"),
            lambda r: r["world"]["coastal_exclusions"][1].update(kind="CLINIC"),
            lambda r: r["world"]["coastal_exclusions"][1].pop("kind"),
            lambda r: r["world"]["coastal_exclusions"].append(deepcopy(r["world"]["coastal_exclusions"][0])),
        ):
            with self.subTest(change=change):
                altered = deepcopy(report)
                change(altered)
                with self.assertRaises(ValueError): modern.validate(altered, SOURCE, 9)

    def test_wallet_and_deed_must_reconcile_to_actual_saved_values(self):
        changes = [lambda r: r["services"].update(gold_after_purchase=1000000),
                   lambda r: r["reload"].update(wallet=909953),
                   lambda r: r["reload"].update(deed_preserved=False),
                   lambda r: r["reload"].update(city_terrain_resampled=True)]
        for change in changes:
            with self.subTest(change=change):
                report = synthetic_report(); change(report)
                with self.assertRaises(ValueError): modern.validate(report, SOURCE, 9)


class ModernGalleryReadinessTests(unittest.TestCase):
    """Native receipt reader controls with explicitly synthetic operands."""

    def setUp(self):
        self.facility = "f/0/0/supermarket/0"
        self.scan = synthetic_report()["facilities"][self.facility]
        self.capture = {"facility": self.facility, "world_frame": 100,
                        "scene_readiness": synthetic_scene(self.scan, self.facility)}

    def test_complete_bounded_scene_and_original_view_distance_are_required(self):
        modern.validate_scene(self.capture, self.scan)
        for key, value in (("ready", False), ("facility", "f/0/0/parking/0"),
                           ("scan_sha256", "a" * 64), ("world_frame", 99),
                           ("world_frame", 100.0), ("camera_type", "THIRD_PERSON_BACK"),
                           ("render_distance", 6), ("observer_raise_requests", 4)):
            with self.subTest(key=key):
                altered = deepcopy(self.capture); altered["scene_readiness"][key] = value
                with self.assertRaises(ValueError): modern.validate_scene(altered, self.scan)

    def test_target_requires_actual_matching_compiled_visible_architecture(self):
        for key in ("target_matches", "target_compiled", "target_in_frustum"):
            for value in (False, 1, None):
                with self.subTest(key=key, value=value):
                    altered = deepcopy(self.capture); altered["scene_readiness"][key] = value
                    with self.assertRaises(ValueError): modern.validate_scene(altered, self.scan)
        altered = deepcopy(self.capture); altered["scene_readiness"]["target"]["position"][0] += 1
        with self.assertRaisesRegex(ValueError, "original complete facility scan"):
            modern.validate_scene(altered, self.scan)
        for key, value in (("type", "MISS"), ("position", [0, 70, -20])):
            altered = deepcopy(self.capture); altered["scene_readiness"]["line_of_sight"][key] = value
            with self.assertRaisesRegex(ValueError, "occludes"):
                modern.validate_scene(altered, self.scan)

    def test_camera_direction_is_checked_against_actual_target_coordinates(self):
        for key, value in (("camera_look", [0, 1, 0]), ("aim_dot", .5),
                           ("camera_position", [0, 1000, 0])):
            with self.subTest(key=key):
                altered = deepcopy(self.capture); altered["scene_readiness"][key] = value
                with self.assertRaises(ValueError): modern.validate_scene(altered, self.scan)

    def test_forecourt_kiosks_basement_and_unscanned_blocks_cannot_replace_architecture(self):
        for key, value in (("position", [0, 74, 0]), ("position", [16, 69, 2]),
                           ("block", "minecraft:bedrock"), ("state", "Block{minecraft:air}"),
                           ("aim", [16.5, 74.5, -20])):
            with self.subTest(key=key, value=value):
                scan = deepcopy(self.scan); scan["scene_target"][key] = value
                capture = deepcopy(self.capture); capture["scene_readiness"]["target"][key] = value
                with self.assertRaises(ValueError): modern.validate_scene(capture, scan)

    def test_sightline_cannot_skip_or_fabricate_unloaded_client_columns(self):
        for mutate in (lambda s: s["ray_chunks"].pop(),
                       lambda s: s["ray_chunks"][0].update(full=False),
                       lambda s: s["ray_chunks"][0].update(full=1),
                       lambda s: s["ray_chunks"][0].update(chunk=[99, 99]),
                       lambda s: s["ray_chunks"].__setitem__(0, deepcopy(s["ray_chunks"][1]))):
            altered = deepcopy(self.capture); mutate(altered["scene_readiness"])
            with self.assertRaises(ValueError): modern.validate_scene(altered, self.scan)

    def test_one_compiled_target_cannot_qualify_other_visible_missing_sections(self):
        target = [v // 16 for v in self.scan["scene_target"]["position"]]
        for key, value in (("full", False), ("compiled", False), ("in_view_distance", False),
                           ("in_frustum", 1)):
            with self.subTest(key=key):
                altered = deepcopy(self.capture)
                other = next(s for s in altered["scene_readiness"]["sections"] if s["section"] != target)
                other[key] = value
                with self.assertRaises(ValueError): modern.validate_scene(altered, self.scan)
        for mutate in (lambda s: s["sections"].pop(),
                       lambda s: s["sections"].__setitem__(0, deepcopy(s["sections"][1]))):
            altered = deepcopy(self.capture); mutate(altered["scene_readiness"])
            with self.assertRaises(ValueError): modern.validate_scene(altered, self.scan)

    def test_actual_empty_sections_are_allowed_but_never_for_the_target(self):
        target = [v // 16 for v in self.scan["scene_target"]["position"]]
        altered = deepcopy(self.capture)
        other = next(s for s in altered["scene_readiness"]["sections"] if s["section"] != target)
        other.update(empty=True, compiled=False)
        modern.validate_scene(altered, self.scan)
        target_section = next(s for s in altered["scene_readiness"]["sections"] if s["section"] == target)
        target_section.update(empty=True)
        with self.assertRaisesRegex(ValueError, "visible compiled native section"):
            modern.validate_scene(altered, self.scan)

    def test_native_mesh_requests_cannot_substitute_for_actual_compilation(self):
        target = [v // 16 for v in self.scan["scene_target"]["position"]]
        for completion in (0, 99):
            with self.subTest(observed_compiled_world_frame=completion):
                altered = deepcopy(self.capture)
                scene = altered["scene_readiness"]
                other = next(s for s in scene["sections"] if s["section"] != target)
                other["compiled"] = False
                scene["native_mesh_preparation"] = {"api": "RenderSection.rebuildSectionAsync",
                    "requests": [{"section": other["section"], "requested_world_frame": 90,
                                  "observed_compiled_world_frame": completion}]}
                with self.assertRaisesRegex(ValueError, "visible native gallery section is unloaded or uncompiled"):
                    modern.validate_scene(altered, self.scan)

    def test_native_mesh_requests_cannot_substitute_for_full_residency_or_visible_target(self):
        for key, value in (("target_compiled", False), ("target_in_frustum", False),
                           ("target_matches", False)):
            altered = deepcopy(self.capture)
            scene = altered["scene_readiness"]
            scene["native_mesh_preparation"] = {"requests": [{"requested_world_frame": 90,
                                                               "observed_compiled_world_frame": 99}]}
            scene[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                modern.validate_scene(altered, self.scan)
        altered = deepcopy(self.capture)
        scene = altered["scene_readiness"]
        scene["native_mesh_preparation"] = {"requests": [{"observed_compiled_world_frame": 99}]}
        scene["ray_chunks"][0]["full"] = False
        with self.assertRaisesRegex(ValueError, "unloaded, duplicated or unrelated client FULL chunk"):
            modern.validate_scene(altered, self.scan)

    def test_airport_sections_outside_original_native_view_are_accounted_for(self):
        facility = "f/0/0/airport/0"
        scan = synthetic_report()["facilities"][facility]
        scene = synthetic_scene(scan, facility)
        self.assertTrue(any(not item["in_view_distance"] for item in scene["sections"]))
        modern.validate_scene({"facility": facility, "world_frame": 100, "scene_readiness": scene}, scan)


class ModernCreationCaptureTests(unittest.TestCase):
    """Exercise decoded synthetic pixels; these fixtures are never runtime proof."""

    @classmethod
    def setUpClass(cls):
        cls.dashboard, cls.colors = framebuffer_png(flat="distributed")
        cls.blank, _ = framebuffer_png(blank=True)
        cls.localized, _ = framebuffer_png(flat="localized")
        cls.rich, cls.rich_colors = framebuffer_png()

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.evidence = Path(self.temp.name)

    def image(self, data=None, colors=None, name="creation"):
        data = self.dashboard if data is None else data
        (self.evidence / (name + ".png")).write_bytes(data)
        return {**creation_context(), "filename": name + ".png", "width": 640, "height": 360,
                "sampled_colors": self.colors if colors is None else colors,
                "sha256": hashlib.sha256(data).hexdigest()}

    def test_applied_creation_uses_actual_distributed_pixels_in_its_limited_palette(self):
        capture = self.image()
        self.assertEqual(capture["sampled_colors"], 5)
        self.assertEqual(modern._capture(self.evidence, capture, "creation"), capture)

    def test_creation_context_cannot_be_missing_spoofed_or_typed_as_numeric_flags(self):
        capture = self.image()
        changes = (("view", "CityTerminalScreen"), ("screen", "mockup"), ("page", "OVERVIEW"),
                   ("creation", False), ("creation", 1), ("physical_cities", False),
                   ("physical_cities", 1), ("result_status", "loaded"),
                   ("world_frame", 1), ("world_frame", False), ("world_frame", 0.0))
        for key, value in changes:
            with self.subTest(key=key, value=value):
                altered = dict(capture); altered[key] = value
                with self.assertRaisesRegex(ValueError, "Modern creation screenshot"):
                    modern._capture(self.evidence, altered, "creation")
        for key in creation_context():
            with self.subTest(missing=key):
                altered = dict(capture); altered.pop(key)
                with self.assertRaisesRegex(ValueError, "Modern creation screenshot"):
                    modern._capture(self.evidence, altered, "creation")

    def test_declared_creation_context_does_not_rescue_blank_or_localized_pixels(self):
        for data in (self.blank, self.localized):
            with self.subTest(image_hash=hashlib.sha256(data).hexdigest()):
                capture = self.image(data)
                with self.assertRaisesRegex(ValueError, "distributed actual pixel contrast"):
                    modern._capture(self.evidence, capture, "creation")

    def test_dashboard_context_cannot_relax_world_terminal_or_native_moving_frames(self):
        for name in ("parking", "property_offer", "international_train_leg1_boarded"):
            with self.subTest(name=name):
                capture = self.image(name=name)
                capture["dashboard"] = True
                with self.assertRaisesRegex(ValueError, "actual sampled colors"):
                    modern._capture(self.evidence, capture, name)

    def test_creation_keeps_exact_hash_dimensions_sample_count_and_file_path(self):
        capture = self.image()
        changes = (("sha256", "a" * 64, "hash"), ("width", 641, "decoded PNG"),
                   ("height", 360.0, "decoded PNG"), ("sampled_colors", 33, "decoded PNG"),
                   ("sampled_colors", True, "decoded PNG"), ("filename", "../creation.png", "path"))
        for key, value, message in changes:
            with self.subTest(key=key, value=value):
                altered = dict(capture); altered[key] = value
                with self.assertRaisesRegex(ValueError, message):
                    modern._capture(self.evidence, altered, "creation")

    def test_even_rich_pixels_do_not_replace_the_applied_creation_screen_context(self):
        capture = self.image(self.rich, self.rich_colors)
        capture["result_status"] = "draft_unapplied"
        with self.assertRaisesRegex(ValueError, "Modern creation screenshot"):
            modern._capture(self.evidence, capture, "creation")


if __name__ == "__main__":
    unittest.main()
