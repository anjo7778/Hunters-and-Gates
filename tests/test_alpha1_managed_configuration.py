"""Real native config expansions with synthetic installer archives; no gameplay claim."""
from copy import deepcopy
from pathlib import Path
import tempfile
import tomllib
import unittest
from unittest.mock import patch

from test_pack import fixture, released_jar, p
import alpha1_profile as alpha

ROOT = Path(__file__).resolve().parents[1]
EXPANDED = ROOT / 'tests/fixtures/alpha1_native_config_expansion'
RELEASE = 'config/huntersgates-release.toml'
WAYSTONES = 'config/waystones-common.toml'


class AlphaManagedConfigurationTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(prefix='alpha1-policy-delivery-')
        self.addCleanup(temporary.cleanup)
        self.base = Path(temporary.name).resolve()
        self.source, self.root = self.base / 'definition', self.base / 'runtime'
        self.instance = self.base / 'prism/MTS-Hunters-and-Gates'
        self.game = self.instance / '.minecraft'
        vanilla = fixture(self.source)
        self.lock = p.read_json(self.source / 'pack.lock.json')
        self.manifest = p.read_json(self.source / 'manifest.json')
        self.blobs = {self.lock['mods'][0]['url']: vanilla}
        self.real_providers = p.ALPHA1_PROVIDER_FILES.copy()
        provider_files = {}
        for pin, mod_id, version in zip(alpha.delivery_pins(ROOT), ('waystones', 'balm'), ('21.1.48', '21.0.68')):
            blob = released_jar(mod_id, version)
            pin.update(size=len(blob), sha256=p.digest(blob))
            self.lock['mods'].append(pin)
            self.manifest['files'].append({'projectID': pin['projectID'], 'fileID': pin['fileID'], 'required': True})
            self.blobs[pin['url']] = blob
            provider_files['mods/' + pin['filename']] = pin['sha256']
        override = patch.object(p, 'ALPHA1_PROVIDER_FILES', provider_files)
        override.start(); self.addCleanup(override.stop)
        for name, sha in p.ALPHA1_CONFIG_HASHES.items():
            data = (ROOT / alpha.CONFIGS / name).read_bytes()
            self.assertEqual(p.digest(data), sha)
            p.atomic(self.source / 'overrides' / name, data)
            self.lock['overrides']['overrides/' + name] = sha
        self.save_definition()

    def save_definition(self):
        p.write_json(self.source / 'pack.lock.json', self.lock)
        p.write_json(self.source / 'manifest.json', self.manifest)

    def sync(self, commit='a' * 40):
        return p.sync(self.root, self.source, commit, self.blobs.__getitem__, instance=self.instance)

    def verify(self):
        return p.verify_installed(self.root, instance=self.instance)

    def expand(self, *, crlf=False):
        result = {}
        for name in p.ALPHA1_CONFIG_HASHES:
            data = (EXPANDED / Path(name).name).read_bytes()
            if crlf: data = data.replace(b'\n', b'\r\n')
            (self.game / name).write_bytes(data)
            result[name] = data
        return result

    def state(self):
        files = {str(path.relative_to(self.game)): path.read_bytes() for path in self.game.rglob('*') if path.is_file()}
        return files, (self.instance / '.mts-pack.json').read_bytes(), (self.instance / 'mmc-pack.json').read_bytes()

    def test_exact_native_snapshots_and_all_reviewed_values_are_bound(self):
        identities = {
            RELEASE: (247, '440e242f41be760663074ed9dae94bc73ec552ad533813dc6e58586bf4af63a3'),
            WAYSTONES: (6361, 'c32c2a93a25ef81d5b9f5d1b5fe0c88f2fab821e909ee74b93a24307a0b98181'),
        }
        for name, (size, sha) in identities.items():
            native = (EXPANDED / Path(name).name).read_bytes()
            self.assertEqual((len(native), p.digest(native)), (size, sha))
            original = (ROOT / alpha.CONFIGS / name).read_bytes()
            self.assertEqual(tomllib.loads(original.decode()), p.ALPHA1_CONFIG_SETTINGS[name])
            p._alpha1_toml_settings(name, native)
        self.assertEqual(self.real_providers, {'mods/' + pin['filename']: pin['sha256'] for pin in alpha.delivery_pins(ROOT)})

    def test_native_expansion_resync_upgrade_and_rollback_preserve_exact_before_images(self):
        original = self.sync()
        expanded = self.expand()
        world = self.game / 'saves/original/level.dat'; p.atomic(world, b'original world')
        self.assertEqual(self.verify(), original)
        self.assertEqual(self.sync(), original)
        p.atomic(self.source / 'overrides/config/example.toml', b'updated unrelated configuration')
        self.lock['overrides']['overrides/config/example.toml'] = p.digest(b'updated unrelated configuration')
        self.save_definition()
        current = self.sync('b' * 40)
        self.assertEqual(self.verify(), current)
        for name, data in expanded.items():
            self.assertEqual((self.game / name).read_bytes(), data)
            self.assertEqual((self.root / 'backups' / current['backup'] / name).read_bytes(), data)
        self.assertEqual(p.rollback(self.root, instance=self.instance), original)
        self.assertEqual(self.verify(), original)
        for name, data in expanded.items(): self.assertEqual((self.game / name).read_bytes(), data)
        self.assertEqual(world.read_bytes(), b'original world')

    def test_windows_line_endings_and_native_comments_do_not_change_policy(self):
        self.sync()
        expanded = self.expand(crlf=True)
        self.verify(); self.sync('b' * 40)
        for name, data in expanded.items(): self.assertEqual((self.game / name).read_bytes(), data)

    def test_each_reviewed_policy_and_ambiguous_toml_refuse_all_mutations(self):
        self.sync(); native = self.expand(); self.sync('b' * 40)
        changes = [
            (RELEASE, b'profile = "alpha1-awakening-v1"', b'profile = "legacy"'),
            (WAYSTONES, b'defaultVisibility = "ACTIVATION"', b'defaultVisibility = "GLOBAL"'),
            (WAYSTONES, b'enableCosts = false', b'enableCosts = true'),
            (WAYSTONES, b'transportPets = "DISABLED"', b'transportPets = "ENABLED"'),
            (WAYSTONES, b'transportLeashed = "DISABLED"', b'transportLeashed = "ENABLED"'),
            (WAYSTONES, b'inventoryButton = "NONE"', b'inventoryButton = "SURVIVAL"'),
            (WAYSTONES, b'wildWaystonesDimensionAllowList = ["minecraft:overworld"]',
             b'wildWaystonesDimensionAllowList = ["minecraft:overworld", "minecraft:the_nether"]'),
            (WAYSTONES, b'enableCosts = false', b'enableCosts = 0'),
            (WAYSTONES, b'enableCosts = false', b'unrelated = false'),
            (RELEASE, b'profile = "alpha1-awakening-v1"', b'profile = "alpha1-awakening-v1"\nprofile = "legacy"'),
        ]
        variants = [(name, native[name].replace(old, new)) for name, old, new in changes]
        variants.extend([(RELEASE, b'\xff'), (WAYSTONES, b''), (WAYSTONES, b'x' * (2 * 1024 * 1024 + 1))])
        for name, invalid in variants:
            self.assertNotEqual(invalid, native[name])
            path = self.game / name; path.write_bytes(invalid)
            before = self.state()
            for action in (self.verify, lambda: self.sync('c' * 40), lambda: p.rollback(self.root, instance=self.instance)):
                with self.subTest(name=name, action=action), self.assertRaises(p.PackError): action()
                self.assertEqual(self.state(), before)
                self.assertFalse((self.root / 'pending.json').exists())
            path.write_bytes(native[name])
        self.verify()

    def test_original_provider_and_policy_identity_cannot_be_relabelled_in_receipt(self):
        self.sync(); self.expand(); self.sync('b' * 40)
        receipt_path = self.instance / '.mts-pack.json'
        original = p.read_json(receipt_path)
        variants = []
        for name in [*p.ALPHA1_CONFIG_HASHES, *p.ALPHA1_PROVIDER_FILES]:
            altered = deepcopy(original); altered['files'][name] = 'f' * 64; variants.append(altered)
        both = deepcopy(original)
        for name in p.ALPHA1_CONFIG_HASHES: both['files'][name] = p.file_hash(self.game / name)
        variants.append(both)
        missing = deepcopy(original); del missing['files'][RELEASE]; variants.append(missing)
        for changed in variants:
            p.write_json(receipt_path, changed)
            before = self.state()
            for action in (self.verify, lambda: self.sync('c' * 40), lambda: p.rollback(self.root, instance=self.instance)):
                with self.assertRaisesRegex(p.PackError, 'original policy hashes and pinned'): action()
                self.assertEqual(self.state(), before)
                self.assertFalse((self.root / 'pending.json').exists())
        p.write_json(receipt_path, original)
        self.verify()

    def test_incomplete_or_changed_definition_cannot_authorize_mutable_policy(self):
        original = deepcopy(self.lock)
        for name in p.ALPHA1_CONFIG_HASHES:
            self.lock = deepcopy(original)
            path = self.source / 'overrides' / name
            data = path.read_bytes(); path.write_bytes(data + b'\n')
            self.lock['overrides']['overrides/' + name] = p.file_hash(path)
            self.save_definition()
            with self.assertRaisesRegex(p.PackError, 'original policy hashes and pinned'): self.sync()
            path.write_bytes(data)
        self.lock = deepcopy(original)
        self.lock['mods'][1]['sha256'] = 'f' * 64
        self.save_definition()
        with self.assertRaisesRegex(p.PackError, 'original policy hashes and pinned'): self.sync()
        self.assertFalse((self.instance / '.mts-pack.json').exists())

    def test_missing_policy_is_reported_and_sync_repairs_only_absent_file(self):
        self.sync(); native = self.expand()
        (self.game / RELEASE).unlink()
        with self.assertRaisesRegex(p.PackError, 'missing or changed'): self.verify()
        self.sync(); self.verify()
        self.assertEqual((self.game / RELEASE).read_bytes(), (ROOT / alpha.CONFIGS / RELEASE).read_bytes())
        self.assertEqual((self.game / WAYSTONES).read_bytes(), native[WAYSTONES])

    def test_removal_and_rollback_keep_world_and_original_native_expansion(self):
        original = self.sync(); native = self.expand()
        world = self.game / 'saves/original/level.dat'; p.atomic(world, b'owned world')
        for name in p.ALPHA1_CONFIG_HASHES:
            del self.lock['overrides']['overrides/' + name]
            (self.source / 'overrides' / name).unlink()
        self.save_definition(); removed = self.sync('b' * 40)
        self.assertEqual(self.verify(), removed)
        self.assertFalse((self.game / RELEASE).exists())
        self.assertEqual(p.rollback(self.root, instance=self.instance), original)
        self.verify()
        for name, data in native.items(): self.assertEqual((self.game / name).read_bytes(), data)
        self.assertEqual(world.read_bytes(), b'owned world')

    def test_backup_hash_and_semantic_checks_both_precede_rollback_or_recovery_writes(self):
        self.sync(); self.expand(); current = self.sync('b' * 40)
        backup = self.root / 'backups' / current['backup']
        path = backup / WAYSTONES
        original = path.read_bytes()
        path.write_bytes(original + b'\n# changed before-image\n')
        before = self.state()
        with self.assertRaisesRegex(p.PackError, 'Backup file hash'): p.rollback(self.root, instance=self.instance)
        self.assertEqual(self.state(), before)
        path.write_bytes(original.replace(b'enableCosts = false', b'enableCosts = true'))
        journal = p.read_json(backup / 'transaction.json')
        journal['backup_hashes'][WAYSTONES] = p.file_hash(path)
        p.write_json(backup / 'transaction.json', journal)
        with self.assertRaisesRegex(p.PackError, 'Reviewed Alpha'): p.rollback(self.root, instance=self.instance)
        self.assertEqual(self.state(), before)
        self.assertFalse((self.root / 'pending.json').exists())
        (backup / 'complete.json').unlink()
        p.write_json(self.root / 'pending.json', {'backup': backup.name})
        with self.assertRaisesRegex(p.PackError, 'Reviewed Alpha'): p.recover(self.root, instance=self.instance)
        self.assertEqual(self.state(), before)
        self.assertTrue((self.root / 'pending.json').exists())

    def test_valid_pending_transaction_recovers_original_native_policy_bytes(self):
        original = self.sync(); native = self.expand()
        p.atomic(self.source / 'overrides/config/example.toml', b'new configuration')
        self.lock['overrides']['overrides/config/example.toml'] = p.digest(b'new configuration')
        self.save_definition(); current = self.sync('b' * 40)
        backup = self.root / 'backups' / current['backup']
        # Exercise the real recovery reader with an explicit synthetic pending
        # boundary; this unit check does not claim an interrupted game/process.
        (backup / 'complete.json').unlink()
        p.write_json(self.root / 'pending.json', {'backup': backup.name})
        p.recover(self.root, instance=self.instance)
        self.assertEqual(self.verify(), original)
        for name, data in native.items(): self.assertEqual((self.game / name).read_bytes(), data)
        self.assertFalse((self.root / 'pending.json').exists())

    def test_unrelated_configs_stay_byte_pinned_and_old_backup_needs_authentication(self):
        self.sync(); self.expand(); current = self.sync('b' * 40)
        other = self.game / 'config/example.toml'; data = other.read_bytes(); other.write_bytes(data + b'\n')
        with self.assertRaisesRegex(p.PackError, 'missing or changed'): self.verify()
        other.write_bytes(data)
        backup = self.root / 'backups' / current['backup']
        journal = p.read_json(backup / 'transaction.json'); del journal['backup_hashes']
        p.write_json(backup / 'transaction.json', journal)
        with self.assertRaisesRegex(p.PackError, 'Backup file hash'): p.rollback(self.root, instance=self.instance)
        self.verify()


if __name__ == '__main__':
    unittest.main()
