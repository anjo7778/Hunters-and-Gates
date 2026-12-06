"""Production currency pins/configuration must not change a world's payment owner."""
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
import packlib
from test_pack import fixture


class CurrencyRuntimeConfigurationTests(unittest.TestCase):
    def test_production_defaults_are_pinned_and_never_select_a_backend(self):
        base = ROOT / 'addon/currency-config'
        manifest = json.loads((base / 'manifest.json').read_text())
        expected = {'config/lightmanscurrency-common.txt', 'config/lightmanscurrency-server.txt',
                    'config/lightmanscurrency/MasterCoinList.json'}
        self.assertEqual(manifest['schema'], 1)
        self.assertEqual(manifest['backendSelection'], 'preserve-saved-world-authority')
        self.assertEqual(set(manifest['files']), expected)
        self.assertEqual({p.relative_to(base).as_posix() for p in base.rglob('*') if p.is_file()},
                         expected | {'manifest.json'})
        for name, checksum in manifest['files'].items():
            self.assertEqual(hashlib.sha256((base / name).read_bytes()).hexdigest(), checksum)
        self.assertFalse((base / 'defaultconfigs').exists())

    def test_normal_currency_config_does_not_create_free_money(self):
        base = ROOT / 'addon/currency-config/config'
        values = {}
        for filename in ('lightmanscurrency-common.txt', 'lightmanscurrency-server.txt'):
            section = ''
            for line in (base / filename).read_text().splitlines():
                line = line.strip()
                if not line or line.startswith('#'):
                    continue
                if line.startswith('[') and line.endswith(']'):
                    section = line[1:-1]
                else:
                    name, value = line.split('=', 1)
                    key = section + '.' + name
                    self.assertNotIn(key, values)
                    values[key] = value
        expected_false = {'crafting.coin_mint.canCraftCoinMint', 'crafting.coin_mint.canMint',
                          'crafting.coin_mint.canMelt', 'loot.entities.enabled',
                          'loot.entities.allowSpawnedDrops', 'loot.entities.allowFakePlayerDrops',
                          'loot.chests.enabled', 'events.chocolate', 'events.startingRewards',
                          'events.lootReplacements', 'villagers.piglinsBarterCoins',
                          'villagers.addCustomWanderingTrades', 'villagers.addBanker',
                          'villagers.addCashier', 'villagers.modification.changeVanillaTrades',
                          'villagers.modification.changeModdedTrades', 'villagers.modification.changeWanderingTrades',
                          'compat.impactorModule', 'bank_accounts.forceInterest'}
        for name in expected_false:
            self.assertEqual(values[name], 'false', name)
        self.assertEqual(values['bank_accounts.interest'], '0.0')
        coins = json.loads((base / 'lightmanscurrency/MasterCoinList.json').read_text())['Chains']
        self.assertEqual(len(coins), 1)
        self.assertEqual(coins[0]['chain'], 'main')
        self.assertEqual(coins[0]['displayFormat'], {'text': '{value} Credits'})
        self.assertEqual(coins[0]['CoreChain'][0], {'Coin': 'lightmanscurrency:coin_copper', 'baseUnit': True})

    def test_currency_runtime_identity_matches_original_fixture_without_a_second_artifact(self):
        pin = json.loads((ROOT / 'addon/currency-test.lock.json').read_text())['mods'][0]
        entries = json.loads((ROOT / 'addon/dependencies.lock.json').read_text())['mods']
        matches = [m for m in entries if m.get('projectID') == 472521]
        self.assertEqual(len(matches), 1)
        entry = matches[0]
        self.assertEqual(entry, packlib.REVIEWED_EXTERNAL_RUNTIME[472521])
        self.assertEqual(entry['runtimeGroup'], 'currency')
        for key in ('filename', 'url', 'sha256', 'size', 'side'):
            self.assertEqual(entry[key], pin[key])
        packlib._external_runtime(entry)
        changed = deepcopy(entry); changed['runtimeGroup'] = 'transport'
        with self.assertRaises(packlib.PackError):
            packlib._external_runtime(changed)

    def test_only_reviewed_native_txt_configuration_paths_can_be_managed(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            fixture(root)
            lock = packlib.read_json(root / 'pack.lock.json')
            for name in ('overrides/config/lightmanscurrency-common.txt', 'overrides/config/lightmanscurrency-server.txt'):
                packlib.atomic(root / name, b'# Native configuration\n')
                lock['overrides'][name] = packlib.file_hash(root / name)
            packlib.write_json(root / 'pack.lock.json', lock)
            packlib.validate(root)
            name = 'overrides/config/unreviewed.txt'
            packlib.atomic(root / name, b'arbitrary text')
            lock['overrides'][name] = packlib.file_hash(root / name)
            packlib.write_json(root / 'pack.lock.json', lock)
            with self.assertRaisesRegex(packlib.PackError, 'Only configuration'):
                packlib.validate(root)


if __name__ == '__main__':
    unittest.main()
