import base64
import importlib.util
import io
import json
from pathlib import Path
import tempfile
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("stage_phase6_monsters", ROOT / "tools/stage_phase6_monsters.py")
stage = importlib.util.module_from_spec(spec)
spec.loader.exec_module(stage)

class MonsterStagingTests(unittest.TestCase):
    def test_archive_hash_rejects_wrong_archive(self):
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp)
            (p / "wrong.zip").write_bytes(b"not the licensed source archive")
            with self.assertRaisesRegex(ValueError, "SHA-256"):
                stage.stage(p / "wrong.zip", p / "missing.json", p / "output")
            self.assertFalse((p / "output").exists())

    def test_external_gltf_buffer_is_rejected(self):
        model = {"asset": {"version": "2.0"}, "buffers": [{"uri": "../outside.bin", "byteLength": 3}]}
        with self.assertRaisesRegex(ValueError, "External"):
            stage.inspect_gltf(json.dumps(model), {})

    def test_invalid_view_is_rejected(self):
        model = {"asset": {"version": "2.0"},
                 "buffers": [{"uri": "data:application/octet-stream;base64," + base64.b64encode(b"123").decode(), "byteLength": 3}],
                 "bufferViews": [{"buffer": 0, "byteOffset": 1, "byteLength": 5}]}
        with self.assertRaisesRegex(ValueError, "Out-of-range"):
            stage.inspect_gltf(json.dumps(model), {})

    def test_missing_zip_member_is_rejected(self):
        buf = io.BytesIO()
        with zipfile.ZipFile(buf, "w") as z:
            z.writestr("other", "test")
        with zipfile.ZipFile(buf) as z:
            with self.assertRaisesRegex(ValueError, "Missing"):
                stage.read_member(z, "wanted")

    def test_pilot_source_evidence(self):
        evidence = json.loads((ROOT / "asset-library/phase6-monster-source-checkpoint.json").read_text())
        self.assertEqual(evidence["archive_sha256"], stage.ARCHIVE_SHA)
        self.assertEqual(evidence["validated_candidates"], 23)
        self.assertEqual(evidence["distinct_source_meshes"], 20)
        self.assertEqual({p["id"] for p in evidence["pilot"]}, set(stage.DEFAULT_IDS))
        for p in evidence["pilot"]:
            self.assertGreater(p["joints"], 0)
            self.assertGreater(p["triangles"], 0)
            self.assertGreater(p["attack_ticks"], 0)
            self.assertFalse(p["runtime_registered"])
