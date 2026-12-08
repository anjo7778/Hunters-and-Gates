"""Standard-library runner contract tests; no Minecraft runtime needed."""
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

import run_city_recovery_batched as runner


class RecoveryBatchTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()
        (self.root / 'addon').mkdir()
        self.world = self.root / 'addon/build/gametest-world'
        self.evidence = self.root / 'evidence'
        self.archive = self.root / 'archive'

    def manifests(self):
        primary = [runner.FULL_PROFILE] + [f'case{i}' for i in range(27)]
        diagnostic = primary[1:4] + ['settlementcase']
        for (path, _), cases in zip(runner.LEGACY, (primary, diagnostic)):
            target = self.root / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text('        case:\n' + ''.join(f'          - {case}\n' for case in cases))
        return primary + ['settlementcase', runner.METADATA_CASE, runner.WORKSHOP_METADATA_CASE,
                          runner.SEED_DELIVERY_CASE, runner.SEED_RETURN_CASE,
                          runner.COMBINED_TIMBER_CASE, runner.LOCAL_AXE_CASE, runner.MUNICIPAL_FREIGHT_CASE,
                          runner.PUBLIC_FREIGHT_CASE, runner.PUBLIC_FREIGHT_RETURN_CASE, runner.REGIONAL_FREIGHT_CASE, runner.REGIONAL_CRAFT_CASE,
                          runner.REGIONAL_FURNACE_CASE, runner.REGIONAL_LECTERN_CASE, runner.REGIONAL_STONE_CASE, runner.REGIONAL_FORESTRY_CASE, runner.REGIONAL_PICKAXE_CASE, runner.REGIONAL_SMELTING_CASE, runner.REGIONAL_ORE_CASE, runner.REGIONAL_BOOK_CASE, runner.REGIONAL_CANE_CASE, runner.REGIONAL_LEATHER_CASE, runner.REGIONAL_LEATHER_PRIORITY_CASE]

    def fake(self, xml, exit_code=0, sleep=0):
        program = ('from pathlib import Path\nimport time\n'
                   'p=Path("build/gametest-world"); p.mkdir(parents=True)\n'
                   f'(p/"gametest-results.xml").write_text({xml!r})\n'
                   '(p/"logs").mkdir(); (p/"logs/latest.log").write_text("native evidence")\n'
                   f'time.sleep({sleep}); raise SystemExit({exit_code})\n')
        return [sys.executable, '-c', program]

    def execute(self, case, xml, exit_code=0, sleep=0):
        return runner.run_case(self.root, case, self.evidence / case, self.archive / case,
                               'a' * 40, self.fake(xml, exit_code, sleep))

    def test_all_required_cases_partition_without_duplicates(self):
        expected = self.manifests()
        plan = runner.shards(runner.required_cases(self.root))
        self.assertEqual(len(plan), 13)
        self.assertEqual(sum(map(len, plan)), 51)
        self.assertEqual([case for group in plan for case in group], expected)
        self.assertTrue(all(len(group) <= 4 for group in plan))

    def test_malformed_or_duplicate_manifest_fails_closed(self):
        self.manifests()
        path = self.root / runner.LEGACY[0][0]
        path.write_text(path.read_text().replace('          - case1\n', '          - case0\n'))
        with self.assertRaises(ValueError):
            runner.required_cases(self.root)

    def test_runtime_profiles_and_exact_filter_preserved(self):
        full = runner.native_command(runner.FULL_PROFILE)
        self.assertEqual(full, ['./gradlew', '--no-daemon', '-PfullPackRuntime=true',
                                f'-PgameTestFilter={runner.FULL_PROFILE}$', ':runGameTestServer'])
        city = runner.native_command(runner.METADATA_CASE)
        for value in ('-PcityRuntime=true', '-PtransportRuntime=true', '-PwithoutSociety=false',
                      '-PcityProviderPreview=false', ':verifyGameTestRuntimeIsolation',
                      f'-PgameTestFilter={runner.METADATA_CASE}$'):
            self.assertIn(value, city)
        self.assertEqual(city[-1], ':runGameTestServer')
        with self.assertRaises(ValueError):
            runner.native_command('.*')

    def test_fresh_exact_world_per_case_and_evidence(self):
        first = self.execute('alpha', '<testsuite><testcase name="huntersgates:alpha"/></testsuite>')
        second = self.execute('beta', '<testsuite><testcase name="beta"/></testsuite>')
        self.assertTrue(first['passed'] and second['passed'])
        self.assertFalse(self.world.exists())
        for case in ('alpha', 'beta'):
            self.assertTrue((self.archive / case / 'gametest-results.xml').is_file())
            self.assertTrue((self.evidence / case / 'native.log').is_file())
            self.assertTrue((self.evidence / case / 'logs/latest.log').is_file())
            self.assertEqual(json.loads((self.evidence / case / 'result.json').read_text())['source'], 'a' * 40)

    def test_existing_world_never_moved_or_overwritten(self):
        self.world.mkdir(parents=True)
        sentinel = self.world / 'existing-save'
        sentinel.write_text('preserve me')
        with self.assertRaises(RuntimeError):
            self.execute('alpha', '<testsuite><testcase name="alpha"/></testsuite>')
        self.assertEqual(sentinel.read_text(), 'preserve me')
        self.assertFalse(self.archive.exists())

    def test_bad_xml_or_nonzero_exit_cannot_pass(self):
        samples = {
            'wrong': ('<testsuite><testcase name="other"/></testsuite>', 0),
            'double': ('<testsuite><testcase name="double"/><testcase name="double"/></testsuite>', 0),
            'skipped': ('<testsuite><testcase name="skipped"><skipped/></testcase></testsuite>', 0),
            'failure': ('<testsuite><testcase name="failure"><failure/></testcase></testsuite>', 0),
            'malformed': ('<testsuite>', 0),
            'nonzero': ('<testsuite><testcase name="nonzero"/></testsuite>', 1),
        }
        for case, (xml, code) in samples.items():
            with self.subTest(case=case):
                self.assertFalse(self.execute(case, xml, code)['passed'])
                self.assertTrue((self.evidence / case / 'result.json').is_file())

    def test_timeout_even_with_passing_xml_is_failure(self):
        with patch.object(runner, 'CASE_TIMEOUT_SECONDS', 0.5):
            result = self.execute('slow', '<testsuite><testcase name="slow"/></testsuite>', sleep=10)
        self.assertTrue(result['timed_out'])
        self.assertFalse(result['passed'])


if __name__ == '__main__':
    unittest.main()
