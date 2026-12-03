"""Inactive combined release template; never create or activate a release."""
from copy import deepcopy
from pathlib import Path
import shutil
import tempfile
import unittest

from test_pack import p
import fetch_addon_dependencies as dependencies


class Phase317PackCandidateTests(unittest.TestCase):
    def test_inactive_template_preserves_exact_reviewed_runtime_union(self):
        source = Path(__file__).resolve().parents[1]
        draft = source / 'docs/release-candidates/0.6.0-alpha.1'
        manifest = p.read_json(draft / 'manifest.candidate.json')
        lock = p.read_json(draft / 'pack.lock.template.json')
        addon = p.read_json(source / 'addon/dependencies.lock.json')
        _, active = p.validate(source)
        expected_ids = {388172, 1003429, 1666256, 1673957, 1679201,
                        1686831, 405076, 269024, 266707, 918614, 482378,
                        1259252, 658286, 388908}
        combined = lock['mods'] + lock['external_runtime']
        pins = {mod['projectID']: mod for mod in combined}
        self.assertEqual(len(combined), 14)
        self.assertEqual(set(pins), expected_ids)
        for mod in active['mods'] + active.get('external_runtime', []) + addon['mods']:
            self.assertEqual(pins[mod['projectID']], mod)
        self.assertEqual(lock['schema'], 3)
        self.assertEqual(len(lock['first_party']), 1)
        self.assertIsNone(lock['first_party'][0]['size'])
        self.assertIsNone(lock['first_party'][0]['sha256'])
        self.assertEqual(manifest['version'], lock['first_party'][0]['version'])
        self.assertEqual(lock['overrides'], active['overrides'])
        self.assertEqual(len(manifest['files']), 12)
        self.assertEqual({(x['projectID'], x['fileID']) for x in manifest['files']},
                         {(x['projectID'], x['fileID']) for x in lock['mods']})
        self.assertTrue(all(x['required'] is True for x in manifest['files']))
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            shutil.copytree(source / 'overrides', root / 'overrides')
            (root / 'addon').mkdir()
            p.write_json(root / 'addon/dependencies.lock.json', addon)
            p.write_json(root / 'manifest.json', manifest)
            p.write_json(root / 'pack.lock.json', lock)
            with self.assertRaisesRegex(p.PackError, 'Missing mod hash / size'):
                p.validate(root)
            # Dependency-only validation is not a released-pack acceptance.
            validated = deepcopy(lock)
            validated['first_party'] = []
            p.write_json(root / 'pack.lock.json', validated)
            _, accepted = p.validate(root)
            self.assertEqual({x['projectID']: x for x in dependencies.dependencies(root, accepted)}, pins)
