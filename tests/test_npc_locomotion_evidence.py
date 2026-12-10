"""Synthetic verifier fixtures, never evidence that Minecraft was rendered."""
import copy
import hashlib
import json
from pathlib import Path
import struct
import tempfile
import unittest
import uuid
import zlib

from tools.verify_npc_locomotion import RENDERER, STAGES, verify


SOURCE = "a" * 40


def fixture(directory):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 960, 540, 8, 2, 0, 0, 0))
           + chunk(b"IDAT", zlib.compress((b"\0" + b"\0" * (960 * 3)) * 540)) + chunk(b"IEND", b""))
    server = {key: str(uuid.uuid4()) for key in
              ("hunter_uuid", "unmanaged_hunter_uuid", "secretary_uuid", "profile_uuid")}
    server.update(native_goals_preserved=True, cleanup_complete=True, equipment_preserved=True,
                  stats_preserved=True, original_hunter_texture="hunter_society:textures/fixture.png")
    server["stages"] = {}
    captures = {}
    for stage, (name, identity, motion) in STAGES.items():
        moving = motion in {"WALK", "RUN"}
        server["stages"][stage] = {
            "entity_uuid": server[identity], "native_goals_preserved": True, "base_speed_preserved": True,
            "native_tick_count": 20, "server_displacement": 1 if moving else 0,
            "no_ai": stage == "SECRETARY_IDLE", "path_accepted": moving, "sprinting": motion == "RUN",
        }
        animation = f"epicfight:biped/living/{motion.lower()}"
        captures[name] = {
            "stage": stage, "entity_uuid": server[identity], "animation": animation,
            "expected_animation": animation, "motion": motion, "expected_motion": motion,
            "renderer": RENDERER, "mesh": "yesman.epicfight.client.mesh.HumanoidMesh",
            "completed_native_draws": 12, "completed_draw_frame": 100,
            "leg_joints": ["Thigh_R", "Leg_R", "Thigh_L", "Leg_L"],
            "client_displacement": .8 if moving else 0, "distinct_leg_poses": 5,
            "original_renderer_texture": server["original_hunter_texture"],
            "main_hand": "minecraft:iron_sword", "chest": "minecraft:iron_chestplate",
            "animated_armor_events": 12, "completed_overlay_draws": 24,
            "overlay_distinct_pose_matrices": 5,
            "overlay_textures": [f"sololeveling:textures/fixture_{i}.png" for i in range(3)],
            "file": f"{name}.png", "width": 960, "height": 540,
            "sha256": hashlib.sha256(png).hexdigest(),
        }
        (directory / f"{name}.png").write_bytes(png)
    return {"status": "passed", "source_commit": SOURCE, "world_frames": 100,
            "npc_locomotion": {"server": server, "client": {"stages": captures}, "screenshots": captures}}


class NpcLocomotionEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.directory = Path(self.temp.name)
        self.report = fixture(self.directory)

    def test_complete_synthetic_fixture_and_serialized_report(self):
        report = json.loads(json.dumps(self.report))
        result = verify(report, self.directory, SOURCE)
        self.assertEqual(result["stages"], 6)
        self.assertEqual(result["native_actors"], 3)

    def test_wrong_source_or_substituted_actor_is_rejected(self):
        for wrong in ("source", "identity"):
            with self.subTest(wrong=wrong):
                report = copy.deepcopy(self.report)
                if wrong == "source":
                    report["source_commit"] = "b" * 40
                else:
                    report["npc_locomotion"]["server"]["stages"]["HUNTER_RUN"]["entity_uuid"] = str(uuid.uuid4())
                with self.assertRaises(ValueError):
                    verify(report, self.directory, SOURCE)

    def test_animation_name_alone_does_not_prove_navigation_or_draw(self):
        changes = [("client_displacement", 0), ("distinct_leg_poses", 1),
                   ("completed_native_draws", 0), ("renderer", "vanilla.preview")]
        for key, value in changes:
            with self.subTest(key=key):
                report = copy.deepcopy(self.report)
                report["npc_locomotion"]["screenshots"]["npc_hunter_run"][key] = value
                with self.assertRaises(ValueError):
                    verify(report, self.directory, SOURCE)
        self.report["npc_locomotion"]["server"]["stages"]["HUNTER_WALK"]["server_displacement"] = 0
        with self.assertRaises(ValueError):
            verify(self.report, self.directory, SOURCE)

    def test_clothing_and_armor_require_actual_draws(self):
        for capture, key, value in [("npc_hunter_walk", "animated_armor_events", 0),
                                    ("npc_unmanaged_hunter_walk", "completed_overlay_draws", 0),
                                    ("npc_unmanaged_hunter_walk", "overlay_distinct_pose_matrices", 1),
                                    ("npc_unmanaged_hunter_walk", "overlay_textures", [])]:
            with self.subTest(key=key):
                report = copy.deepcopy(self.report)
                report["npc_locomotion"]["screenshots"][capture][key] = value
                with self.assertRaises(ValueError):
                    verify(report, self.directory, SOURCE)

    def test_incomplete_cleanup_or_changed_service_role_is_rejected(self):
        for problem in ("cleanup", "secretary"):
            with self.subTest(problem=problem):
                report = copy.deepcopy(self.report)
                server = report["npc_locomotion"]["server"]
                if problem == "cleanup":
                    server["cleanup_complete"] = False
                else:
                    server["stages"]["SECRETARY_IDLE"]["no_ai"] = False
                with self.assertRaises(ValueError):
                    verify(report, self.directory, SOURCE)

    def test_modified_image_or_escaped_path_is_rejected(self):
        altered = self.directory / "npc_hunter_idle.png"
        altered.write_bytes(altered.read_bytes() + b"changed")
        with self.assertRaisesRegex(ValueError, "hash mismatch"):
            verify(self.report, self.directory, SOURCE)
        self.report = fixture(self.directory)
        self.report["npc_locomotion"]["screenshots"]["npc_hunter_idle"]["file"] = "../outside.png"
        with self.assertRaisesRegex(ValueError, "capture path"):
            verify(self.report, self.directory, SOURCE)
