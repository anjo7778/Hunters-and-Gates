import copy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
from uuid import uuid4

from tools import verify_monarch_void_pursuit as verifier


class VoidPursuitVerifierTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.repo = Path(self.temp.name)
        self.world = self.repo / "addon/build" / verifier.WORLD
        self.world.mkdir(parents=True)
        self.row = {"schema": 1, "scope": verifier.SCOPE, "status": "pass", "test": verifier.TEST,
                    "identity": "void", "holder": "NATIVE_HUNTER:" + str(uuid4()),
                    "old_intent": "CHASE", "new_intent": "ENGAGE", "old_deadline": 120,
                    "offered_at": 1000, "new_deadline": 190, **verifier.FLAGS,
                    **{name: str(uuid4()) for name in verifier.IDS}}
        self.xml = (f'<testsuites><testsuite failures="0" errors="0" skipped="0">'
                    f'<testcase name="{verifier.TEST}" classname="huntersgates:empty"/>'
                    '</testsuite></testsuites>')
        (self.world / "fresh-world.marker").write_text(self.row["fresh_world_run"] + "\n")
        sources, classes = {}, {}
        for name in verifier.REQUIRED_CLASSES:
            outer = name.split("$", 1)[0]
            source_set = "gameTest" if name.startswith("test/") else "main"
            sources[f"addon/src/{source_set}/java/{verifier.PREFIX}{outer}.java"] = "synthetic source"
            classes[f"addon/build/classes/java/{source_set}/{verifier.PREFIX}{name}.class"] = "synthetic class"
        sources["addon/build.gradle"] = "synthetic build"
        sources["addon/src/main/resources/huntersgates.society.mixins.json"] = "synthetic config"
        self.manifest = {"schema": 1, "fresh_world_run": self.row["fresh_world_run"]}
        for kind, files in (("source_files", sources), ("compiled_files", classes)):
            self.manifest[kind] = {}
            for name, content in files.items():
                path = self.repo / name
                path.parent.mkdir(parents=True, exist_ok=True)
                data = content.encode()
                path.write_bytes(data)
                self.manifest[kind][name] = hashlib.sha256(data).hexdigest()
        self.write()

    def write(self):
        (self.world / "gametest-results.xml").write_text(self.xml)
        (self.world / verifier.EVIDENCE).write_text(json.dumps(self.row))
        (self.world / verifier.MANIFEST).write_text(json.dumps(self.manifest))

    def verify(self):
        verifier.verify(self.world, self.repo)

    def test_valid_synthetic_evidence(self):
        self.verify()

    def test_scope_and_identity_rejections(self):
        original = copy.deepcopy(self.row)
        for key, value in [("scope", "full_authority"), ("complete_earned", True),
                           ("supplied_partial_and_first_two_complete_objectives", False),
                           ("native_intent_stale_after_offer", False), ("offer_preserved_position_payment_and_journal", False),
                           ("selected_target", self.row["old_target"]), ("identity", "plague"),
                           ("holder", "PLAYER:" + str(uuid4())), ("old_intent", "RETREAT"),
                           ("new_intent", "COVER"), ("fresh_world_run", str(uuid4())),
                           ("offered_at", True), ("new_deadline", -1), ("schema", True),
                           ("instance", "00000000-0000-0000-0000-000000000000")]:
            with self.subTest(key=key, value=value):
                self.row = copy.deepcopy(original)
                self.row[key] = value
                self.write()
                with self.assertRaises(ValueError):
                    self.verify()
        self.row = original
        self.row["earned_paid_evasion"] = True
        self.write()
        with self.assertRaises(ValueError):
            self.verify()

    def test_report_rejections(self):
        original = self.xml
        for changed in [original.replace('/>', '><skipped/></testcase>'),
                        original.replace('failures="0"', 'failures="1"'),
                        original.replace(verifier.TEST, "wrong_case"),
                        original.replace('/>', ' status="notrun"/>'),
                        original.replace('/>', '/><testcase name="extra"/>'),
                        '<!DOCTYPE testsuites>' + original]:
            with self.subTest(xml=changed):
                self.xml = changed
                self.write()
                with self.assertRaises(ValueError):
                    self.verify()

    def test_manifest_rejections(self):
        original = copy.deepcopy(self.manifest)
        for kind, key, value in [("source_files", "../outside", "0" * 64),
                                 ("compiled_files", next(iter(original["compiled_files"])), "0" * 64),
                                 ("source_files", next(iter(original["source_files"])), "0" * 64)]:
            with self.subTest(kind=kind, key=key):
                self.manifest = copy.deepcopy(original)
                self.manifest[kind][key] = value
                self.write()
                with self.assertRaises(ValueError):
                    self.verify()
        self.manifest = copy.deepcopy(original)
        del self.manifest["compiled_files"][next(iter(original["compiled_files"]))]
        self.write()
        with self.assertRaises(ValueError):
            self.verify()
        self.manifest = original
        self.manifest["fresh_world_run"] = str(uuid4())
        self.write()
        with self.assertRaises(ValueError):
            self.verify()

    def test_empty_source_inventory_entry_allowed(self):
        name = "addon/src/main/resources/empty.txt"
        (self.repo / name).write_bytes(b"")
        self.manifest["source_files"][name] = hashlib.sha256(b"").hexdigest()
        self.write()
        self.verify()

    def test_missing_required_source_rejected(self):
        sources = self.manifest["source_files"]
        name = "addon/src/main/resources/huntersgates.society.mixins.json"
        digest = sources.pop(name)
        self.write()
        with self.assertRaises(ValueError):
            self.verify()
    def test_symlink_rejected(self):
        name = "addon/src/main/resources/huntersgates.society.mixins.json"
        path = self.repo / name
        replacement = self.repo / "replacement.json"
        path.rename(replacement)
        try:
            path.symlink_to(replacement)
        except OSError as error:
            if getattr(error,"winerror",None)==1314:
                self.skipTest("Windows has no symbolic-link privilege; the actual symlink rejection must run on the Linux verifier job")
            raise
        self.write()
        with self.assertRaises(ValueError):
            self.verify()

    def test_duplicate_json_key(self):
        path = self.world / verifier.EVIDENCE
        path.write_text(json.dumps(self.row)[:-1] + ', "status":"pass"}')
        with self.assertRaises(ValueError):
            self.verify()


if __name__ == "__main__":
    unittest.main()
