import io
import json
from pathlib import Path
import re
import shutil
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest import mock

TOOLS = Path(__file__).resolve().parents[1] / "tools"
sys.path.insert(0, str(TOOLS))
import story_native


class StoryNativeEvidenceTests(unittest.TestCase):
    def copy_selection(self, folder):
        root = Path(folder)
        source = story_native.ROOT / "addon/src/gameTest/java/com/huntersandgates/test"
        target = root / "addon/src/gameTest/java/com/huntersandgates/test"
        target.mkdir(parents=True)
        for path in [*source.glob("Story*GameTests.java"), source / "CampaignQuestGameTests.java",
                     *(source / name for name in story_native.SOCIETY_SUITES)]:
            shutil.copyfile(path, target / path.name)
        shutil.copyfile(story_native.ROOT / "addon/build.gradle", root / "addon/build.gradle")
        return root, target

    def test_report_requires_every_real_case_once_without_failure_or_skip(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "actual.xml"
            good = '<testsuite><testsuite><testcase classname="huntersgates:empty" name="one"/><testcase classname="huntersgates:empty" name="two"/></testsuite></testsuite>'
            path.write_text(good)
            self.assertEqual(2, story_native.verify_report(path, ["one", "two"]))
            for bad in [good.replace('name="two"', 'name="one"'), good.replace('name="two"', 'name="unexpected"'),
                        good.replace('name="two"/>', 'name="two"><skipped/></testcase>'),
                        good.replace('name="two"/>', 'name="two"><failure message="failed"/></testcase>'),
                        good.replace('name="two"/>', 'name="two"><error message="crashed"/></testcase>'),
                        good.replace('name="two"/>', 'name="two" status="notrun"/>'),
                        good.replace('classname="huntersgates:empty"', 'classname="invented"'), '<testsuite/>']:
                path.write_text(bad)
                with self.assertRaises(ValueError):
                    story_native.verify_report(path, ["one", "two"])

    def test_selection_is_current_bounded_and_uses_actual_annotated_sources(self):
        methods, expression, sources = story_native.methods()
        self.assertGreaterEqual(len(methods), 29)
        self.assertLessEqual(len(expression), 4096)
        self.assertEqual(len(methods), len(set(methods)))
        self.assertIn("nativebossdeathsearntempleentryandoriginalsystemchoicepreservessans", methods)
        self.assertIn("persistedexistingfirstawakeningcontextreachesstoryadapter", methods)
        self.assertTrue(all(len(value) == 64 for value in sources.values()))
        self.assertTrue(set(story_native.SOCIETY_SUITES).issubset(Path(path).name for path in sources))
        for required in ["allfourfrozenpoliciescommitandpersistonlywithmatchinghistory",
                         "frozeneraselectionreservesexactpopulationandsurvivesnativesave",
                         "firsteraprovisionalregistrationrecoversmissedwitnesswithoutfabricatinghistory",
                         "nativeguildcreationandrepairusepersistedfoundingnames",
                         "nativeindependentbatchresumesfoundingslotswithoutextrapopulation"]:
            self.assertIn(required, methods)
        for method in methods:
            self.assertIsNotNone(re.fullmatch(expression, method))
            self.assertIsNotNone(re.fullmatch(expression, "huntersgates:" + method))
        self.assertIsNone(re.fullmatch(expression, "unexpected_native_case"))

    def test_all_three_physical_endings_are_required_in_both_profiles(self):
        required = {"guardianjourney", "seekerjourney", "vanguardjourney"}
        for absent in (False, True):
            names, expression, _ = story_native.methods(without_society=absent)
            self.assertTrue(required.issubset(names))
            self.assertGreaterEqual(len(names), story_native.STORY_MINIMUM)
            self.assertLessEqual(len(expression), 4096)
        with tempfile.TemporaryDirectory() as folder:
            root, directory = self.copy_selection(folder)
            suite = directory / "CampaignQuestGameTests.java"
            source = suite.read_text()
            source, count = re.subn(r"@GameTest\([^)]*\)(\s+public static void guardianJourney)",
                                   r"@RemovedTest\1", source, count=1)
            self.assertEqual(1, count)
            suite.write_text(source)
            for absent in (False, True):
                with self.assertRaisesRegex(ValueError, "Missing required physical campaign"):
                    story_native.methods(root, without_society=absent)

    def test_absent_provider_requires_only_actual_compiled_story_suites(self):
        full, _, all_sources = story_native.methods()
        absent, expression, sources = story_native.methods(without_society=True)
        directory = story_native.ROOT / "addon/src/gameTest/java/com/huntersandgates/test"
        expected = []
        for path in [*directory.glob("Story*GameTests.java"), directory / "CampaignQuestGameTests.java"]:
            expected.extend(name.lower() for name in story_native.METHOD.findall(path.read_text()))
        self.assertEqual(sorted(expected), absent)
        self.assertGreaterEqual(len(absent), story_native.STORY_MINIMUM)
        self.assertGreaterEqual(len(full) - len(absent), sum(story_native.SOCIETY_SUITES.values()))
        self.assertEqual(set(all_sources) - set(sources), {
            "addon/src/gameTest/java/com/huntersandgates/test/" + name for name in story_native.SOCIETY_SUITES})
        self.assertLessEqual(len(expression), 4096)
        self.assertIsNone(re.fullmatch(expression, "firstawakeningnativebatchcancrosstheoldindependentlimit"))

    def test_missing_gradle_provider_exclusion_cannot_silently_shrink_the_expected_suite(self):
        with tempfile.TemporaryDirectory() as folder:
            root, _ = self.copy_selection(folder)
            build = root / "addon/build.gradle"
            source = build.read_text()
            source = re.sub(r"(?m)^\s*java\.exclude ['\"]\*\*/NativeEraFoundingPolicyGameTests\.java['\"]\s*$", "", source)
            build.write_text(source)
            with self.assertRaisesRegex(ValueError, "NativeEraFoundingPolicyGameTests"):
                story_native.methods(root, without_society=True)

    def test_unrecognized_gradle_filter_is_rejected_instead_of_guessing_compiled_sources(self):
        with tempfile.TemporaryDirectory() as folder:
            root, _ = self.copy_selection(folder)
            build = root / "addon/build.gradle"
            build.write_text(build.read_text().replace("if (withoutSociety) {", "if (withoutSociety) {\njava.exclude dynamicRule"))
            with self.assertRaisesRegex(ValueError, "Unsupported Gradle"):
                story_native.methods(root, without_society=True)

    def test_deleted_or_unannotated_required_era_suite_cannot_pass_on_story_count(self):
        with tempfile.TemporaryDirectory() as folder:
            root, directory = self.copy_selection(folder)
            suite = directory / "NativeEraFoundingPolicyGameTests.java"
            original = suite.read_text()
            suite.unlink()
            with self.assertRaises(OSError):
                story_native.methods(root)
            suite.write_text(original.replace("@GameTest(", "@RemovedTest(", 1))
            with self.assertRaisesRegex(ValueError, "Missing required era/founding"):
                story_native.methods(root)

    def test_comments_do_not_add_cases_and_duplicate_native_names_are_rejected(self):
        with tempfile.TemporaryDirectory() as folder:
            root, directory = self.copy_selection(folder)
            baseline = story_native.methods(root)
            suite = directory / "NativeEraFoundingPolicyGameTests.java"
            original = suite.read_text()
            suite.write_text(original + '\n/* @GameTest(template="empty") public static void fakePassed(GameTestHelper h) {} */\n')
            after_comment = story_native.methods(root)
            self.assertEqual(baseline[:2], after_comment[:2])
            self.assertNotEqual(baseline[2], after_comment[2])
            name = story_native.METHOD.search(original).group(1)
            suite.write_text(original.replace(name, "nativeIndependentBatchResumesFoundingSlotsWithoutExtraPopulation", 1))
            with self.assertRaisesRegex(ValueError, "duplicate"):
                story_native.methods(root)

    def test_selector_limit_is_not_relaxed_when_more_annotated_tests_are_added(self):
        with tempfile.TemporaryDirectory() as folder:
            root, directory = self.copy_selection(folder)
            (directory / "StoryOversizedGameTests.java").write_text(
                '@GameTest(template="empty") public static void ' + "long" * 1100 + '(GameTestHelper helper) {}')
            with self.assertRaisesRegex(ValueError, "diagnostic bound"):
                story_native.methods(root)

    def test_absent_profile_command_and_xml_evidence_use_the_same_exact_selection(self):
        with tempfile.TemporaryDirectory() as folder:
            root, _ = self.copy_selection(folder)
            names, expression, identities = story_native.methods(root, without_society=True)
            world = root / "addon/build/gametest-without-society"
            world.mkdir(parents=True)
            (world / "gametest-results.xml").write_text('<testsuite>' + ''.join(
                '<testcase classname="huntersgates:empty" name="huntersgates:' + name + '"/>' for name in names) + '</testsuite>')
            with mock.patch.object(story_native, "ROOT", root), \
                    mock.patch.object(story_native.subprocess, "run", return_value=SimpleNamespace(returncode=0)) as run, \
                    mock.patch("sys.stdout", new_callable=io.StringIO):
                self.assertEqual(0, story_native.main(["--without-society"]))
            command = run.call_args.args[0]
            self.assertIn("-PwithoutSociety=true", command)
            self.assertIn("-PgameTestFilter=" + expression, command)
            result = json.loads((root / "addon/build/story-native-evidence/without-society/result.json").read_text())
            self.assertEqual(names, result["expected"])
            self.assertEqual(identities, result["test_sources_sha256"])
            self.assertEqual(len(names), result["passed"])
            self.assertEqual("passed", result["status"])
            # An XML from the full-provider run is stale evidence for this profile.
            xml = world / "gametest-results.xml"
            xml.write_text(xml.read_text().replace('</testsuite>',
                '<testcase classname="huntersgates:empty" name="firstawakeningnativebatchcancrosstheoldindependentlimit"/></testsuite>'))
            with mock.patch.object(story_native, "ROOT", root), \
                    mock.patch.object(story_native.subprocess, "run") as run, \
                    mock.patch("sys.stdout", new_callable=io.StringIO):
                self.assertEqual(1, story_native.main(["--without-society", "--verify-only"]))
                run.assert_not_called()

    def test_filter_only_selects_absent_profile_without_launching_gradle(self):
        with mock.patch.object(story_native.subprocess, "run") as run, \
                mock.patch("sys.stdout", new_callable=io.StringIO) as output:
            self.assertEqual(0, story_native.main(["--without-society", "--filter-only"]))
            run.assert_not_called()
        self.assertEqual(story_native.methods(without_society=True)[1], output.getvalue().strip())


if __name__ == "__main__":
    unittest.main()
