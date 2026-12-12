"""Actual candidate-definition controls. These are not Minecraft gameplay receipts."""
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import alpha1_profile as alpha
import packlib


class AwakeningDefinitionTests(unittest.TestCase):
    def test_real_runtime_retains_every_selected_owner_and_no_physical_provider(self):
        original = packlib.validate(ROOT)[1]
        actual = alpha.runtime_pins(ROOT)
        retained = [p for p in original["mods"] + original["external_runtime"] if p.get("runtimeGroup") != "transport"]
        self.assertEqual({p["sha256"] for p in actual}, {p["sha256"] for p in retained + alpha.delivery_pins(ROOT)})
        self.assertFalse(alpha.TRANSPORT_PROJECTS & {p.get("projectID") for p in actual})
        self.assertTrue({1003429, 1686831, 269024, 405076, 482378, 245755, 531761}.issubset({p.get("projectID") for p in actual}))
        self.assertTrue(any(p.get("runtimeGroup") == "food" for p in actual))
        self.assertTrue(any(p.get("runtimeGroup") == "currency" for p in actual))

    def test_generated_definition_validates_without_mutating_active_pins_or_inventing_a_release(self):
        before = {p:hashlib.sha256((ROOT/p).read_bytes()).hexdigest() for p in ("manifest.json", "pack.lock.json")}
        manifest, lock, configs = alpha.definition(ROOT)
        self.assertEqual(lock["first_party"], [])
        self.assertEqual(manifest["version"], "0.7.1-alpha.1")
        self.assertIn(b'profile = "alpha1-awakening-v1"', configs["overrides/config/huntersgates-release.toml"])
        self.assertIn(b'enableCosts = false', configs["overrides/config/waystones-common.toml"])
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name, data in {"manifest.json":alpha.encoded(manifest), "pack.lock.json":alpha.encoded(lock), **configs}.items():
                target = root/name; target.parent.mkdir(parents=True, exist_ok=True); target.write_bytes(data)
            checked = packlib.validate(root)
            self.assertEqual(checked[1]["overrides"], lock["overrides"])
        self.assertEqual(before, {p:hashlib.sha256((ROOT/p).read_bytes()).hexdigest() for p in before})

    def test_audit_normalization_preserves_real_file_ids_and_closed_delivery_schema(self):
        source = alpha.audit(ROOT)
        pins = alpha.delivery_pins(ROOT)
        for audited, pin in zip(source["mods"], pins):
            self.assertEqual(set(pin), set(alpha.DELIVERY_FIELDS))
            self.assertEqual((pin["projectID"], pin["fileID"], pin["sha256"], pin["size"]),
                             (audited["projectID"], audited["fileID"], audited["sha256"], audited["size"]))
            packlib._curseforge(pin)

    def test_missing_duplicate_unknown_or_prematurely_activated_audits_are_rejected(self):
        original = alpha.audit(ROOT)
        cases = []
        for key, value in (("schema", True), ("profile", "legacy"), ("approvedForActivation", True), ("minecraft", "1.21.2")):
            altered = deepcopy(original); altered[key] = value; cases.append(altered)
        for mods in (original["mods"][:1], [original["mods"][0]] * 2):
            altered = deepcopy(original); altered["mods"] = mods; cases.append(altered)
        for field, value in (("projectID", 1), ("fileID", 1), ("modVersion", "99"), ("url", "https://example.invalid/mod.jar")):
            altered = deepcopy(original); altered["mods"][0][field] = value; cases.append(altered)
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory); path = root/alpha.LOCK; path.parent.mkdir()
            for altered in cases:
                path.write_text(json.dumps(altered))
                with self.subTest(altered=altered), self.assertRaises(packlib.PackError):
                    alpha.audit(root)

    def test_candidate_preparation_cannot_target_a_save_or_existing_profile(self):
        with self.assertRaisesRegex(packlib.PackError, "new directory"):
            alpha.prepare_candidate(ROOT, ROOT/"saves", ROOT/"addon/build/libs/missing.jar")
        with self.assertRaisesRegex(packlib.PackError, "actual newly built"):
            alpha.prepare_candidate(ROOT, ROOT/"addon/build/test-not-created", ROOT/"pack.lock.json")


if __name__ == "__main__":
    unittest.main()
