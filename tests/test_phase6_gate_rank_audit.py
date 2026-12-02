import hashlib
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import phase6_gate_rank_audit as rank_audit
import audit_phase6_native_resources as audit


class NativeGateRankAuditTests(unittest.TestCase):
    def test_exact_resources_and_no_inferred_rank_routing(self):
        files = {
            "data/fixture/dimension/shared_s.json": {"type": "fixture:flat"},
            "data/fixture/dimension_type/flat.json": {},
            "data/fixture/slr/dungeons/abyss.json": {"ranks": ["SS", "national"], "dimension": "fixture:shared_s"},
            "data/fixture/slr/dungeons/god_named_only.json": {"ranks": ["S"]},
            "data/fixture/dungeons/invalid.json": {"rank": 42, "dimensions": ["not-a-resource"]},
            "data/fixture/dungeon/other_format.json": ["unrecognized"],
            "data/fixture/recipe/god.json": {"rank": "GOD"},
        }
        with zipfile.ZipFile(io.BytesIO(), "w") as z:
            for path, value in files.items():
                z.writestr(path, json.dumps(value))
            result = rank_audit.inspect_gate_resources(z, z.namelist(), 1003429)
        self.assertEqual(result["resources_examined"], 6)
        self.assertEqual(result["upper_rank_candidates"], {
            "SS": ["data/fixture/slr/dungeons/abyss.json"],
            "NATIONAL": ["data/fixture/slr/dungeons/abyss.json"], "GOD": []})
        self.assertEqual(result["dimension_ids"], [{"id": "fixture:shared_s", "type": "fixture:flat", "inline_type": False}])
        self.assertEqual(result["dimension_type_ids"], ["fixture:flat"])
        row = next(x for x in result["dungeon_definitions"] if x["id"] == "fixture:invalid")
        self.assertEqual(row["unsupported_fields"], ["rank", "dimensions"])
        self.assertEqual(result["non_object_resources"], ["data/fixture/dungeon/other_format.json"])
        self.assertFalse(result["runtime_routing_verified"])

    def test_bad_resources(self):
        with zipfile.ZipFile(io.BytesIO(), "w") as z:
            z.writestr("data/fixture/dimension/../x.json", "{}")
            with self.assertRaisesRegex(ValueError, "Unsafe"):
                rank_audit.inspect_gate_resources(z, z.namelist(), 1003429)
        with zipfile.ZipFile(io.BytesIO(), "w") as z:
            z.writestr("data/fixture/slr/dungeons/x.json", " " * (rank_audit.MAX_GATE_RESOURCE_BYTES + 1))
            with self.assertRaisesRegex(ValueError, "bound"):
                rank_audit.inspect_gate_resources(z, z.namelist(), 1679201)

    def test_public_symbols_not_ordinals(self):
        enum = rank_audit.RANK_ENUMS[1003429]
        api = {enum: {"available": True, "public_signatures":
            f"  public static final {enum} SS;\n  public static final int MAX = 9;\n  public static final {enum} NATIONAL;\n"}}
        self.assertEqual(rank_audit.rank_constants(1003429, api), ["SS", "NATIONAL"])
        self.assertEqual(rank_audit.rank_constants(1679201, api), [])
        self.assertEqual(rank_audit.rank_constants(1673957, api), [])
        for project, cls in rank_audit.RANK_ENUMS.items():
            self.assertIn(cls, audit.detailed_classes([cls.replace(".", "/") + ".class"], project))

    def test_pinned_dependency_report_includes_rank_inventory(self):
        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "fixture.jar"
            with zipfile.ZipFile(path, "w") as z:
                z.writestr("data/fixture/slr/dungeons/upper.json", '{"ranks":["GOD"]}')
                z.writestr("data/fixture/dimension/actual.json", '{"type":{"height":128}}')
            pin = {"projectID": 1003429, "size": path.stat().st_size,
                   "sha256": hashlib.sha256(path.read_bytes()).hexdigest()}
            result = audit.inspect(path, pin)["gate_rank_resources"]
            self.assertEqual(result["upper_rank_candidates"]["GOD"], ["data/fixture/slr/dungeons/upper.json"])
            self.assertEqual(result["declared_rank_constants"], [])
            self.assertEqual(result["rank_enum_class"], rank_audit.RANK_ENUMS[1003429])
            self.assertFalse(result["runtime_routing_verified"])
            with self.assertRaisesRegex(ValueError, "hash mismatch"):
                audit.inspect(path, {**pin, "sha256": "0" * 64})


if __name__ == "__main__":
    unittest.main()
