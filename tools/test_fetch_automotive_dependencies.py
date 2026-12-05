import json
from pathlib import Path
import shutil
import tempfile
import unittest

import packlib
from fetch_automotive_dependencies import ROOT, pinned_dependencies


class AutomotiveDependencyPinsTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.directory = self.root / 'profiles/global-automotive'
        shutil.copytree(ROOT / 'profiles/global-automotive', self.directory)

    def change(self, file, mutation):
        path = self.directory / file
        value = json.loads(path.read_text())
        mutation(value)
        path.write_text(json.dumps(value))

    def test_exact_cohorts_preserve_shared_identity_and_keep_engine_alone(self):
        engine = pinned_dependencies(self.root, 'engine')
        core = pinned_dependencies(self.root, 'core')
        all_packs = pinned_dependencies(self.root, 'all')
        self.assertEqual([r['id'] for r in engine], ['mts'])
        self.assertEqual(len(core), 9)
        self.assertEqual(len(all_packs), 11)
        self.assertEqual([r for r in all_packs if r['id'] not in {'hyper', 'rage'}], core)
        self.assertEqual(core[0], engine[0])

    def test_retargeted_publisher_identity_is_rejected(self):
        self.change('catalog.json', lambda v: v['packs'][0].update(fileID=7926607))
        with self.assertRaisesRegex(packlib.PackError, 'catalog and smoke pin disagree'):
            pinned_dependencies(self.root, 'engine')

    def test_core_and_all_byte_disagreement_is_rejected(self):
        self.change('core-smoke-pins.json', lambda v: v['packs'][1].update(sha256='0' * 64))
        with self.assertRaisesRegex(packlib.PackError, 'Core and all smoke pins disagree'):
            pinned_dependencies(self.root, 'all')

    def test_duplicate_or_missing_pins_do_not_silently_reduce_runtime(self):
        self.change('all-smoke-pins.json', lambda v: v['packs'].append(v['packs'][0].copy()))
        with self.assertRaisesRegex(packlib.PackError, 'Missing or duplicate'):
            pinned_dependencies(self.root, 'all')

    def test_wrong_platform_is_rejected(self):
        self.change('core-smoke-pins.json', lambda v: v.update(neoforge='21.1.260'))
        with self.assertRaisesRegex(packlib.PackError, 'Unsupported automotive'):
            pinned_dependencies(self.root, 'core')


if __name__ == '__main__':
    unittest.main()
