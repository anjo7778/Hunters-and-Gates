"""Synthetic verifier negative controls; none of these files are game evidence."""
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import alpha1_profile
import verify_alpha1_navigation_rendered as reader


def chunk(kind, payload):
    return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload) & 0xffffffff)


def framebuffer(index, scale, visible, covered_rows=None):
    """Synthetic RGB stripe; covered_rows are relative GUI rows of the panel."""
    width, height = 1280, 720
    gui_width = (width + scale - 1) // scale
    gui_height = (height + scale - 1) // scale
    hud_x = gui_width - min(184, gui_width - 254) - 8
    hud_y = gui_height // 3 + 8
    pattern = bytes(channel for x in range(width) for channel in (
        (x * 17 + index * 3) % 256, (x * 5 + index * 11) % 256, (x * 3 + index * 7) % 256))
    colors, rows, accent = set(), [], 0
    for y in range(height):
        shift = (y * 3) % len(pattern)
        row = bytearray(pattern[shift:] + pattern[:shift])
        if visible and hud_y * scale <= y < (hud_y + 48) * scale:
            row[hud_x * scale * 3:(hud_x + 2) * scale * 3] = b"\x77\xd9\xe9" * (2 * scale)
            if covered_rows is not None and (hud_y + covered_rows[0]) * scale <= y < (hud_y + covered_rows[1]) * scale:
                row[hud_x * scale * 3:(hud_x + 2) * scale * 3] = b"\x0b\x15\x24" * (2 * scale)
        if hud_y * scale <= y < (hud_y + 48) * scale:
            accent += sum(row[x * 3:x * 3 + 3] == b"\x77\xd9\xe9" for x in range(hud_x * scale, (hud_x + 2) * scale))
        if y % 11 == 0:
            colors.update(bytes(row[x * 3:x * 3 + 3]) for x in range(0, width, 11))
        rows.append(b"\0" + row)
    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
           + chunk(b"tEXt", b"Comment\0" + b"Synthetic reader fixture; never game evidence. " * 30)
           + chunk(b"IDAT", zlib.compress(b"".join(rows))) + chunk(b"IEND", b""))
    return png, len(colors), accent


class Alpha1NavigationRenderedEvidenceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.images = {name: framebuffer(index + 1, reader.EXPECTED[name][1], reader.EXPECTED[name][4])
                      for index, name in enumerate(reader.FRAMES)}
        cls.pins = alpha1_profile.runtime_pins(reader.ROOT)

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name) / "alpha1-client"
        self.source, self.run = "a" * 40, str(uuid.uuid4())
        self.directory = self.root / self.run
        self.evidence = self.directory / "alpha1-navigation-evidence"
        self.evidence.mkdir(parents=True)
        (self.directory / "alpha1-client-evidence").mkdir()
        (self.directory / "logs").mkdir()
        (self.directory / "alpha1-client.marker").write_text(self.run + "\n", encoding="utf-8")
        # Only the prerequisite header is read here. CI separately runs the full
        # original reader, whose independent adversarial suite owns its 12 PNGs.
        self.write(self.directory / "alpha1-client-evidence/result.json", {
            "kind": "alpha1_rendered_settlement_components_v1", "status": "passed",
            "source_commit": self.source, "run_id": self.run,
            "natural_progression": "not_claimed", "human_visual_acceptance": "pending",
        })
        self.write(self.directory / "alpha1-runtime-inputs.json", {
            "profile": reader.PROFILE, "source_commit": self.source,
            "production_configuration": "profiles/alpha1-awakening/overrides",
            "game_test_profile": reader.PROFILE + "-pack-cities-no-transport-society-legacy-city-provider-food-mods-currency-mod-preserve-baseline-no-tacz",
            "runtime_artifacts": [pin["filename"] for pin in self.pins],
            "third_party": [{key: pin[key] for key in ("filename", "sha256", "size")} for pin in self.pins],
        })
        (self.directory / "logs/latest.log").write_text(
            f"[Render thread/INFO]: {reader.PASS_MARKER}: {len(reader.FRAMES)} frames, controlled component only\n"
            "[Render thread/INFO]: HUNTERS_GATES_ALPHA1_CLIENT_PASSED: 270 checks, 12 frames\n", encoding="utf-8")
        target = {"gate": str(uuid.uuid4()), "dimension": "minecraft:overworld", "position": [108, 65, 106]}
        state = {"native_class": 3, "native_rank": 1, "level": 0.0, "xp": 0.0,
                 "private_gold": 0.0, "public_credits": 946, "system": False, "job": 0.0}
        captures = {}
        for index, name in enumerate(reader.FRAMES):
            screen, scale, status, enabled, hud = reader.EXPECTED[name]
            png, colors, accent = self.images[name]
            (self.evidence / (name + ".png")).write_bytes(png)
            tab = {"02-home-scale2": "overview", "03-operations-scale2": "raids", "04-career-scale2": "career"}.get(name, "")
            captures[name] = {
                "filename": name + ".png", "sha256": hashlib.sha256(png).hexdigest(),
                "width": 1280, "height": 720, "sampled_colors": colors,
                "gui_scale": scale, "gui_width": 640 if scale == 2 else 427, "gui_height": 360 if scale == 2 else 240,
                "screen": screen, "native_tab": tab, "native_hub_mode": "RANKER" if tab else "",
                "home_supported": name == "02-home-scale2", "render_frame": 100 + index * 100, "world_frame": 50 + index * 50,
                "hud_expected": hud, "hud_accent_pixels": accent, "hud_accent_area": 96 * scale * scale,
                "status": status, "enabled": enabled, "target": {} if status == "NONE" else deepcopy(target),
                "viewer_dimension": "minecraft:overworld", "player_position": [100.0, 65.0, 100.0], "player_yaw": 30.0,
                "widgets_in_bounds": screen != "native_world",
            }
        self.report = {
            "schema": 1, "kind": "alpha1_gate_navigation_rendered_v1", "status": "passed",
            "source_commit": self.source, "run_id": self.run, "recorded_at": "2026-12-10T12:00:00Z",
            "natural_progression": "not_claimed", "human_visual_acceptance": "pending",
            "scope": "Synthetic reader fixture only; not native game evidence", "player": str(uuid.uuid4()), "gate": target,
            "fixture_inputs": [
                {"kind": "temporary_native_tablet", "item": "hunter_society:hunter_tablet", "count": 1, "slot": 0,
                 "earned": False, "restoration_required": True},
                {"kind": "temporary_native_gate", "entity": "sololeveling:portal_1", "gate": target["gate"],
                 "position": target["position"][:], "naturally_generated": False, "removal_required": True},
            ],
            "before": state, "after": deepcopy(state), "inventory_before_sha256": "b" * 64, "inventory_after_sha256": "b" * 64,
            "native_career_choice": {"before": "CHOICE", "after": "RANKER", "method": "original BECOME A RANKER button"},
            "reopen": {"native_registration_present": False, "server_enabled": False, "fresh_status": "NONE", "fresh_enabled": False,
                       "gate_identity_retained": True, "inventory_components_retained": True, "player_identity_retained": True},
            "required_attestations": list(reader.ATTESTATIONS), "attestations": dict.fromkeys(reader.ATTESTATIONS, True),
            "required_frames": list(reader.FRAMES), "screenshots": captures,
        }
        self.result_file = self.evidence / "result.json"
        self.save()

    @staticmethod
    def write(path, value):
        path.write_text(json.dumps(value), encoding="utf-8")

    def save(self):
        self.write(self.result_file, self.report)

    def verify(self):
        return reader.verify(self.directory, self.source)

    def replace_image(self, name, value):
        png, colors, accent = value
        (self.evidence / (name + ".png")).write_bytes(png)
        self.report["screenshots"][name].update(sha256=hashlib.sha256(png).hexdigest(), sampled_colors=colors, hud_accent_pixels=accent)
        self.save()

    def test_decodes_all_component_frames_without_qualifying_gameplay(self):
        result = self.verify()
        self.assertEqual(11, result["frames"])
        self.assertEqual([2, 3], result["gui_scales"])
        self.assertFalse(result["qualification"])
        self.assertFalse(result["release_ready"])
        self.assertEqual("pending", result["human_visual_acceptance"])
        self.assertIn("separate", result["baseline_validation"])

    def test_rejects_missing_supplement_even_with_successful_baseline(self):
        self.result_file.unlink()
        with self.assertRaisesRegex(ValueError, "Missing original regular evidence"):
            self.verify()

    def test_native_zero_level_is_valid_but_negative_or_changed_levels_are_not(self):
        self.assertEqual(0.0, self.report["before"]["level"])
        self.assertEqual(self.report["before"], self.report["after"])
        self.assertFalse(self.verify()["qualification"])
        for before, after in ((-1.0, -1.0), (0.0, -1.0), (0.0, 1.0)):
            with self.subTest(before=before, after=after):
                self.report["before"]["level"] = before
                self.report["after"]["level"] = after
                self.save()
                with self.assertRaises(ValueError):
                    self.verify()

    def test_rejects_missing_required_frame(self):
        (self.evidence / "10-reopened-hidden.png").unlink()
        with self.assertRaisesRegex(ValueError, "PNG frames"):
            self.verify()

    def test_rejects_false_or_changed_native_contracts_before_pixels(self):
        original = deepcopy(self.report)
        changes = (
            ("source", lambda r: r.update(source_commit="c" * 40)),
            ("inventory", lambda r: r.update(inventory_after_sha256="c" * 64)),
            ("money", lambda r: r["after"].update(public_credits=947)),
            ("fake role", lambda r: r["native_career_choice"].update(method="profile injection")),
            ("saved preference", lambda r: r["reopen"].update(server_enabled=True)),
            ("cancelled registration", lambda r: r["reopen"].update(native_registration_present=True)),
            ("not restored", lambda r: r["attestations"].update(inventory_restored=False)),
            ("home role", lambda r: r["screenshots"]["02-home-scale2"].update(native_hub_mode="CHOICE")),
            ("home route", lambda r: r["screenshots"]["03-operations-scale2"].update(native_tab="overview")),
            ("cross dimension", lambda r: r["screenshots"]["06-compass-scale2"].update(viewer_dimension="minecraft:the_nether")),
            ("wrong target", lambda r: r["screenshots"]["06-compass-scale2"]["target"].update(gate=str(uuid.uuid4()))),
            ("removed is not clear", lambda r: r["screenshots"]["11-assignment-unavailable"].update(status="CLEARED")),
            ("stale reopened arrow", lambda r: r["screenshots"]["10-reopened-hidden"].update(status="REGISTERED")),
            ("compact viewport", lambda r: r["screenshots"]["07-assignment-compact"].update(gui_width=640)),
            ("natural claim", lambda r: r.update(natural_progression="passed")),
        )
        for label, change in changes:
            with self.subTest(label=label):
                self.report = deepcopy(original)
                change(self.report)
                self.save()
                with self.assertRaises(ValueError):
                    self.verify()

    def test_rejects_missing_compass_pixels_despite_success_receipt(self):
        self.replace_image("06-compass-scale2", framebuffer(50, 2, False))
        with self.assertRaisesRegex(ValueError, "compass visibility"):
            self.verify()

    def test_rejects_partial_native_hud_occlusion_despite_success_receipt(self):
        # Equivalent occlusion of 27 relative GUI rows leaves the observed
        # 168/384 stripe pixels at the new position; visibility must still fail.
        partial = framebuffer(52, 2, True, covered_rows=(10, 37))
        self.assertEqual(168, partial[2])
        self.replace_image("06-compass-scale2", partial)
        with self.assertRaisesRegex(ValueError, "compass visibility"):
            self.verify()

    def test_rejects_visible_compass_when_preference_is_hidden(self):
        self.replace_image("09-compass-hidden", framebuffer(51, 2, True))
        with self.assertRaisesRegex(ValueError, "compass visibility"):
            self.verify()

    def test_rejects_decoded_duplicate_disguised_by_png_comment(self):
        png, colors, accent = self.images["01-tablet-scale2"]
        altered = png[:-12] + chunk(b"tEXt", b"Comment\0different bytes, identical pixels") + png[-12:]
        self.replace_image("02-home-scale2", (altered, colors, accent))
        with self.assertRaisesRegex(ValueError, "Repeated decoded framebuffer"):
            self.verify()

    def test_rejects_corrupt_png_even_if_receipt_hash_is_updated(self):
        png, colors, accent = self.images["01-tablet-scale2"]
        corrupt = bytearray(png)
        corrupt[-5] ^= 1
        self.replace_image("01-tablet-scale2", (bytes(corrupt), colors, accent))
        with self.assertRaisesRegex(ValueError, "CRC"):
            self.verify()

    def test_cli_does_not_overwrite_or_write_into_original_evidence(self):
        output = Path(self.temp.name) / "navigation-summary.json"
        output.write_text("previous receipt", encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "Preserve previous"):
            reader.main(["--source", self.source, "--root", str(self.root), "--output", str(output)])
        with self.assertRaisesRegex(ValueError, "must not mutate"):
            reader.main(["--source", self.source, "--root", str(self.root), "--output", str(self.evidence / "summary.json")])


if __name__ == "__main__":
    unittest.main()
