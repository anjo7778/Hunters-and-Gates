"""Offline corruption controls; synthetic receipts do not execute Minecraft."""
import copy
import hashlib
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_slr_system_routing as routing

SOURCE = "a" * 40
CONFIG = '[dungeons]\nreplaceTheirSystem = true\nenableCustomDungeons = true\n[balance]\njejuEnabled = true\n'


def png(phase):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    pixels = b"".join(b"\x00" + bytes((x + y + phase) % 256 for x in range(640 * 3)) for y in range(360))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 640, 360, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b""))


IMAGES = {stage: png(i) for i, stage in enumerate(routing.STAGES)}


class SystemRoutingEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.evidence = self.root / "runtime/client-evidence"
        self.evidence.mkdir(parents=True)
        for path in (self.root / "overrides" / routing.CONFIG, self.evidence.parent / routing.CONFIG):
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(CONFIG, encoding="utf-8")
        proof = {"native_key": routing.NATIVE_KEY, "ordinary_key_screen": routing.ORDINARY_SCREEN,
                 "fixture_scope": routing.FIXTURE_SCOPE, "saved_player_uuid": "12345678-1234-5678-9123-123456789abc"}
        for key in ("ordinary_event_unchanged", "explicit_dungeon_screen_unchanged", "restored_ordinary_event_unchanged",
                    "actual_saved_world_reopened", "native_progression_preserved", "fixture_state_restored"):
            proof[key] = True
        captures = {}
        for index, stage in enumerate(routing.STAGES):
            state = {"stage": stage, "window": routing.STATUS_WINDOW, "windows": 1, "render_calls": 4,
                     "dungeon_authority": stage != "before_architect", "gameplay_focus": True}
            proof[stage] = state
            name = "slr_system_" + stage
            data = IMAGES[stage]
            (self.evidence / (name + ".png")).write_bytes(data)
            captures[name] = {"filename": name + ".png", "sha256": hashlib.sha256(data).hexdigest(),
                              "width": 640, "height": 360, "sampled_colors": 100,
                              "render_frame": 50 + index * 20, "world_frame": 40 + index * 20,
                              "native_system_routing": dict(state, frame_render_calls=1)}
        self.receipt = {"schema": 1, "status": "focused_passed", "verification_scope": "focused_system_routing",
                        "source_commit": SOURCE, "gallery_selection": [], "native_system_routing": proof,
                        "checks": list(routing.execution_order()), "screenshots": captures}

    def verify(self, receipt=None, presentation="pinned", source=SOURCE):
        (self.evidence / "result.json").write_text(json.dumps(self.receipt if receipt is None else receipt), encoding="utf-8")
        return routing.verify(self.evidence, source, presentation, self.root)

    def reject(self, mutate):
        value = copy.deepcopy(self.receipt)
        mutate(value)
        with self.assertRaises(ValueError):
            self.verify(value)

    def test_complete_focused_receipt_cannot_promote_full_acceptance(self):
        result = self.verify()
        self.assertTrue(result["native_status_key_route_passed"])
        self.assertEqual(len(result["screenshot_sha256"]), 4)
        self.assertFalse(result["full_client_acceptance_passed"])
        self.assertFalse(result["earned_unlock_playthrough_passed"])
        self.assertFalse(result["approved_for_activation"])

    def test_prefers_sls_only_with_its_actual_isolated_config(self):
        with self.assertRaises(ValueError):
            self.verify(presentation="prefer-sls")
        (self.evidence.parent / routing.CONFIG).write_text(CONFIG.replace("replaceTheirSystem = true", "replaceTheirSystem = false"))
        self.assertEqual(self.verify(presentation="prefer-sls")["presentation"], "prefer-sls")
        with self.assertRaises(ValueError):
            self.verify()

    def test_no_gameplay_config_change_is_accepted(self):
        (self.evidence.parent / routing.CONFIG).write_text(CONFIG.replace("jejuEnabled = true", "jejuEnabled = false"))
        with self.assertRaises(ValueError):
            self.verify()

    def test_rejects_wrong_source_scope_status_and_incomplete_result(self):
        for key, value in (("source_commit", "b" * 40), ("status", "passed"), ("status", "running"),
                           ("status", "failed"), ("verification_scope", "full"), ("gallery_selection", ["sans"]),
                           ("error", "native route failed"), ("schema", True)):
            with self.subTest(key=key, value=value):
                self.reject(lambda r: r.update({key: value}))
        with self.assertRaises(ValueError):
            self.verify(source="local")

    def test_rejects_guessed_key_and_unrelated_native_screen(self):
        for key, value in (("native_key", "key.sololeveling.status"),
                           ("ordinary_key_screen", "net.solocraft.client.gui.system.SystemPanelScreen"),
                           ("fixture_scope", "earned native unlock"), ("saved_player_uuid", "missing")):
            with self.subTest(key=key):
                self.reject(lambda r: r["native_system_routing"].update({key: value}))

    def test_requires_events_reopen_restoration_and_unmodified_progression(self):
        for key in ("ordinary_event_unchanged", "explicit_dungeon_screen_unchanged", "restored_ordinary_event_unchanged",
                    "actual_saved_world_reopened", "native_progression_preserved", "fixture_state_restored"):
            for value in (False, 1, None):
                with self.subTest(key=key, value=value):
                    self.reject(lambda r: r["native_system_routing"].update({key: value}))

    def test_requires_every_actual_status_stage_and_authority_transition(self):
        for stage in routing.STAGES:
            with self.subTest(stage=stage):
                self.reject(lambda r: r["native_system_routing"].pop(stage))
                self.reject(lambda r: r["native_system_routing"][stage].update(dungeon_authority=stage == "before_architect"))
            for field, value in (("windows", 2), ("windows", True), ("render_calls", 0), ("render_calls", True),
                                 ("gameplay_focus", False), ("window", "mock.StatusWindow")):
                with self.subTest(stage=stage, field=field):
                    self.reject(lambda r: r["native_system_routing"][stage].update({field: value}))

    def test_requires_live_status_observation_at_each_original_capture(self):
        name = "slr_system_after_architect"
        for key, value in (("render_calls", 1), ("dungeon_authority", False), ("stage", "before_architect"),
                           ("frame_render_calls", 0), ("frame_render_calls", True), ("frame_render_calls", 100)):
            with self.subTest(key=key):
                self.reject(lambda r: r["screenshots"][name]["native_system_routing"].update({key: value}))
        self.reject(lambda r: r["screenshots"][name].pop("native_system_routing"))
        self.reject(lambda r: r["screenshots"][name]["native_system_routing"].pop("frame_render_calls"))
        self.reject(lambda r: r["screenshots"][name].update(render_frame=1))
        self.reject(lambda r: r["screenshots"][name].update(world_frame=1))

    def test_rejects_missing_duplicate_or_reordered_execution(self):
        self.reject(lambda r: r["checks"].remove("System routing world fully disconnects"))
        self.reject(lambda r: r["checks"].append("clean native System routing shutdown"))
        self.reject(lambda r: r.update(checks=list(reversed(r["checks"]))))

    def test_rejects_missing_extra_changed_or_redirected_images(self):
        name = "slr_system_before_architect"
        self.reject(lambda r: r["screenshots"].pop(name))
        self.reject(lambda r: r["screenshots"].update(unrelated={}))
        for field, value in (("filename", "../other.png"), ("sha256", "b" * 64),
                             ("width", 1280), ("sampled_colors", 1)):
            with self.subTest(field=field):
                self.reject(lambda r: r["screenshots"][name].update({field: value}))
        path = self.evidence / (name + ".png")
        path.write_bytes(path.read_bytes() + b"changed")
        with self.assertRaises(ValueError):
            self.verify()

    def test_rejects_symlinked_capture(self):
        path = self.evidence / "slr_system_before_architect.png"
        other = self.root / "outside.png"
        path.rename(other)
        path.symlink_to(other)
        with self.assertRaises(ValueError):
            self.verify()

    def test_rejects_duplicate_json_fields(self):
        self.verify()
        path = self.evidence / "result.json"
        path.write_text(path.read_text().replace('"source_commit":', '"source_commit": "' + SOURCE + '", "source_commit":', 1))
        with self.assertRaises(ValueError):
            routing.verify(self.evidence, SOURCE, root=self.root)


if __name__ == "__main__":
    unittest.main()
