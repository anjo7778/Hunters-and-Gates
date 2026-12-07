"""Schema 3 runtime delivery, exact transformations, and transactional recovery.

Synthetic archives exercise failure paths without downloads. A separate check
requires the real dependency lock to match the reviewed production pins.
"""
from copy import deepcopy
from pathlib import Path
import contextlib
import io
import json
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile

from test_pack import fixture, release_entry, released_jar, p
import fetch_addon_dependencies as dependencies
import patch_automobility

def add_currency_defaults(root, lock):
    base = Path(__file__).resolve().parents[1] / 'addon/currency-config'
    for name in p.CURRENCY_TEXT_SETTINGS.keys() | {p.CURRENCY_COIN_CONFIG}:
        data = (base / name).read_bytes()
        p.atomic(root / 'overrides' / name, data)
        lock['overrides']['overrides/' + name] = p.digest(data)


def native_archive():
    output = io.BytesIO()
    with zipfile.ZipFile(output, 'w') as jar:
        for name, data in {
            'automobility.mixins.json': json.dumps({'mixins': ['EntityMixin', 'ServerMixin'], 'client': ['ClientMixin']}),
            'META-INF/neoforge.mods.toml': 'modLoader="javafml"\n[[mods]]\nmodId="automobility"\nversion="fixture"\n',
            'example/Unchanged.class': b'original bytecode fixture',
            'assets/automobility/unchanged.txt': b'original asset',
        }.items():
            jar.writestr(zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0)), data)
    return output.getvalue()


class RuntimeDeliveryTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.base = Path(self.temp.name).resolve()
        self.source, self.root = self.base / 'definition', self.base / 'runtime'
        self.instance = self.base / 'shared-prism/MTS-Hunters-and-Gates'
        self.game = self.instance / '.minecraft'
        baseline = fixture(self.source)
        base_mod = p.read_json(self.source / 'pack.lock.json')['mods'][0]
        self.blobs = {base_mod['url']: baseline}
        self.source_bytes = native_archive()
        self.source_hash = p.digest(self.source_bytes)
        self.addCleanup(patch.stopall)
        patch.object(patch_automobility, 'SOURCE_SHA256', self.source_hash).start()
        self.transformed = patch_automobility.patch(self.source_bytes)
        self.plane_bytes = released_jar('simpleplanes', '5.3.9')
        self.reviewed = deepcopy(p.REVIEWED_EXTERNAL_RUNTIME)
        auto, plane = self.reviewed[658286], self.reviewed[388908]
        currency = self.reviewed[472521]
        self.currency_bytes = released_jar('lightmanscurrency', '1.21-2.3.0.6')
        currency.update(sha256=p.digest(self.currency_bytes), size=len(self.currency_bytes))
        auto.update(sha256=p.digest(self.transformed), size=len(self.transformed))
        auto['sourceArtifact'].update(sha256=self.source_hash, size=len(self.source_bytes))
        plane.update(sha256=p.digest(self.plane_bytes), size=len(self.plane_bytes))
        patch.object(p, 'REVIEWED_EXTERNAL_RUNTIME', {**deepcopy(p.REVIEWED_EXTERNAL_RUNTIME), **self.reviewed}).start()
        self.blobs[auto['url']], self.blobs[plane['url']] = self.source_bytes, self.plane_bytes
        self.blobs[currency['url']] = self.currency_bytes

    def sync(self, commit='a' * 40, fetch=None):
        return p.sync(self.root, self.source, commit, fetch or self.blobs.__getitem__, instance=self.instance)

    def candidate(self, addon=True):
        lock = p.read_json(self.source / 'pack.lock.json')
        lock.update(schema=3, first_party=[], external_runtime=deepcopy(list(self.reviewed.values())))
        if addon:
            data = released_jar(version='0.6.0-alpha.1')
            entry = release_entry(data, version='0.6.0-alpha.1')
            lock['first_party'] = [entry]
            self.blobs[entry['url']] = data
        add_currency_defaults(self.source, lock)
        p.write_json(self.source / 'pack.lock.json', lock)
        return lock

    def test_upgrade_records_both_pins_and_transforms_only_reviewed_mixin(self):
        self.sync()
        candidate = self.candidate()
        record = self.sync('b' * 40)
        _, lock = p.validate(self.source)
        self.assertEqual(len(p.read_json(self.source / 'manifest.json')['files']), 1)
        self.assertEqual(len(p.all_mods(lock)), 5)
        self.assertEqual(record['external_runtime'], candidate['external_runtime'])
        self.assertEqual(record['first_party'], candidate['first_party'])
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), record)
        auto, plane = self.reviewed[658286], self.reviewed[388908]
        self.assertEqual((self.game / 'mods' / auto['filename']).read_bytes(), self.transformed)
        self.assertEqual((self.game / 'mods' / plane['filename']).read_bytes(), self.plane_bytes)
        self.assertEqual((self.game / 'mods' / self.reviewed[472521]['filename']).read_bytes(), self.currency_bytes)
        self.assertFalse((self.game / 'mods' / auto['sourceArtifact']['filename']).exists())
        self.assertEqual((self.root / 'cache' / (self.source_hash + '.jar')).read_bytes(), self.source_bytes)
        self.assertEqual((self.root / 'cache' / (auto['sha256'] + '.jar')).read_bytes(), self.transformed)
        with zipfile.ZipFile(io.BytesIO(self.source_bytes)) as original, zipfile.ZipFile(io.BytesIO(self.transformed)) as transformed:
            self.assertEqual(original.namelist(), transformed.namelist())
            changed = [name for name in original.namelist() if original.read(name) != transformed.read(name)]
            self.assertEqual(changed, ['automobility.mixins.json'])
            mixins = json.loads(transformed.read(changed[0]))
            self.assertNotIn('EntityMixin', mixins['mixins'])
            self.assertEqual(mixins['client'].count('EntityMixin'), 1)

    def test_verified_cache_is_reused_but_every_pin_is_revalidated(self):
        self.candidate()
        record = self.sync()
        with patch.object(patch_automobility, 'patch', wraps=patch_automobility.patch) as transform:
            self.assertEqual(self.sync(fetch=lambda _: self.fail('Verified cache must avoid downloading')), record)
            transform.assert_not_called()
        lock = p.read_json(self.source / 'pack.lock.json')
        lock['external_runtime'][0]['sourceArtifact']['sha256'] = '0' * 64
        p.write_json(self.source / 'pack.lock.json', lock)
        with self.assertRaisesRegex(p.PackError, 'Unreviewed external'):
            self.sync(fetch=lambda _: self.fail('Invalid pins must fail before downloading'))

    def test_corrupt_transformed_cache_is_rebuilt_from_verified_source(self):
        self.candidate()
        self.sync()
        auto = self.reviewed[658286]
        output = self.root / 'cache' / (auto['sha256'] + '.jar')
        output.write_bytes(b'corrupt output')
        with patch.object(patch_automobility, 'patch', wraps=patch_automobility.patch) as transform:
            self.sync(fetch=lambda _: self.fail('A valid original cache should suffice'))
            transform.assert_called_once_with(self.source_bytes)
        self.assertEqual(output.read_bytes(), self.transformed)

    def test_missing_transform_companion_fails_before_upstream_download(self):
        with patch.dict(sys.modules, {'patch_automobility': None}):
            with self.assertRaisesRegex(p.PackError, 'missing its reviewed runtime transformation helper'):
                p.mod_bytes(self.reviewed[658286], self.root / 'cache',
                            lambda _: self.fail('Incomplete installer must fail before downloading its source'))

    def test_corrupt_original_is_not_transformed_and_bad_output_is_not_cached(self):
        self.sync()
        before = (self.instance / '.mts-pack.json').read_bytes()
        self.candidate()
        auto = self.reviewed[658286]
        p.atomic(self.root / 'cache' / (self.source_hash + '.jar'), b'corrupt original')
        with patch.object(patch_automobility, 'patch', wraps=patch_automobility.patch) as transform:
            with self.assertRaisesRegex(p.PackError, 'SHA-256'):
                self.sync('b' * 40, fetch=lambda url: b'wrong original' if url == auto['url'] else self.blobs[url])
            transform.assert_not_called()
        with patch.object(patch_automobility, 'patch', return_value=native_archive()):
            with self.assertRaisesRegex(p.PackError, 'SHA-256'):
                self.sync('b' * 40)
        self.assertEqual((self.instance / '.mts-pack.json').read_bytes(), before)
        self.assertFalse((self.root / 'cache' / (auto['sha256'] + '.jar')).exists())
        self.assertFalse((self.game / 'mods' / auto['filename']).exists())
        self.assertFalse((self.root / 'pending.json').exists())

    def test_runtime_removal_and_rollback_preserve_world_and_neighbor(self):
        previous = self.sync()
        preserved = {self.game / 'saves/keep/level.dat': b'original world',
                     self.game / 'options.txt': b'player controls',
                     self.game / 'config/neoforge-client.toml': b'loader rewritten settings',
                     self.instance.parent / 'MTS-SAO/sentinel': b'neighbor'}
        for path, data in preserved.items():
            p.atomic(path, data)
        self.candidate()
        current = self.sync('b' * 40)
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), current)
        self.assertEqual(p.rollback(self.root, instance=self.instance), previous)
        self.assertEqual({f.name for f in (self.game / 'mods').glob('*.jar')}, {'fixture.jar'})
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), previous)
        for path, data in preserved.items():
            self.assertEqual(path.read_bytes(), data)

    def test_partial_upgrade_rolls_back_external_jars_and_receipt(self):
        self.sync()
        before = (self.instance / '.mts-pack.json').read_bytes()
        self.candidate()
        original, failed = p.atomic, False

        def fail_loader(path, data):
            nonlocal failed
            if Path(path) == self.instance / 'mmc-pack.json' and not failed:
                failed = True
                raise OSError('Simulated interrupted loader write after runtime installation')
            return original(path, data)

        with patch.object(p, 'atomic', side_effect=fail_loader):
            with self.assertRaises(OSError):
                self.sync('b' * 40)
        self.assertEqual((self.instance / '.mts-pack.json').read_bytes(), before)
        self.assertEqual({f.name for f in (self.game / 'mods').glob('*.jar')}, {'fixture.jar'})
        self.assertFalse((self.root / 'pending.json').exists())
        p.verify_installed(self.root, instance=self.instance)

    def test_missing_receipt_is_repaired_and_conflicting_receipt_blocks_launch(self):
        self.candidate()
        self.sync()
        record = p.read_json(self.instance / '.mts-pack.json')
        del record['external_runtime']
        p.write_json(self.instance / '.mts-pack.json', record)
        repaired = self.sync()
        self.assertEqual(repaired['external_runtime'], list(self.reviewed.values()))
        changed = deepcopy(repaired)
        changed['external_runtime'][0]['compatibilityPatch'] = 'unreviewed'
        p.write_json(self.instance / '.mts-pack.json', changed)
        with self.assertRaisesRegex(p.PackError, 'Unreviewed external'):
            p.verify_installed(self.root, instance=self.instance)
        changed = deepcopy(repaired)
        del changed['files']['mods/' + self.reviewed[658286]['filename']]
        p.write_json(self.instance / '.mts-pack.json', changed)
        with self.assertRaisesRegex(p.PackError, 'receipt disagrees'):
            p.verify_installed(self.root, instance=self.instance)

    def test_development_preparation_uses_same_transform_and_merges_activated_pins_once(self):
        lock = self.candidate(addon=False)
        p.write_json(self.source / 'addon/dependencies.lock.json',
                     {'schema': 1, 'minecraft': '1.21.1', 'mods': list(self.reviewed.values())})
        combined = dependencies.dependencies(self.source, lock)
        self.assertEqual(len(combined), 4)
        self.assertEqual({m['runtimeGroup'] for m in combined if m['projectID'] != 1}, {'transport', 'currency'})
        cache = self.source / 'addon/.runtime-cache'
        for pin in (lock['mods'][0], self.reviewed[658286]['sourceArtifact'], self.reviewed[388908], self.reviewed[472521]):
            p.atomic(cache / (pin['sha256'] + '.jar'), self.blobs[pin['url']])
        with patch.object(dependencies, 'REQUIRED_PROJECTS', frozenset({1, 658286, 388908, 472521})), contextlib.redirect_stdout(io.StringIO()):
            prepared = dependencies.prepare(self.source)
        self.assertEqual({file.name for file in prepared}, {m['filename'] for m in combined})
        self.assertEqual((self.source / 'addon/.runtime-libs' / self.reviewed[658286]['filename']).read_bytes(), self.transformed)


class ReviewedRuntimePinTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve() / 'definition'
        fixture(self.root)
        self.lock = p.read_json(self.root / 'pack.lock.json')
        self.lock.update(schema=3, first_party=[], external_runtime=deepcopy(list(p.REVIEWED_EXTERNAL_RUNTIME.values())))
        add_currency_defaults(self.root, self.lock)

    def validate(self, lock):
        p.write_json(self.root / 'pack.lock.json', lock)
        return p.validate(self.root)

    def test_real_dependency_pins_and_groups_exactly_match_delivery_review(self):
        source = Path(__file__).resolve().parents[1]
        _, current = p.validate(source)
        combined = dependencies.dependencies(source, current)
        extra = p.read_json(source / 'addon/dependencies.lock.json')
        external = [m for m in extra['mods'] if 'fileID' not in m]
        numeric = [m for m in external if 'projectID' in m]
        food = [m for m in external if 'projectID' not in m]
        self.assertEqual({m['projectID'] for m in numeric}, set(p.REVIEWED_EXTERNAL_RUNTIME))
        self.assertEqual({m['modrinthProjectID'] for m in food}, set(p.REVIEWED_FOOD_RUNTIME))
        for mod in numeric:
            self.assertEqual(mod, p.REVIEWED_EXTERNAL_RUNTIME[mod['projectID']])
        for mod in food:
            self.assertEqual(mod, p.REVIEWED_FOOD_RUNTIME[mod['modrinthProjectID']])
        for mod in combined:
            if mod.get('projectID') in p.RUNTIME_GROUPS:
                self.assertEqual(mod['runtimeGroup'], p.RUNTIME_GROUPS[mod['projectID']])
        self.validate(self.lock)

    def test_malformed_external_lists_and_unreviewed_fields_fail_before_fetch(self):
        variants = []
        for schema in (1, 2, True, 4):
            changed = deepcopy(self.lock); changed['schema'] = schema; variants.append(changed)
        for entries in (None, {}, 'transport', [self.lock['external_runtime'][0]] * 2):
            changed = deepcopy(self.lock); changed['external_runtime'] = entries; variants.append(changed)
        changed = deepcopy(self.lock); del changed['external_runtime']; variants.append(changed)
        mutations = [('projectID', True), ('projectID', 123), ('projectID', []), ('fileID', 99),
                     ('filename', '../escaped.jar'), ('sha256', '0' * 64), ('size', 1238335),
                     ('url', self.lock['external_runtime'][0]['url'] + '?different=1'),
                     ('compatibilityPatch', 'unreviewed'), ('runtimeGroup', 'cities'), ('runtimeGroup', []),
                     ('sourceArtifact', None), ('side', 'server')]
        for key, value in mutations:
            changed = deepcopy(self.lock); changed['external_runtime'][0][key] = value; variants.append(changed)
        for key, value in (('sha256', '0' * 64), ('size', True), ('size', 1238335.0), ('url', 'https://example.com/unreviewed.jar')):
            changed = deepcopy(self.lock); changed['external_runtime'][0]['sourceArtifact'][key] = value; variants.append(changed)
        changed = deepcopy(self.lock); changed['external_runtime'][1]['modrinthVersionID'] = 'latest'; variants.append(changed)
        changed = deepcopy(self.lock); changed['mods'][0]['filename'] = changed['external_runtime'][0]['filename'].upper().replace('.JAR', '.jar'); variants.append(changed)
        for number, candidate in enumerate(variants):
            with self.subTest(number=number), self.assertRaises(p.PackError):
                self.validate(candidate)

    def test_external_project_cannot_also_be_a_manifest_mod(self):
        changed = deepcopy(self.lock)
        changed['mods'][0].update(projectID=658286, runtimeGroup='transport')
        manifest = p.read_json(self.root / 'manifest.json')
        manifest['files'][0]['projectID'] = 658286
        p.write_json(self.root / 'manifest.json', manifest)
        with self.assertRaisesRegex(p.PackError, 'Duplicate external'):
            self.validate(changed)

    def test_optional_curseforge_pin_cannot_lose_absence_profile_group(self):
        changed = deepcopy(self.lock)
        changed['mods'][0]['projectID'] = 269024
        manifest = p.read_json(self.root / 'manifest.json')
        manifest['files'][0]['projectID'] = 269024
        p.write_json(self.root / 'manifest.json', manifest)
        with self.assertRaisesRegex(p.PackError, 'retain its reviewed group'):
            self.validate(changed)
        changed['mods'][0]['runtimeGroup'] = 'cities'
        self.validate(changed)

    def test_addon_and_activated_pack_must_agree_on_complete_artifact_and_group(self):
        source = Path(__file__).resolve().parents[1]
        extra = p.read_json(source / 'addon/dependencies.lock.json')
        p.write_json(self.root / 'addon/dependencies.lock.json', extra)
        valid = deepcopy(self.lock)
        combined = dependencies.dependencies(self.root, valid)
        # The fixture and every reviewed development pin appear once, including
        # Curios, Lightman and all nine food artifacts with Modrinth identities.
        expected_projects = {1, 918614, 405076, 269024, 658286, 266707, 388908,
                             482378, 1259252, 309927, 472521}
        expected_food = {'R2OftAxM', '7RX5NJsV', 'YttyNOFA', 'Ohy0TgO2', 'LBa22RMa',
                         'oNB5jhlA', 'lhGA9TYQ', 'HJetCzWo', 'fUmGbGfK'}
        expected = {('curseforge', project) for project in expected_projects}
        expected |= {('modrinth', project) for project in expected_food}
        actual = {p.dependency_identity(mod): mod for mod in combined}
        self.assertEqual(set(actual), expected)
        self.assertEqual(len(combined), len(expected))
        for mod in extra['mods']:
            self.assertEqual(actual[p.dependency_identity(mod)], mod)
        changed = deepcopy(valid)
        changed['external_runtime'][0]['runtimeGroup'] = None
        with self.assertRaisesRegex(p.PackError, 'locks disagree'):
            dependencies.dependencies(self.root, changed)
        bad = deepcopy(extra)
        bad['mods'].append(deepcopy(bad['mods'][0]))
        p.write_json(self.root / 'addon/dependencies.lock.json', bad)
        with self.assertRaisesRegex(p.PackError, 'Duplicate addon'):
            dependencies.dependencies(self.root, valid)


if __name__ == '__main__':
    unittest.main()
