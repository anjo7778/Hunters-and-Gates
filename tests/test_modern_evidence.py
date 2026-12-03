"""Negative controls for the modern-world evidence gate; fixtures are synthetic."""
from copy import deepcopy
import hashlib
import json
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
        scans["f/0/0/" + kind.lower() + "/0"] = {
            "kind": kind, "complete": True, "entrance_clear": True,
            "entrance": [width // 2, 72, 0], "bounds": [0, 71 + low, 0, width - 1, 71 + high, depth - 1],
            "block_count": width * depth * (high - low + 1), "sha256": str(index + 1) * 64,
            "chunks": width * depth // 256, "palette": palette,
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


def synthetic_facility_readiness(identity, scan):
    """Validator input only; this does not come from Minecraft or establish pixels."""
    bounds, entrance = scan["bounds"], scan["entrance"]
    feet = [(bounds[0] + bounds[3]) / 2,
            entrance[1] - 1 + max(24, modern.BLUEPRINTS[scan["kind"]]["floors"] * 5 + 12),
            bounds[2] - 26]
    eye = [feet[0], feet[1] + 1.62, feet[2]]
    terminal = list(entrance)
    terminal[2 if entrance[0] in (bounds[0], bounds[3]) else 0] += 3
    positions = {"terminal": terminal, "entrance": entrance,
                 "headroom": [entrance[0], entrance[1] + 1, entrance[2]],
                 "foundation": [entrance[0], entrance[1] - 1, entrance[2]]}
    samples = []
    for role, pos in positions.items():
        state = "Block{minecraft:lectern}[facing=north,has_book=false,powered=false]" if role == "terminal" else "Block{minecraft:smooth_stone}" if role == "foundation" else "Block{minecraft:air}"
        samples.append({"role": role, "position": pos, "cached_full": True,
                        "expected": state, "actual": state, "matches": True})
    origins = {tuple(v // 16 * 16 for v in pos) for pos in positions.values()}
    return {"policy": "native_facility_capture_readiness_v1", "facility": identity,
            "dimension": "minecraft:overworld", "ready": True, "reason": "ready", "player_eye_height": 1.62,
            "camera_type": "FIRST_PERSON", "player_position": list(feet),
            "camera": {"initialized": True, "same_player": True, "detached": False,
                       "requested_feet": feet, "requested_eye": eye, "actual_eye": list(eye),
                       "yaw": 0, "pitch": 28, "roll": 0, "matches": True},
            "samples": samples, "view_section_count": 2904, "visible_section_count": 100,
            "sections": [{"requested_origin": list(origin), "actual_origin": list(origin),
                          "exact_origin": True, "nonempty_compiled": True, "dirty": False, "visible": True,
                          "original_completion_observed": True, "native_task_completed": True,
                          "native_task_result": "SUCCESSFUL", "same_latest_task": True, "same_compiled_mesh": True}
                         for origin in sorted(origins)]}


class ModernEvidenceTests(unittest.TestCase):
    def test_complete_journey_checks_have_a_finite_fixture_specific_envelope(self):
        report = synthetic_report()
        report.update(fixture="modern_complete", fixture_total_limit_millis=4_500_000)
        report["checks"].extend("bounded full fixture action " + str(i)
                                for i in range(1376 - len(report["checks"])))
        self.assertEqual(modern.validate(report, SOURCE, 9)["facilities"], 8)
        oversized = deepcopy(report)
        oversized["checks"].extend("excess action " + str(i) for i in range(1537 - len(oversized["checks"])))
        with self.assertRaisesRegex(ValueError, "Completed checks must be bounded"):
            modern.validate(oversized, SOURCE, 9)
        for budget in (None, True, 4_499_999, 4_500_001):
            changed = deepcopy(report); changed["fixture_total_limit_millis"] = budget
            with self.assertRaisesRegex(ValueError, "approved 75-minute"):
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
                       "view": "CityTerminalScreen"}
            if name in {kind.lower() for kind in modern.KINDS}:
                capture.update(view="unmodified generated facility", facility="f/0/0/" + name + "/0")
                capture["facility_readiness"] = synthetic_facility_readiness(capture["facility"], report["facilities"][capture["facility"]])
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

    def test_facility_capture_requires_matching_native_camera_and_scan_samples(self):
        report = synthetic_report()
        identity = "f/0/0/penthouse/0"
        scan = report["facilities"][identity]
        capture = {"facility": identity, "facility_readiness": synthetic_facility_readiness(identity, scan)}
        modern.facility_readiness(capture, scan)
        changes = [lambda r: r.pop("facility_readiness"),
                   lambda r: r["facility_readiness"].update(facility="f/0/0/parking/0"),
                   lambda r: r["facility_readiness"].update(ready=False),
                   lambda r: r["facility_readiness"].update(reason="camera_pose_pending"),
                   lambda r: r["facility_readiness"].update(dimension="minecraft:the_nether"),
                   lambda r: r["facility_readiness"].update(camera_type="THIRD_PERSON_BACK"),
                   lambda r: r["facility_readiness"].update(player_position=[0, 0, 0]),
                   lambda r: r["facility_readiness"]["camera"].update(initialized=False),
                   lambda r: r["facility_readiness"]["camera"].update(detached=True),
                   lambda r: r["facility_readiness"]["camera"].update(same_player=False),
                   lambda r: r["facility_readiness"]["camera"].update(pitch=-28),
                   lambda r: r["facility_readiness"]["camera"].update(yaw=90),
                   lambda r: r["facility_readiness"]["camera"].update(roll=1),
                   lambda r: r["facility_readiness"]["camera"].update(requested_feet=[0, 0, 0]),
                   lambda r: r["facility_readiness"]["camera"].update(actual_eye=[0, 0, 0]),
                   lambda r: r["facility_readiness"].update(player_eye_height=0),
                   lambda r: r["facility_readiness"]["samples"].pop(),
                   lambda r: r["facility_readiness"]["samples"][0].update(role="entrance"),
                   lambda r: r["facility_readiness"]["samples"][0].update(position=[0, 0, 0]),
                   lambda r: r["facility_readiness"]["samples"][0].update(cached_full=False),
                   lambda r: r["facility_readiness"]["samples"][0].update(actual="Block{minecraft:air}"),
                   lambda r: r["facility_readiness"]["samples"][0].update(expected="Block{minecraft:air}", actual="Block{minecraft:air}")]
        for index, change in enumerate(changes):
            with self.subTest(case=index):
                altered = deepcopy(capture); change(altered)
                with self.assertRaises(ValueError): modern.facility_readiness(altered, scan)

    def test_facility_capture_rejects_uncompiled_dirty_hidden_or_recycled_sections(self):
        report = synthetic_report()
        identity = "f/0/0/penthouse/0"
        scan = report["facilities"][identity]
        capture = {"facility": identity, "facility_readiness": synthetic_facility_readiness(identity, scan)}
        changes = [lambda r: r.update(view_section_count=4097),
                   lambda r: r.update(visible_section_count=0),
                   lambda r: r.update(sections=[]),
                   lambda r: r["sections"][0].update(actual_origin=[123, 64, 0]),
                   lambda r: r["sections"][0].update(requested_origin=[123, 64, 0], actual_origin=[123, 64, 0]),
                   lambda r: r["sections"][0].update(exact_origin=False),
                   lambda r: r["sections"][0].update(nonempty_compiled=False),
                   lambda r: r["sections"][0].update(dirty=True),
                   lambda r: r["sections"][0].update(visible=False),
                   lambda r: r["sections"][0].update(original_completion_observed=False),
                   lambda r: r["sections"][0].update(native_task_completed=False),
                   lambda r: r["sections"][0].update(native_task_result="CANCELLED"),
                   lambda r: r["sections"][0].update(same_latest_task=False),
                   lambda r: r["sections"][0].update(same_compiled_mesh=False),
                   lambda r: r["sections"].append(deepcopy(r["sections"][0]))]
        for index, change in enumerate(changes):
            with self.subTest(case=index):
                altered = deepcopy(capture); change(altered["facility_readiness"])
                with self.assertRaises(ValueError): modern.facility_readiness(altered, scan)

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
