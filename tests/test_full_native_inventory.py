"""Synthetic completeness controls. These are not native gameplay evidence."""
from copy import deepcopy
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_full_native_inventory as gate

SOURCE = "a" * 40
TREE = "b" * 40
WORKFLOW = "123:1:present"
NAMES = ["duplicate", "duplicate", "ordinary"]


def xml(names=NAMES, outcome=None):
    root = ET.Element("testsuite")
    for index, name in enumerate(names):
        case = ET.SubElement(root, "testcase", name=name)
        if index == 0 and outcome:
            ET.SubElement(case, outcome, message="Synthetic failure/control")
    return ET.tostring(root)


def evidence():
    request = dict(schema=1, run=str(uuid.uuid4()), source=SOURCE, profile="present",
                   runtime_profile=gate.PROFILES["present"], workflow_run=WORKFLOW)
    owner = dict(source=SOURCE, tree=TREE, tracked_clean=True, untracked_clean=True)
    receipt = dict(**request, source_before=owner, source_after=deepcopy(owner), errors=[],
                   fresh_directory_verified=True, fresh_native_world_verified=True,
                   status="finished_pending_verification", xml_sha256=gate.sha(xml()), xml_mtime_ns=35,
                   finished_ns=50,
                   preparation=dict(pid=1, started_ns=10, finished_ns=20, exit_code=0, timed_out=False,
                                    java_tool_options=""),
                   native=dict(pid=2, started_ns=30, finished_ns=40, exit_code=0, timed_out=False,
                               java_tool_options=gate.JAVA_OPTIONS["present"]))
    manifest = dict(**request, tree=TREE, inventory=dict(expected_names=NAMES),
                    launch=dict(java_tool_options=gate.JAVA_OPTIONS["present"]))
    return request, receipt, manifest


def synthetic_holder():
    """Tiny annotation-bearing classfile, read only by the Python parser."""
    cp = []
    def utf(value):
        raw = value.encode(); cp.append(b"\x01" + struct.pack(">H", len(raw)) + raw); return len(cp)
    def integer(value):
        cp.append(b"\x03" + struct.pack(">i", value)); return len(cp)
    def klass(value):
        name = utf(value); cp.append(b"\x07" + struct.pack(">H", name)); return len(cp)
    def annotation(kind, fields):
        result = struct.pack(">HH", utf(kind), len(fields))
        for key, value in fields.items():
            tag = "Z" if type(value) is bool else "s"
            index = integer(int(value)) if type(value) is bool else utf(value)
            result += struct.pack(">HcH", utf(key), tag.encode(), index)
        return result
    def attrs(rows):
        raw = struct.pack(">H", len(rows)) + b"".join(annotation(kind, values) for kind, values in rows)
        return struct.pack(">HHI", 1, utf("RuntimeVisibleAnnotations"), len(raw)) + raw
    owner = klass("fixture/Holder"); parent = klass("java/lang/Object")
    method = struct.pack(">HHH", 9, utf("Alpha"), utf("()V")) + attrs([
        (gate.TEST, {"required": False, "manualOnly": True}), (gate.PREFIX, {"value": True})])
    class_attrs = attrs([(gate.HOLDER, {"value": "huntersgates"}), (gate.PREFIX, {"value": False})])
    return (struct.pack(">IHHH", 0xCAFEBABE, 0, 65, len(cp) + 1) + b"".join(cp)
            + struct.pack(">HHHHHH", 0x21, owner, parent, 0, 0, 1) + method + class_attrs)


