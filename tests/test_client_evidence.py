"""The client gate must reject stale evidence, incomplete runs, and changed images."""
from pathlib import Path
import hashlib
import json
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_client_smoke as client


def png_fixture():
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    pixels = b"".join(b"\0" + bytes((x * 17 + y * 31) % 256 for x in range(640 * 3)) for y in range(360))
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 640, 360, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b"")


class ClientEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.evidence = self.root / "evidence"
        self.evidence.mkdir()
        data = png_fixture()
        self.result = {"schema": 1, "status": "passed", "source_commit": "abc123", "world_frames": 300,
            "catalog_sha256":client.CATALOG_SHA,
            "compatibility_mods": {"epicfight": True, "wom": True}, "observed_beam_geometry": {"length": 24, "direction": [0, 0, 1]},
            "observed_render_types": [0, 1, 2, 3, 4], "family_native_casts":list(client.GALLERY),
            "family_gameplay":{key:{"mana_before":1000,"mana_after":900,"evolution_eligible":True,"base_scale":1} for key in client.GALLERY},
            "family_native_models":{key:[s["entity"] for s in a["operators"] if s["type"]=="summon"] for key,a in client.GALLERY.items()},
            "family_render_audit":{key:[a["family"]+":effect_4",a["family"]+":beam_firing"] for key,a in client.GALLERY.items()}, "screenshots": {}, "checks": [
                "unawakened command rejects assignment", "native skills synchronize before System unlock",
                "combat off cannot cast", "survival cast consumes native mana", "cooldown repeat does not spend twice",
                "insufficient mana cannot create a cast", "second skill page synchronized", "shortcut moves to supported ground",
                "mantle buffs actual player attributes", "arc damages native-valid target", "family change clears mantle",
                "real damage event credits guard energy", "kinetic release damages target and spends charge",
                "family and native progress survive actual reconnect", "clean singleplayer shutdown",
                "phase native movement crosses solid wall", "phase restores native collision and gravity", "phase client collision restores"]}
        for name in client.REQUIRED:
            (self.evidence / (name + ".png")).write_bytes(data)
            self.result["screenshots"][name] = {"filename": name + ".png", "width": 640, "height": 360,
                "client_actor_scale":2 if name in {"family_titan_1","family_titan_authority"} else 1,
                "sampled_colors": 120, "sha256": hashlib.sha256(data).hexdigest()}
        self.save()

    def save(self):
        (self.evidence / "result.json").write_text(json.dumps(self.result), encoding="utf-8")

    def test_current_complete_evidence_passes_but_wrong_source_fails(self):
        self.assertEqual(client.verify(self.evidence, "abc123")["status"], "passed")
        with self.assertRaisesRegex(ValueError, "current source"):
            client.verify(self.evidence, "different")

    def test_failed_or_incomplete_run_cannot_pass(self):
        for status in ("running", "failed", "not_run"):
            self.result["status"] = status
            self.save()
            with self.assertRaises(ValueError):
                client.verify(self.evidence, "abc123")
        self.result["status"] = "passed"
        self.result["checks"].remove("family and native progress survive actual reconnect")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")

    def test_missing_render_type_or_beam_is_rejected(self):
        self.result["observed_render_types"] = [0, 1]
        self.save()
        with self.assertRaisesRegex(ValueError, "construct models"):
            client.verify(self.evidence, "abc123")
        self.result["observed_render_types"] = [0, 1, 2, 3, 4]
        del self.result["screenshots"]["gaster_beam"]
        self.save()
        with self.assertRaisesRegex(ValueError, "beam"):
            client.verify(self.evidence, "abc123")

    def test_altered_image_and_unexpected_path_are_rejected(self):
        path = self.evidence / "gaster_blaster.png"
        path.write_bytes(path.read_bytes() + b"changed")
        with self.assertRaisesRegex(ValueError, "hash"):
            client.verify(self.evidence, "abc123")
        self.result["screenshots"]["gaster_blaster"]["filename"] = "../outside.png"
        self.save()
        with self.assertRaisesRegex(ValueError, "path"):
            client.verify(self.evidence, "abc123")

    def test_catalogue_entries_and_cooldowns_are_not_render_evidence(self):
        key=next(iter(client.GALLERY))
        del self.result["family_render_audit"][key];self.save()
        with self.assertRaisesRegex(ValueError,"production renderer"):client.verify(self.evidence,"abc123")
        self.result["family_render_audit"][key]=[client.GALLERY[key]["family"]+":effect_4"]
        self.result["family_native_casts"].remove(key);self.save()
        with self.assertRaisesRegex(ValueError,"native skill"):client.verify(self.evidence,"abc123")

    def test_no_effect_cast_and_sigil_without_summon_are_rejected(self):
        key=next(iter(client.GALLERY));self.result["family_gameplay"][key]["mana_after"]=1000;self.save()
        with self.assertRaisesRegex(ValueError,"accepted gameplay"):client.verify(self.evidence,"abc123")
        self.result["family_gameplay"][key]["mana_after"]=900
        summon=next(key for key,a in client.GALLERY.items() if any(s["type"]=="summon" for s in a["operators"]))
        del self.result["family_native_models"][summon];self.save()
        with self.assertRaisesRegex(ValueError,"summon model"):client.verify(self.evidence,"abc123")

    def test_transformation_requires_actual_client_scale(self):
        self.result["screenshots"]["family_titan_1"]["client_actor_scale"]=1;self.save()
        with self.assertRaisesRegex(ValueError,"transformation scale"):client.verify(self.evidence,"abc123")

    def test_diagnostics_are_bounded_and_scrubbed(self):
        logs = self.root / "logs"
        logs.mkdir()
        (logs / "latest.log").write_text("old line\n" * 50000 + "access_token=secret-value --accessToken, game-token admin@example.com 127.0.0.1\n")
        (self.root / "accounts.json").write_text("never copy this")
        client.collect(self.root, self.evidence)
        diagnostic = self.evidence / "diagnostic-latest.log.txt"
        text = diagnostic.read_text()
        self.assertLessEqual(diagnostic.stat().st_size, 270000)
        self.assertNotIn("secret-value", text)
        self.assertNotIn("game-token", text)
        self.assertNotIn("admin@example.com", text)
        self.assertNotIn("127.0.0.1", text)
        self.assertFalse((self.evidence / "accounts.json").exists())

    def test_missing_compatibility_mod_or_invalid_beam_cannot_pass(self):
        self.result["compatibility_mods"]["wom"]=False;self.save()
        with self.assertRaisesRegex(ValueError,"Weapons of Miracles"):client.verify(self.evidence,"abc123")
        self.result["compatibility_mods"]["wom"]=True
        self.result["observed_beam_geometry"]["direction"]=[float("nan"),0,1];self.save()
        with self.assertRaisesRegex(ValueError,"beam geometry"):client.verify(self.evidence,"abc123")


if __name__ == "__main__":
    unittest.main()
