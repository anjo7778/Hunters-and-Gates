"""Native Lightman text rewrites must survive delivery without enabling issuance."""
from copy import deepcopy
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from test_pack import fixture, released_jar, p
from test_pack_runtime import add_currency_defaults


class CurrencyManagedDeliveryTests(unittest.TestCase):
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
        self.currency = released_jar('lightmanscurrency', '1.21-2.3.0.6')
        reviewed = deepcopy(p.REVIEWED_EXTERNAL_RUNTIME)
        self.pin = reviewed[472521]
        self.pin.update(sha256=p.digest(self.currency), size=len(self.currency))
        override = patch.object(p, 'REVIEWED_EXTERNAL_RUNTIME', reviewed)
        override.start(); self.addCleanup(override.stop)
        self.blobs[self.pin['url']] = self.currency
        self.lock.update(schema=3, first_party=[], external_runtime=[self.pin])
        add_currency_defaults(self.source, self.lock)
        self.save_definition()

    def save_definition(self):
        p.write_json(self.source / 'pack.lock.json', self.lock)

    def sync(self, commit='a' * 40):
        return p.sync(self.root, self.source, commit, self.blobs.__getitem__, instance=self.instance)

    def verify(self):
        return p.verify_installed(self.root, instance=self.instance)

    def normalize_native_files(self, newline='\r\n'):
        # ConfigFile.writeSection emits indented comments/options and fills every
        # missing default. PrintWriter.println uses the host's line separator.
        # The delivery test models these documented native writes, not gameplay.
        result = {}
        for name in p.CURRENCY_TEXT_SETTINGS:
            path = self.game / name
            options = [line for line in path.read_text().splitlines() if line and not line.startswith('#')]
            extra = (['[bank_accounts]', 'interestNotification=false', 'interestDelay=1728000']
                     if name.endswith('-server.txt') else ['[crafting]', 'allowCoinChestCrafting=true'])
            result[name] = (newline.join(['# Native generated configuration', *['\t' + line for line in options + extra]]) + newline).encode()
            path.write_bytes(result[name])
        return result

    def test_first_and_second_launch_resync_upgrade_and_rollback_accept_native_rewrites(self):
        original = self.sync()
        self.assertEqual(self.verify(), original)
        native = self.normalize_native_files()
        for name, data in native.items():
            self.assertNotEqual(p.digest(data), original['files'][name])
        self.assertEqual(self.verify(), original)
        self.assertEqual(self.sync(), original)
        p.atomic(self.source / 'overrides/config/example.toml', b'updated')
        self.lock['overrides']['overrides/config/example.toml'] = p.digest(b'updated')
        self.save_definition()
        current = self.sync('b' * 40)
        self.assertEqual(self.verify(), current)
        for name, data in native.items():
            self.assertEqual((self.game / name).read_bytes(), data)
            self.assertEqual((self.root / 'backups' / current['backup'] / name).read_bytes(), data)
        self.assertEqual(p.rollback(self.root, instance=self.instance), original)
        self.assertEqual(self.verify(), original)
        for name, data in native.items():
            self.assertEqual((self.game / name).read_bytes(), data)

    def test_missing_config_blocks_launch_and_sync_restores_safe_default(self):
        self.sync()
        path = self.game / 'config/lightmanscurrency-common.txt'
        path.unlink()
        with self.assertRaisesRegex(p.PackError, 'missing or changed'):
            self.verify()
        self.sync()
        self.verify()
        self.assertEqual(path.read_bytes(), (self.source / 'overrides/config/lightmanscurrency-common.txt').read_bytes())

    def test_money_creation_and_native_parser_ambiguity_block_before_any_write(self):
        self.sync()
        self.normalize_native_files('\n')
        self.sync('b' * 40)
        path = self.game / 'config/lightmanscurrency-common.txt'
        original = path.read_bytes()
        receipt = (self.instance / '.mts-pack.json').read_bytes()
        variants = [original.replace(b'canMint=false', b'canMint=true'),
                    original.replace(b'canMint=false', b'canMint =false'),
                    original.replace(b'canMint=false', b'ignored=false'),
                    original + b'[crafting.coin_mint]\ncanMint=true\n',
                    original.replace(b'[crafting.coin_mint]', b'[unknown.section]'), b'\xff']
        for invalid in variants:
            path.write_bytes(invalid)
            for action in (self.verify, lambda: self.sync('c' * 40), lambda: p.rollback(self.root, instance=self.instance)):
                with self.subTest(value=invalid[:40], action=action), self.assertRaises(p.PackError):
                    action()
                self.assertEqual((self.instance / '.mts-pack.json').read_bytes(), receipt)
                self.assertEqual(path.read_bytes(), invalid)
                self.assertFalse((self.root / 'pending.json').exists())
        path.write_bytes(original)
        self.verify()

    def test_interest_chain_and_unrelated_file_checks_remain_strict(self):
        self.sync()
        for name, transform in (
            ('config/lightmanscurrency-server.txt', lambda data: data.replace(b'interest=0.0', b'interest=0.01')),
            (p.CURRENCY_COIN_CONFIG, lambda data: data + b'\n'),
            ('config/example.toml', lambda data: data + b'\n'),
        ):
            path = self.game / name
            original = path.read_bytes(); path.write_bytes(transform(original))
            with self.subTest(name=name), self.assertRaises(p.PackError):
                self.verify()
            path.write_bytes(original)
        self.verify()

    def test_changed_coin_chain_and_matching_receipt_cannot_bypass_the_reviewed_pin(self):
        self.sync()
        self.sync('b' * 40)
        path = self.game / p.CURRENCY_COIN_CONFIG
        chain = p.read_json(path)
        chain['Chains'][0]['CoreChain'][1]['exchangeRate'] = 100
        p.write_json(path, chain)
        receipt_path = self.instance / '.mts-pack.json'
        receipt = p.read_json(receipt_path)
        receipt['files'][p.CURRENCY_COIN_CONFIG] = p.file_hash(path)
        p.write_json(receipt_path, receipt)
        before_receipt, before_chain = receipt_path.read_bytes(), path.read_bytes()
        for action in (self.verify, lambda: self.sync('c' * 40), lambda: p.rollback(self.root, instance=self.instance)):
            with self.subTest(action=action), self.assertRaisesRegex(p.PackError, 'denomination chain receipt'):
                action()
            self.assertEqual(receipt_path.read_bytes(), before_receipt)
            self.assertEqual(path.read_bytes(), before_chain)
            self.assertFalse((self.root / 'pending.json').exists())

    def test_self_consistent_changed_backup_chain_blocks_rollback_and_interrupted_recovery(self):
        self.sync()
        current = self.sync('b' * 40)
        backup = self.root / 'backups' / current['backup']
        path = backup / p.CURRENCY_COIN_CONFIG
        chain = p.read_json(path)
        chain['Chains'][0]['CoreChain'][1]['exchangeRate'] = 100
        p.write_json(path, chain)
        previous_path = backup / 'previous-meta.json'
        previous = p.read_json(previous_path)
        previous['files'][p.CURRENCY_COIN_CONFIG] = p.file_hash(path)
        p.write_json(previous_path, previous)
        journal = p.read_json(backup / 'transaction.json')
        journal['previous'] = previous
        journal['backup_hashes'][p.CURRENCY_COIN_CONFIG] = p.file_hash(path)
        journal['backup_hashes']['previous-meta.json'] = p.file_hash(previous_path)
        p.write_json(backup / 'transaction.json', journal)
        receipt_path = self.instance / '.mts-pack.json'
        before_receipt = receipt_path.read_bytes()
        before_chain = (self.game / p.CURRENCY_COIN_CONFIG).read_bytes()
        with self.assertRaisesRegex(p.PackError, 'denomination chain receipt'):
            p.rollback(self.root, instance=self.instance)
        self.assertEqual(receipt_path.read_bytes(), before_receipt)
        self.assertEqual((self.game / p.CURRENCY_COIN_CONFIG).read_bytes(), before_chain)
        self.assertFalse((self.root / 'pending.json').exists())
        (backup / 'complete.json').unlink()
        p.write_json(self.root / 'pending.json', {'backup': backup.name})
        with self.assertRaisesRegex(p.PackError, 'denomination chain receipt'):
            p.recover(self.root, instance=self.instance)
        self.assertEqual(receipt_path.read_bytes(), before_receipt)
        self.assertEqual((self.game / p.CURRENCY_COIN_CONFIG).read_bytes(), before_chain)
        self.assertTrue((self.root / 'pending.json').exists())

    def test_definition_requires_all_controls_and_exact_denomination_chain(self):
        saved = deepcopy(self.lock)
        del self.lock['overrides']['overrides/config/lightmanscurrency-server.txt']
        (self.source / 'overrides/config/lightmanscurrency-server.txt').unlink()
        self.save_definition()
        with self.assertRaises(p.PackError):
            self.sync()
        self.lock = saved; add_currency_defaults(self.source, self.lock)
        path = self.source / 'overrides/config/lightmanscurrency-common.txt'
        path.write_bytes(path.read_bytes().replace(b'canMint=false', b'canMint=true'))
        self.lock['overrides']['overrides/config/lightmanscurrency-common.txt'] = p.file_hash(path)
        self.save_definition()
        with self.assertRaisesRegex(p.PackError, 'issuance'):
            self.sync()
        add_currency_defaults(self.source, self.lock)
        path = self.source / 'overrides' / p.CURRENCY_COIN_CONFIG
        path.write_bytes(path.read_bytes() + b'\n')
        self.lock['overrides']['overrides/' + p.CURRENCY_COIN_CONFIG] = p.file_hash(path)
        self.save_definition()
        with self.assertRaisesRegex(p.PackError, 'denomination chain'):
            self.sync()
        self.assertFalse((self.instance / '.mts-pack.json').exists())

    def test_removal_rollback_and_backup_corruption_retain_transaction_guards(self):
        old = self.sync(); native = self.normalize_native_files()
        world = self.game / 'saves/original/level.dat'; p.atomic(world, b'original world')
        self.lock['external_runtime'] = []
        for name in p.CURRENCY_TEXT_SETTINGS.keys() | {p.CURRENCY_COIN_CONFIG}:
            del self.lock['overrides']['overrides/' + name]
            (self.source / 'overrides' / name).unlink()
        self.save_definition()
        removed = self.sync('b' * 40)
        self.assertEqual(self.verify(), removed)
        self.assertFalse((self.game / 'config/lightmanscurrency-common.txt').exists())
        self.assertEqual(p.rollback(self.root, instance=self.instance), old)
        self.verify()
        for name, data in native.items(): self.assertEqual((self.game / name).read_bytes(), data)
        self.assertEqual(world.read_bytes(), b'original world')
        removed = self.sync('b' * 40)
        path = self.root / 'backups' / removed['backup'] / 'config/lightmanscurrency-common.txt'
        path.write_bytes(path.read_bytes() + b'# corrupted before-image\n')
        with self.assertRaisesRegex(p.PackError, 'Backup file hash'):
            p.rollback(self.root, instance=self.instance)
        self.assertEqual(self.verify(), removed)
        self.assertEqual(world.read_bytes(), b'original world')

    def test_rewrite_permission_requires_the_reviewed_runtime_and_managed_ownership(self):
        self.lock['external_runtime'] = []
        self.save_definition(); self.sync()
        self.normalize_native_files()
        with self.assertRaisesRegex(p.PackError, 'missing or changed'):
            self.verify()


if __name__ == '__main__':
    unittest.main()