class FullNativeInventoryTest(unittest.TestCase):
    def qualify(self, records=None, raw=None):
        return gate.qualify(*(records or evidence()), raw or xml(), SOURCE, "present", WORKFLOW)

    def test_complete_counter_with_duplicate_names_passes(self):
        result = self.qualify()
        self.assertTrue(result["passed"])
        self.assertEqual(3, result["actual_count"])
        self.assertEqual(2, result["actual_unique_names"])

    def test_missing_extra_or_substituted_duplicate_fails(self):
        for names in (["duplicate", "ordinary"], NAMES + ["duplicate"], ["duplicate", "ordinary", "foreign"]):
            with self.subTest(names=names):
                result = gate.xml_result(xml(names), NAMES)
                self.assertFalse(result["passed"])
                self.assertFalse(result["complete"])
                self.assertTrue(result["missing"] or result["extra"])

    def test_failure_error_and_skip_are_all_failures(self):
        for tag in ("failure", "error", "skipped"):
            with self.subTest(tag=tag):
                result = gate.xml_result(xml(outcome=tag), NAMES)
                self.assertTrue(result["complete"])
                self.assertFalse(result["passed"])

    def test_aggregate_claim_cannot_hide_or_invent_failure(self):
        root = ET.fromstring(xml()); root.set("failures", "1")
        with self.assertRaisesRegex(ValueError, "aggregate"):
            gate.xml_result(ET.tostring(root), NAMES)

    def test_nonzero_or_timed_out_process_never_passes_even_with_complete_xml(self):
        for stage in ("preparation", "native"):
            for field, value in (("exit_code", 137), ("exit_code", -9), ("timed_out", True)):
                records = evidence(); records[1][stage][field] = value
                with self.subTest(stage=stage, field=field, value=value):
                    result = self.qualify(records)
                    self.assertTrue(result["complete"])
                    self.assertFalse(result["passed"])

    def test_missing_original_exit_is_incomplete(self):
        records = evidence(); records[1]["native"]["exit_code"] = None
        with self.assertRaisesRegex(ValueError, "original exit"):
            self.qualify(records)

    def test_missing_changed_or_wrong_profile_resource_policy_is_rejected(self):
        for options in (None, "", gate.JAVA_OPTIONS["absent"],
                        gate.JAVA_OPTIONS["present"].replace("-XX:+ExitOnOutOfMemoryError", ""),
                        gate.JAVA_OPTIONS["present"].replace("-Xmx4096m", "-Xmx8192m")):
            records = evidence()
            # Agreement between the receipt and manifest is not sufficient:
            # both must match the selected profile's explicit execution policy.
            records[1]["native"]["java_tool_options"] = options
            records[2]["launch"]["java_tool_options"] = options
            with self.subTest(options=options), self.assertRaisesRegex(ValueError, "resource policy"):
                self.qualify(records)
        records = evidence()
        records[1]["preparation"]["java_tool_options"] = gate.JAVA_OPTIONS["present"]
        with self.assertRaisesRegex(ValueError, "resource policy"):
            self.qualify(records)

    def test_wrong_source_profile_workflow_or_run_is_rejected(self):
        for index in range(3):
            for field, value in (("source", "c" * 40), ("profile", "absent"), ("workflow_run", "123:2:present"),
                                 ("runtime_profile", gate.PROFILES["absent"]), ("run", str(uuid.uuid4()))):
                records = evidence(); records[index][field] = value
                with self.subTest(index=index, field=field), self.assertRaises(ValueError):
                    self.qualify(records)

    def test_changed_tree_source_or_tracked_files_is_rejected(self):
        for side in ("source_before", "source_after"):
            for field, value in (("source", "c" * 40), ("tree", "d" * 40), ("tracked_clean", False), ("untracked_clean", False)):
                records = evidence(); records[1][side][field] = value
                with self.subTest(side=side, field=field), self.assertRaisesRegex(ValueError, "Source/tree"):
                    self.qualify(records)

    def test_cached_world_report_or_overlapping_preparation_is_rejected(self):
        for field, value in (("fresh_directory_verified", False), ("fresh_native_world_verified", False),
                             ("status", "incomplete"), ("xml_mtime_ns", 25), ("xml_mtime_ns", 45)):
            records = evidence(); records[1][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                self.qualify(records)
        records = evidence(); records[1]["preparation"]["finished_ns"] = 31
        with self.assertRaisesRegex(ValueError, "overlapped"):
            self.qualify(records)

    def test_changed_final_report_is_rejected(self):
        with self.assertRaisesRegex(ValueError, "original process report"):
            self.qualify(raw=xml(outcome="failure"))

    def test_source_prefix_override_and_required_manual_attributes(self):
        with tempfile.TemporaryDirectory() as temporary:
            repo = Path(temporary); path = repo / "Holder.java"
            path.write_text('''package fixture;
                @GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
                public class Holder {
                  @PrefixGameTestTemplate(true) @GameTest(required=false,manualOnly=true)
                  public static void Alpha() {}
                  @GameTest public static void Beta() {}
                }''')
            row = gate.source_holder(path, repo)
            self.assertEqual([dict(method="Alpha", test_name="holder.alpha", required=False, manual_only=True),
                              dict(method="Beta", test_name="beta", required=True, manual_only=False)], row["methods"])

    def test_class_annotations_match_source_and_detect_wrong_source(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary); path = root / "Holder.class"; path.write_bytes(synthetic_holder())
            source = dict(prefix=False, generators=[], methods=[dict(method="Alpha", test_name="holder.alpha",
                                                                    required=False, manual_only=True)])
            actual = gate.compiled_inventory(root, {"fixture.Holder": source})
            self.assertTrue(actual["source_compiled_annotations_match"])
            source["methods"][0]["manual_only"] = False
            with self.assertRaisesRegex(ValueError, "annotation mismatch"):
                gate.compiled_inventory(root, {"fixture.Holder": source})

    def test_truncated_class_or_unknown_generator_fails_closed(self):
        with self.assertRaises(ValueError): gate.ClassFile(synthetic_holder()[:-1]).parse()
        with self.assertRaisesRegex(ValueError, "Unknown or missing generator"):
            gate.generated_inventory(Path("."), {"unknown": dict(class_name="fixture.NewGenerator", generators=["newCases"])}, "present")

    def test_baseline_economy_exclusion_changes_fail_closed(self):
        repo = Path(__file__).resolve().parents[1]
        original = (repo / "addon/build.gradle").read_text(encoding="utf-8")
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary); (root / "addon").mkdir()
            for replacement in ("**/Food*GameTests.java", "**/NativeTransport*GameTests.java"):
                changed = original.replace("'**/Food*GameTests.java', '**/Credits*GameTests.java'",
                                           "'" + replacement + "'", 1)
                self.assertNotEqual(original, changed)
                (root / "addon/build.gradle").write_text(changed, encoding="utf-8")
                with self.assertRaisesRegex(ValueError, "Changed baseline economy exclusions"):
                    gate.profile_exclusions(root, "present")

    def test_baseline_runtime_accepts_foreign_registry_economy_pins_without_loading_them(self):
        native = dict(projectID=1, filename="native.jar", size=2, sha256="a" * 64)
        society = dict(projectID=1686831, filename="society.jar", size=3, sha256="b" * 64)
        foreign = dict(modrinthProjectID="food-project", runtimeGroup="food", filename="food.jar")
        optional_same_id = dict(native, runtimeGroup="currency", sha256="c" * 64)
        lock = dict(mods=[native, society], external_runtime=[foreign, optional_same_id])
        self.assertEqual({1: native, 1686831: society}, gate.baseline_runtime_pins(lock, dict(mods=[]), "present"))
        self.assertEqual({1: native}, gate.baseline_runtime_pins(lock, dict(mods=[]), "absent"))

    def test_baseline_runtime_rejects_unknown_groups_and_idless_native_pins(self):
        for mod, message in ((dict(runtimeGroup="unreviewed"), "Unreviewed runtime dependency group"),
                             (dict(runtimeGroup="cities", filename="unidentified.jar"), "Missing baseline native project identity")):
            with self.subTest(mod=mod), self.assertRaisesRegex(ValueError, message):
                gate.baseline_runtime_pins(dict(mods=[], external_runtime=[mod]), dict(mods=[]), "present")

    def test_baseline_runtime_deduplicates_only_the_same_exact_artifact(self):
        native = dict(projectID=1, filename="native.jar", size=2, sha256="a" * 64)
        lock = dict(mods=[native], external_runtime=[])
        self.assertEqual({1: native}, gate.baseline_runtime_pins(lock, dict(mods=[deepcopy(native)]), "present"))
        for field, value in (("filename", "other.jar"), ("size", 3), ("sha256", "b" * 64), ("runtimeGroup", "transport")):
            changed = dict(native, **{field: value})
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Conflicting duplicate baseline runtime pin"):
                gate.baseline_runtime_pins(lock, dict(mods=[changed]), "present")

    def test_actual_baseline_runtime_pins_keep_society_as_the_only_profile_difference(self):
        repo = Path(__file__).resolve().parents[1]
        lock = json.loads((repo / "pack.lock.json").read_text(encoding="utf-8"))
        extra = json.loads((repo / "addon/dependencies.lock.json").read_text(encoding="utf-8"))
        present = gate.baseline_runtime_pins(lock, extra, "present")
        absent = gate.baseline_runtime_pins(lock, extra, "absent")
        self.assertEqual({1686831}, present.keys() - absent.keys())
        self.assertEqual({p: m for p, m in present.items() if p != 1686831}, absent)
        self.assertIn(1679201, present)
        self.assertTrue(all(m.get("runtimeGroup") in (None, "cities", "transport") for m in present.values()))

    def test_current_source_generators_and_exclusions_are_reviewed(self):
        repo = Path(__file__).resolve().parents[1]
        rows = {row["class_name"]: row for root in gate.SOURCE_ROOTS for path in (repo / root).rglob("*.java")
                if (row := gate.source_holder(path, repo)) is not None}
        for profile in gate.PROFILES:
            patterns = gate.profile_exclusions(repo, profile)
            selected = {name: row for name, row in rows.items()
                        if not any(gate.fnmatch.fnmatch(row["source"], pattern) for pattern in patterns)}
            generated = gate.generated_inventory(repo, selected, profile)
            self.assertTrue(generated["enabled_family_ids"])
            self.assertTrue(generated["names"])
            self.assertEqual(profile == "present", any("family_npc_" in name for name in generated["names"]))


if __name__ == "__main__":
    unittest.main()
