"""Reviewed Modrinth food delivery uses real identities and validates native JARs."""
from copy import deepcopy
from pathlib import Path
import io
import json
import tempfile
import unittest
from unittest.mock import patch
import zipfile

from test_pack import fixture, released_jar, p
import fetch_addon_dependencies as dependencies


class ReviewedFoodDeliveryTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.base = Path(temporary.name).resolve()
        self.source, self.root = self.base / 'definition', self.base / 'runtime'
        self.instance = self.base / 'prism/MTS-Hunters-and-Gates'
        self.game = self.instance / '.minecraft'
        vanilla = fixture(self.source)
        self.lock = p.read_json(self.source / 'pack.lock.json')
        self.blobs = {self.lock['mods'][0]['url']: vanilla}
        self.reviewed = deepcopy(p.REVIEWED_FOOD_RUNTIME)
        for mod in self.reviewed.values():
            data = released_jar(mod['modId'], mod['modVersion'])
            mod.update(sha256=p.digest(data), size=len(data))
            self.blobs[mod['url']] = data
        override = patch.object(p, 'REVIEWED_FOOD_RUNTIME', self.reviewed)
        override.start(); self.addCleanup(override.stop)

    def candidate(self):
        self.lock.update(schema=3, first_party=[], external_runtime=list(self.reviewed.values()))
        p.write_json(self.source / 'pack.lock.json', self.lock)

    def sync(self, commit='a' * 40):
        return p.sync(self.root, self.source, commit, self.blobs.__getitem__, instance=self.instance)

    def test_all_nine_real_modrinth_identities_install_once_and_rollback_together(self):
        original = self.sync()
        world = self.game / 'saves/original/level.dat'; p.atomic(world, b'original world')
        self.candidate()
        current = self.sync('b' * 40)
        self.assertEqual(len(current['external_runtime']), 9)
        self.assertEqual(len({p.dependency_identity(mod) for mod in current['external_runtime']}), 9)
        self.assertTrue(all('projectID' not in mod and 'fileID' not in mod for mod in current['external_runtime']))
        self.assertEqual(len(p.read_json(self.source / 'manifest.json')['files']), 1)
        self.assertEqual({path.name for path in (self.game / 'mods').glob('*.jar')},
                         {'fixture.jar'} | {mod['filename'] for mod in self.reviewed.values()})
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), current)
        self.assertEqual(self.sync('b' * 40), current)
        self.assertEqual(p.rollback(self.root, instance=self.instance), original)
        self.assertEqual({path.name for path in (self.game / 'mods').glob('*.jar')}, {'fixture.jar'})
        self.assertEqual(world.read_bytes(), b'original world')

    def test_metadata_is_checked_after_hash_validation_and_on_cache_hits(self):
        mod = next(iter(self.reviewed.values()))
        wrong = released_jar('wrong_mod', mod['modVersion'])
        mod.update(sha256=p.digest(wrong), size=len(wrong))
        self.blobs[mod['url']] = wrong
        for cached in (False, True):
            cache = self.base / ('cached' if cached else 'downloaded')
            if cached: p.atomic(cache / (mod['sha256'] + '.jar'), wrong)
            with self.subTest(cached=cached), self.assertRaisesRegex(p.PackError, 'native mod identity'):
                p.mod_bytes(mod, cache, self.blobs.__getitem__)

    def test_wrong_version_and_ambiguous_metadata_are_not_native_food_artifacts(self):
        mod = next(iter(self.reviewed.values()))
        with self.assertRaisesRegex(p.PackError, 'native mod identity'):
            p._food_runtime_metadata(released_jar(mod['modId'], '0.0.0'), mod)
        source = self.blobs[mod['url']]
        output = io.BytesIO()
        with zipfile.ZipFile(io.BytesIO(source)) as old, zipfile.ZipFile(output, 'w') as new:
            for entry in old.infolist(): new.writestr(entry, old.read(entry))
            new.writestr('fabric.mod.json', '{}')
        with self.assertRaisesRegex(p.PackError, 'native mod identity'):
            p._food_runtime_metadata(output.getvalue(), mod)

    def test_unreviewed_identity_license_group_or_artifact_cannot_use_food_delivery(self):
        original = next(iter(self.reviewed.values()))
        for field, value in (('projectID', 123456), ('fileID', 123456), ('runtimeGroup', 'currency'),
                             ('modrinthProjectID', 'unknown'), ('modrinthVersionID', 'latest'),
                             ('modVersion', 'latest'), ('artifactLicense', 'MIT'), ('sha256', '0' * 64)):
            candidate = deepcopy(original); candidate[field] = value
            with self.subTest(field=field), self.assertRaisesRegex(p.PackError, 'Unreviewed external'):
                p.mod_bytes(candidate, self.base / 'cache', lambda _: self.fail('No unreviewed downloads'))
        with self.assertRaisesRegex(p.PackError, '[Dd]uplicate'):
            p._external_runtime_list([original, original])

    def test_development_lock_merges_both_namespaces_without_missing_food_or_duplicates(self):
        self.candidate()
        p.write_json(self.source / 'addon/dependencies.lock.json',
                     {'schema': 1, 'minecraft': '1.21.1', 'mods': list(self.reviewed.values())})
        combined = dependencies.dependencies(self.source, self.lock)
        self.assertEqual(len(combined), 10)
        self.assertEqual(len({p.dependency_identity(mod) for mod in combined}), 10)
        changed = deepcopy(self.lock)
        changed['external_runtime'][0]['modVersion'] = 'unreviewed'
        with self.assertRaisesRegex(p.PackError, 'locks disagree'):
            dependencies.dependencies(self.source, changed)


class ProductionFoodPinTests(unittest.TestCase):
    def test_all_reviewed_records_are_the_exact_already_inspected_food_fixture(self):
        root = Path(__file__).resolve().parents[1]
        fixture_lock = p.read_json(root / 'addon/food-test.lock.json')
        self.assertEqual(len(p.REVIEWED_FOOD_RUNTIME), 9)
        for fixture_mod in fixture_lock['mods']:
            reviewed = p.REVIEWED_FOOD_RUNTIME[fixture_mod['projectId']]
            for field in ('name', 'modId', 'modVersion', 'filename', 'url', 'sha256', 'size', 'side',
                          'projectSource', 'projectLicense', 'artifactLicense'):
                self.assertEqual(reviewed[field], fixture_mod[field], (fixture_mod['modId'], field))
            self.assertEqual(reviewed['modrinthVersionID'], fixture_mod['versionId'])
            self.assertEqual(reviewed['runtimeGroup'], 'food')
            self.assertNotIn('fileID', reviewed)
            self.assertNotIn('projectID', reviewed)


if __name__ == '__main__':
    unittest.main()
