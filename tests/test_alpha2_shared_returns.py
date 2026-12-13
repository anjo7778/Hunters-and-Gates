"""Only synthetic decoder inputs here. Never modify a retained trial or use these for progression."""
import gzip
import hashlib
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import inspect_alpha2_shared_returns as reader


def field(kind, name, payload):
    key = name.encode()
    return struct.pack(">BH", kind, len(key)) + key + payload


def player(*, settled=False):
    stats = b"".join(field(6, key, struct.pack(">d", (150 if key == "Level" else 310) if settled and key in ("Level", "SkillPoints") else 1.5)) for key in
                     ("Xp", "Level", "SkillPoints", "Strength", "MP", "golds"))
    attachment = field(10, "sololeveling:player_variables", stats + b"\0")
    raw = (field(11, "UUID", struct.pack(">I", 4) + uuid.UUID(int=1).bytes)
           + field(5, "Health", struct.pack(">f", 4))
           + field(3, "foodLevel", struct.pack(">i", 6))
           + field(5, "foodSaturationLevel", struct.pack(">f", 0))
           + field(10, "neoforge:attachments", attachment + b"\0"))
    return gzip.compress(field(10, "", raw + b"\0"))


class DiagnosticTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.run_dir = Path(tmp.name).resolve()
        self.root = self.run_dir / "runtime/shared-monarch-evidence/iron_body"
        self.root.mkdir(parents=True)
        (self.run_dir / "result.json").write_text(json.dumps({
            "schema": 1, "run": self.run_dir.name, "identity": "iron_body", "status": "failed",
            "source_commit": "a"*40, "source_tree": "b"*40}))
        self.stage = {"kind": "DISCOVERY", "attempt": str(uuid.UUID(int=2)), "return": str(uuid.UUID(int=3))}
        for source, data in (("player", player()), ("world", b"world hash fixture")):
            name = f"discovery-{source}.original.nbt"
            (self.root / name).write_bytes(data)
            self.stage[source + "_file"] = "shared-monarch-evidence/iron_body/" + name
            self.stage[source + "_sha256"] = hashlib.sha256(data).hexdigest()
        self.row = {"status": "failed", "identity": "iron_body", "actor": str(uuid.UUID(int=1)),
                    "returned_stages": [self.stage], "completed_return_checkpoints": 1,
                    "combined_journey_qualified": False}

    def observe(self):
        (self.root / "journey.failure.original.json").write_text(json.dumps(self.row))
        return reader.inspect(self.run_dir)

    def test_partial_diagnostics_stay_failed_on_either_separator(self):
        for sep in ("\\", "/"):
            self.stage["player_file"] = sep.join(["shared-monarch-evidence", "iron_body", "discovery-player.original.nbt"])
            result = self.observe()
            self.assertTrue(result["diagnostic_only"])
            self.assertEqual(result["host_status"], "failed")
            self.assertEqual(result["returns"][0]["Xp"], 1.5)

    def test_bank_inspection_requires_the_host_console_and_stays_diagnostic(self):
        saved = player(settled=True)
        (self.root / "discovery-player.original.nbt").write_bytes(saved)
        self.stage["player_sha256"] = hashlib.sha256(saved).hexdigest()
        self.observe()
        console = self.run_dir / "console.original.log"
        host = self.run_dir / "result.json"
        with self.assertRaisesRegex(ValueError, "Missing or linked native console"):
            reader.inspect(self.run_dir, banks=True)
        def attach(raw):
            console.write_bytes(raw)
            doc = json.loads(host.read_bytes())
            doc["console_sha256"] = hashlib.sha256(raw).hexdigest()
            host.write_text(json.dumps(doc))
        attach(b"native output\n")
        result = reader.inspect(self.run_dir, banks=True)
        self.assertTrue(result["diagnostic_only"])
        self.assertEqual(result["journey_status"], "failed")
        self.assertEqual(result["settled_banks"], [
            dict(kind="DISCOVERY", level=150, xp=1.5, points=310, award=0)])
        console.write_bytes(b"other log\n")
        with self.assertRaisesRegex(ValueError, "Changed native console"):
            reader.inspect(self.run_dir, banks=True)
        attach(b"HG_AUTHORITY_SETTLED_BANK PARTIAL " + b"a"*64 + b"\n")
        with self.assertRaisesRegex(ValueError, "post-level native checkpoint"):
            reader.inspect(self.run_dir, banks=True)

    def test_reject_changed_world(self):
        (self.root / "discovery-world.original.nbt").write_bytes(b"changed")
        with self.assertRaisesRegex(ValueError, "world record"):
            self.observe()

    def test_reject_different_character(self):
        self.row["actor"] = str(uuid.UUID(int=4))
        with self.assertRaisesRegex(ValueError, "own this journey"):
            self.observe()

    def test_reject_notional_qualification_or_unordered_prefix(self):
        self.row["combined_journey_qualified"] = True
        with self.assertRaisesRegex(ValueError, "scope mismatch"):
            self.observe()
        self.row["combined_journey_qualified"] = False
        self.stage["kind"] = "DIVINE"
        with self.assertRaisesRegex(ValueError, "ordered prefix"):
            self.observe()

    def test_reject_alias_and_competing_result(self):
        self.stage["world_file"] = "../somewhere"
        with self.assertRaisesRegex(ValueError, "path"):
            self.observe()
        (self.root / "journey.original.json").write_text("{}")
        with self.assertRaisesRegex(ValueError, "competing"):
            self.observe()
