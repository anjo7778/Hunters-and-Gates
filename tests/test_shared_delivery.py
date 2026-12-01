"""Regression checks for the delivery library shipped in Studio 0.5.1.

Exercise a shared Prism directory separately from the project's cache/backups,
including loader-owned settings that legitimately change after Minecraft runs.
"""
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from test_pack import fixture, release_entry, released_jar, p


class SharedDeliveryTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.base = Path(self.temp.name).resolve()
        self.source = self.base / 'definition'
        self.root = self.base / 'studio-data/modpacks/hunters-and-gates'
        self.instance = self.base / 'shared-prism/MTS-Hunters-and-Gates'
        self.game = self.instance / '.minecraft'
        self.data = fixture(self.source)
        self.downloads = {p.read_json(self.source / 'pack.lock.json')['mods'][0]['url']: self.data}

    def tearDown(self):
        self.temp.cleanup()

    def sync(self, commit='a' * 40):
        return p.sync(self.root, self.source, commit, self.downloads.__getitem__, instance=self.instance)

    def update(self, version='0.2.0-alpha.2'):
        manifest = p.read_json(self.source / 'manifest.json')
        manifest['version'] = version
        p.write_json(self.source / 'manifest.json', manifest)
        lock = p.read_json(self.source / 'pack.lock.json')
        data = released_jar(version=version)
        entry = release_entry(data, version)
        lock['schema'] = 2
        lock['first_party'] = [entry]
        self.downloads[entry['url']] = data
        p.atomic(self.source / 'overrides/config/example.toml', b'updated')
        lock['overrides']['overrides/config/example.toml'] = p.digest(b'updated')
        p.write_json(self.source / 'pack.lock.json', lock)
        return entry

    def add_runtime_defaults(self):
        lock = p.read_json(self.source / 'pack.lock.json')
        for name in p.RUNTIME_CONFIGS:
            data = b'loaderSetting=true\n'
            p.atomic(self.source / 'overrides' / name, data)
            lock['overrides']['overrides/' + name] = p.digest(data)
        p.write_json(self.source / 'pack.lock.json', lock)

    def test_shared_update_repair_and_rollback_preserve_world_and_neighbor(self):
        old = self.sync()
        protected = {
            self.game / 'saves/test/level.dat': b'world',
            self.game / 'options.txt': b'personal controls',
            self.game / 'config/sls-tutorial.properties': b'completedChapters=personal',
            self.instance.parent / 'MTS-SAO/.minecraft/saves/test/level.dat': b'SAO world',
            self.instance.parent / 'prismlauncher.cfg': b'InstanceDir=shared-prism',
            self.instance.parent / 'accounts.json': b'launcher accounts',
        }
        for path, data in protected.items():
            p.atomic(path, data)
        entry = self.update()
        current = self.sync('b' * 40)
        addon = self.game / 'mods' / entry['filename']
        self.assertEqual(addon.read_bytes(), self.downloads[entry['url']])
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), current)
        self.assertTrue((self.root / 'cache' / (entry['sha256'] + '.jar')).is_file())
        self.assertTrue((self.root / 'backups' / current['backup']).is_dir())
        self.assertFalse((self.root / 'prism').exists())
        self.assertEqual(p.rollback(self.root, instance=self.instance), old)
        self.assertFalse(addon.exists())
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), old)
        self.sync('b' * 40)
        addon.unlink()
        with self.assertRaisesRegex(p.PackError, 'missing or changed'):
            p.verify_installed(self.root, instance=self.instance)
        repaired = self.sync('b' * 40)
        self.assertEqual(addon.read_bytes(), self.downloads[entry['url']])
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), repaired)
        for path, data in protected.items():
            self.assertEqual(path.read_bytes(), data, str(path))

    def test_loader_rewrites_survive_resync_upgrade_rollback_and_default_removal(self):
        self.add_runtime_defaults()
        old = self.sync()
        personal = {}
        for name in p.RUNTIME_CONFIGS:
            path = self.game / name
            self.assertEqual(path.read_bytes(), b'loaderSetting=true\n')
            personal[path] = b'loaderSetting=false\n# rewritten by NeoForge\n'
            path.write_bytes(personal[path])
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), old)
        self.sync()
        self.update()
        current = self.sync('b' * 40)
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), current)
        self.assertEqual(p.rollback(self.root, instance=self.instance), old)
        self.sync('b' * 40)
        lock = p.read_json(self.source / 'pack.lock.json')
        for name in p.RUNTIME_CONFIGS:
            (self.source / 'overrides' / name).unlink()
            del lock['overrides']['overrides/' + name]
        p.write_json(self.source / 'pack.lock.json', lock)
        self.sync('c' * 40)
        p.verify_installed(self.root, instance=self.instance)
        for path, data in personal.items():
            self.assertEqual(path.read_bytes(), data, str(path))

    def test_missing_runtime_default_is_seeded_but_existing_setting_is_preserved(self):
        self.sync()
        preexisting = self.game / 'config/fml.toml'
        preexisting.write_bytes(b'preexisting user setting')
        self.add_runtime_defaults()
        self.sync('b' * 40)
        self.assertEqual(preexisting.read_bytes(), b'preexisting user setting')
        missing = self.game / 'config/neoforge-client.toml'
        missing.unlink()
        p.verify_installed(self.root, instance=self.instance)
        self.sync('b' * 40)
        self.assertEqual(missing.read_bytes(), b'loaderSetting=true\n')
        self.assertEqual(preexisting.read_bytes(), b'preexisting user setting')

    def test_runtime_backup_is_hashed_and_corruption_blocks_every_restore_write(self):
        self.add_runtime_defaults()
        self.sync()
        config = self.game / 'config/fml.toml'
        config.write_bytes(b'runtime change')
        self.update()
        current = self.sync('b' * 40)
        backup = self.root / 'backups' / current['backup']
        self.assertEqual((backup / 'config/fml.toml').read_bytes(), b'runtime change')
        (backup / 'config/fml.toml').write_bytes(b'corrupted backup')
        before = {name: (self.game / name).read_bytes() for name in current['files']}
        with self.assertRaisesRegex(p.PackError, 'Backup file hash mismatch'):
            p.rollback(self.root, instance=self.instance)
        self.assertFalse((self.root / 'pending.json').exists())
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), current)
        for name, data in before.items():
            self.assertEqual((self.game / name).read_bytes(), data)

    def test_shared_interrupted_update_recovers_rewritten_settings_before_launch(self):
        self.add_runtime_defaults()
        old = self.sync()
        config = self.game / 'config/fml.toml'
        config.write_bytes(b'runtime change')
        entry = self.update()
        original = p.atomic
        failed = False

        def interrupted(path, data):
            nonlocal failed
            if Path(path) == self.instance / 'mmc-pack.json' and not failed:
                failed = True
                raise OSError('interrupted update')
            if failed and Path(path) == self.game / 'config/example.toml':
                raise OSError('interrupted recovery')
            return original(path, data)

        with patch.object(p, 'atomic', side_effect=interrupted):
            with self.assertRaises(OSError):
                self.sync('b' * 40)
        self.assertTrue((self.root / 'pending.json').exists())
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), old)
        self.assertFalse((self.root / 'pending.json').exists())
        self.assertEqual(config.read_bytes(), b'runtime change')
        self.assertEqual((self.game / 'config/example.toml').read_bytes(), b'initial')
        self.assertFalse((self.game / 'mods' / entry['filename']).exists())
        self.assertFalse((self.root / 'prism').exists())

    def test_minecraft_starting_during_download_prevents_install_mutations(self):
        old = self.sync()
        entry = self.update()
        previous = (self.instance / '.mts-pack.json').read_bytes()
        with patch.object(p, 'game_running', side_effect=[False, True]):
            with self.assertRaisesRegex(p.PackError, 'started during download'):
                self.sync('b' * 40)
        self.assertEqual((self.instance / '.mts-pack.json').read_bytes(), previous)
        self.assertFalse((self.game / 'mods' / entry['filename']).exists())
        self.assertFalse((self.root / 'pending.json').exists())
        self.assertEqual(p.verify_installed(self.root, instance=self.instance), old)

    def test_shared_target_rejects_another_profile_and_linked_loader_settings(self):
        other = self.instance.parent / 'MTS-SAO'
        with self.assertRaisesRegex(p.PackError, 'instance ID'):
            p.sync(self.root, self.source, 'a' * 40, self.downloads.__getitem__, instance=other)
        self.assertFalse(other.exists())
        self.add_runtime_defaults()
        self.sync()
        config = self.game / 'config/fml.toml'
        config.unlink()
        outside = self.base / 'outside.toml'
        outside.write_bytes(b'private setting')
        try:
            config.symlink_to(outside)
        except OSError:
            self.skipTest('Symbolic links are unavailable in this environment.')
        for action in (self.sync, lambda: p.verify_installed(self.root, instance=self.instance),
                       lambda: p.rollback(self.root, instance=self.instance)):
            with self.assertRaisesRegex(p.PackError, 'Linked sandbox file'):
                action()
        self.assertEqual(outside.read_bytes(), b'private setting')


if __name__ == '__main__':
    unittest.main()
