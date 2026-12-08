import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import prepare_hunterlife_mca_policy as policy


class McaPolicyTransformTests(unittest.TestCase):
    def test_only_root_boolean_tokens_change(self):
        before = (
            '{\r\n  "version": 2, "launchIntoDestiny" : true,\r\n'
            '  "overwriteOriginalVillagers":true, "fractionOfVanillaVillages": 0.12500,\r\n'
            '  "custom": {"launchIntoDestiny": true, "quote": "\\\"true\\\"", "name": "Citoyen é"},\r\n'
            '  "precise": 1234567890.12345678901234567890, "list": [null, false, "true"]\r\n}\r\n'
        ).encode("utf-8")
        expected = before.replace(b'"launchIntoDestiny" : true', b'"launchIntoDestiny" : false')
        expected = expected.replace(b'"overwriteOriginalVillagers":true', b'"overwriteOriginalVillagers":false')
        after, original = policy.transform_config(before)
        self.assertEqual(after, expected)
        self.assertEqual(original, {key: True for key in policy.POLICY_KEYS})

    def test_escaped_root_names_are_resolved_without_rewriting_them(self):
        before = b'{"version":2,"launchInto\\u0044estiny":true,"overwriteOriginalVillagers":true}'
        after, _ = policy.transform_config(before)
        self.assertEqual(after, before.replace(b":true", b":false"))

    def test_existing_false_flags_are_unchanged(self):
        before = b'{"version":2,"launchIntoDestiny":false,"overwriteOriginalVillagers":false}'
        after, original = policy.transform_config(before)
        self.assertEqual(after, before)
        self.assertEqual(original, {key: False for key in policy.POLICY_KEYS})

    def test_native_default_seed_contains_no_other_policy(self):
        after, original = policy.default_config()
        self.assertEqual(json.loads(after), {"version": 2, **{key: False for key in policy.POLICY_KEYS}})
        self.assertEqual(original, {key: True for key in policy.POLICY_KEYS})

    def test_targeted_policy_preserves_native_villager_conversion(self):
        before = b'{"version":2,"launchIntoDestiny":true,"overwriteOriginalVillagers":true,"ratio":0.12500}'
        after, _ = policy.transform_config(before, policy.OWNED_POPULATION_POLICY)
        self.assertEqual(after, before.replace(b'"launchIntoDestiny":true', b'"launchIntoDestiny":false'))
        historical, _ = policy.transform_config(before, policy.POLICY)
        self.assertFalse(json.loads(historical)["overwriteOriginalVillagers"])

    def test_targeted_policy_restores_conversion_from_copied_global_workaround(self):
        before = b'{"version":2,"launchIntoDestiny":false,"overwriteOriginalVillagers":false,"other":[true,1]}'
        after, original = policy.transform_config(before, policy.OWNED_POPULATION_POLICY)
        self.assertEqual(after, before.replace(b'"overwriteOriginalVillagers":false', b'"overwriteOriginalVillagers":true'))
        self.assertEqual(original, {key: False for key in policy.POLICY_KEYS})

    def test_policies_cannot_reuse_each_others_evidence_directory(self):
        self.assertEqual(policy.directory_suffix(policy.POLICY), "-mca-policy")
        self.assertEqual(policy.directory_suffix(policy.OWNED_POPULATION_POLICY), "-mca-owned-population")
        self.assertEqual(policy.directory_suffix("off"), "")
        with self.assertRaises(ValueError):
            policy.directory_suffix("implicit")

    def test_duplicate_keys_anywhere_are_rejected(self):
        candidates = [
            b'{"version":2,"launchIntoDestiny":true,"launchIntoDestiny":false,"overwriteOriginalVillagers":true}',
            b'{"version":2,"launchIntoDestiny":true,"launchInto\\u0044estiny":false,"overwriteOriginalVillagers":true}',
            b'{"version":2,"launchIntoDestiny":true,"overwriteOriginalVillagers":true,"nested":{"x":1,"x":2}}',
        ]
        for raw in candidates:
            with self.subTest(raw=raw), self.assertRaises(ValueError):
                policy.transform_config(raw)

    def test_native_reset_or_ambiguous_inputs_are_rejected(self):
        candidates = [
            b'null', b'[]', b'{}', b'\xff', b'\xef\xbb\xbf{}',
            b'{"version":1,"launchIntoDestiny":true,"overwriteOriginalVillagers":true}',
            b'{"version":2.0,"launchIntoDestiny":true,"overwriteOriginalVillagers":true}',
            b'{"version":true,"launchIntoDestiny":true,"overwriteOriginalVillagers":true}',
            b'{"version":2,"launchIntoDestiny":"false","overwriteOriginalVillagers":true}',
            b'{"version":2,"launchIntoDestiny":false,"overwriteOriginalVillagers":0}',
            b'{"version":2,"launchIntoDestiny":true}',
            b'{"version":2,"launchIntoDestiny":true,"overwriteOriginalVillagers":true,"x":NaN}',
            b'{"version":2,"launchIntoDestiny":true,"overwriteOriginalVillagers":true}{}',
        ]
        for raw in candidates:
            with self.subTest(raw=raw), self.assertRaises(ValueError):
                policy.transform_config(raw)

    def test_oversize_config_is_rejected(self):
        with self.assertRaises(ValueError):
            policy.transform_config(b" " * (policy.MAX_CONFIG_BYTES + 1))


class McaPolicyPreparationTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.target = self.root / "new-trial"
        self.args = {"policy": policy.POLICY, "source_commit": "a" * 40, "mca_jar": self.root / "mca.jar"}

    def prepare_with_reviewed_archive(self, **kwargs):
        # Filesystem controls use a stand-in archive witness. Transformation and
        # archive rejection have separate tests; this does not claim mod execution.
        with patch.object(policy, "verify_mca_archive", return_value=dict(policy.MCA_IDENTITY)):
            return policy.prepare(self.target, **{**self.args, **kwargs})

    def test_new_fixture_and_receipt_preserve_original_config(self):
        source = self.root / "mca.json"
        raw = b'{"version":2,"launchIntoDestiny":true,"overwriteOriginalVillagers":true,"other":{"x":7}}'
        source.write_bytes(raw)
        receipt = self.prepare_with_reviewed_archive(source_config=source)
        self.assertEqual(source.read_bytes(), raw)
        candidate = self.target / "config/mca.json"
        self.assertEqual(candidate.read_bytes(), raw.replace(b":true", b":false"))
        self.assertEqual(receipt["config_sha256"], hashlib.sha256(candidate.read_bytes()).hexdigest())
        self.assertEqual(receipt["source_config"]["sha256"], hashlib.sha256(raw).hexdigest())
        self.assertEqual(json.loads((self.target / policy.RECEIPT_NAME).read_bytes()), receipt)
        self.assertFalse(receipt["nativeConfigObserved"])
        self.assertFalse(receipt["nativeGameplayPassed"])
        self.assertFalse(receipt["approvedForActivation"])
        self.assertEqual((self.target / policy.SNAPSHOT_NAME).read_bytes(), candidate.read_bytes())
        self.assertEqual((self.target / policy.SOURCE_SNAPSHOT_NAME).read_bytes(), raw)
        self.assertEqual({p.relative_to(self.target).as_posix() for p in self.target.rglob("*") if p.is_file()},
                         {"config/mca.json", policy.RECEIPT_NAME, policy.SNAPSHOT_NAME, policy.SOURCE_SNAPSHOT_NAME})

    def test_default_fixture_uses_native_defaults(self):
        receipt = self.prepare_with_reviewed_archive()
        self.assertEqual(receipt["source_config"], {"kind": "native-defaults", "sha256": None})
        self.assertEqual(json.loads((self.target / "config/mca.json").read_bytes()),
                         {"version": 2, **{key: False for key in policy.POLICY_KEYS}})
        self.assertEqual(receipt["prepared_config_path"], policy.SNAPSHOT_NAME)
        self.assertIsNone(receipt["source_config_path"])
        self.assertFalse((self.target / policy.SOURCE_SNAPSHOT_NAME).exists())

    def test_existing_directory_is_never_reused_even_when_empty(self):
        self.target.mkdir()
        with self.assertRaises(ValueError):
            self.prepare_with_reviewed_archive()
        self.assertEqual(list(self.target.iterdir()), [])

    def test_prior_failed_world_and_receipt_remain_unchanged(self):
        self.target.mkdir()
        old = self.target / "gametest-results.xml"
        old.write_text("<failure>original outcome</failure>")
        with self.assertRaises(ValueError):
            self.prepare_with_reviewed_archive()
        self.assertEqual(old.read_text(), "<failure>original outcome</failure>")
        self.assertEqual(list(self.target.iterdir()), [old])

    def test_symlink_destination_or_parent_is_rejected(self):
        destination = self.root / "unrelated"
        destination.mkdir()
        self.target.symlink_to(destination, target_is_directory=True)
        with self.assertRaises(ValueError):
            self.prepare_with_reviewed_archive()
        self.target.unlink()
        parent_link = self.root / "parent-link"
        parent_link.symlink_to(destination, target_is_directory=True)
        self.target = parent_link / "new-trial"
        with self.assertRaises(ValueError):
            self.prepare_with_reviewed_archive()
        self.assertEqual(list(destination.iterdir()), [])

    def test_invalid_policy_or_source_never_creates_destination(self):
        for invalid in ({"policy": "off"}, {"source_commit": "main"}, {"source_commit": "A" * 40}):
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                self.prepare_with_reviewed_archive(**invalid)
            self.assertFalse(self.target.exists())

    def test_invalid_native_config_never_creates_destination(self):
        source = self.root / "mca.json"
        source.write_text('{"version":1,"launchIntoDestiny":true,"overwriteOriginalVillagers":true}')
        with self.assertRaises(ValueError):
            self.prepare_with_reviewed_archive(source_config=source)
        self.assertFalse(self.target.exists())

    def test_wrong_archive_cannot_prepare_policy(self):
        self.args["mca_jar"].write_bytes(b"not the reviewed archive")
        with self.assertRaises(ValueError):
            policy.prepare(self.target, **self.args)
        self.assertFalse(self.target.exists())

    def test_unreviewed_dependency_pin_is_rejected(self):
        changed = {"dependencies": [{**policy.MCA_IDENTITY, "fileID": 9999999}]}
        with patch.object(policy, "_read_bounded", return_value=json.dumps(changed).encode()), self.assertRaises(ValueError):
            policy.verify_mca_archive(self.args["mca_jar"])


if __name__ == "__main__":
    unittest.main()
