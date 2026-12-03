"""Pinned identity, dependency and output-boundary regressions for the optional currency fixture."""
import copy
import hashlib
import io
import json
from pathlib import Path
import sys
import tempfile
import tomllib
import unittest
from unittest.mock import patch
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import prepare_currency_test as fixture


class CurrencyFixtureTests(unittest.TestCase):
    def setUp(self):
        self.lock = json.loads((ROOT / "addon/currency-test.lock.json").read_text())

    def artifact(self, *, identity=fixture.MOD_ID, neoforge="[21.1.197,)", extra_dependency=False, missing_api=False):
        metadata = ('modLoader="javafml"\nloaderVersion="[4,)"\nlicense="Apache License 2.0"\n'
                    f'[[mods]]\nmodId="{identity}"\nversion="{fixture.VERSION}"\n'
                    '[[dependencies.lightmanscurrency]]\nmodId="minecraft"\ntype="required"\nversionRange="[1.21.1,1.21.2)"\n'
                    f'[[dependencies.lightmanscurrency]]\nmodId="neoforge"\ntype="required"\nversionRange="{neoforge}"\n')
        if extra_dependency:
            metadata += '[[dependencies.lightmanscurrency]]\nmodId="unexpected"\ntype="required"\nversionRange="[1,)"\n'
        data = io.BytesIO()
        with zipfile.ZipFile(data, "w") as jar:
            jar.writestr("META-INF/neoforge.mods.toml", metadata)
            for name in fixture.EXPECTED_CLASSES[:-1] if missing_api else fixture.EXPECTED_CLASSES:
                jar.writestr("io/github/lightman314/lightmanscurrency/" + name + ".class", b"fixture signature placeholder")
        raw = data.getvalue()
        mod = copy.deepcopy(self.lock["mods"][0])
        mod.update(size=len(raw), sha256=hashlib.sha256(raw).hexdigest(), sha512=hashlib.sha512(raw).hexdigest())
        return mod, raw

    def root_with_cache(self, directory):
        root = Path(directory)
        mod, raw = self.artifact()
        self.lock["mods"] = [mod]
        folder = root / "addon/.currency-test-libs"
        folder.mkdir(parents=True)
        (root / "addon/currency-test.lock.json").write_text(json.dumps(self.lock))
        (folder / fixture.FILENAME).write_bytes(raw)
        return root, folder

    def test_real_pin_keeps_exact_optional_artifact_and_native_limit(self):
        mod = fixture.validate_lock(self.lock)
        self.assertEqual("eab499cef7a837020e16ce61493ff07d15fd5b43e54e18a77bfa6c4ffcea05f4", mod["sha256"])
        self.assertEqual(8073221, mod["size"])
        self.assertEqual(214748364799999, self.lock["currency"]["nativeExactMaximum"])
        self.assertEqual("personal-bank-only", self.lock["currency"]["storage"])

    def test_platform_authority_and_activation_changes_fail_closed(self):
        for field, value in (("integrationAllowed", True), ("minecraft", "1.21"), ("schema", True),
                             ("sourceCommit", "main"), ("neoforge", "21.1.1")):
            changed = copy.deepcopy(self.lock); changed[field] = value
            with self.subTest(field=field), self.assertRaises(fixture.CurrencyFixtureError):
                fixture.validate_lock(changed)
        self.lock["currency"]["creditsPerBaseUnit"] = True
        with self.assertRaises(fixture.CurrencyFixtureError): fixture.validate_lock(self.lock)

    def test_filename_loader_and_fixed_chain_cannot_drift(self):
        for field, value in (("filename", "../../mods/money.jar"), ("loader", "forge"), ("modVersion", "latest")):
            changed = copy.deepcopy(self.lock); changed["mods"][0][field] = value
            with self.subTest(field=field), self.assertRaises(fixture.CurrencyFixtureError): fixture.validate_lock(changed)
        self.lock["currency"]["chain"] = "custom"
        with self.assertRaises(fixture.CurrencyFixtureError): fixture.validate_lock(self.lock)

    def test_download_and_redirects_only_accept_exact_https_published_path(self):
        expected = self.lock["mods"][0]["url"]
        self.assertEqual(expected, fixture.checked_url(expected))
        for url in (expected.replace("https:", "http:"), expected + "?key=x", expected + "#x",
                    expected.replace("cdn.modrinth.com", "cdn.modrinth.com.evil"),
                    expected.replace("cdn.modrinth.com", "user@cdn.modrinth.com"),
                    expected.replace(fixture.RELEASE, "different")):
            with self.subTest(url=url), self.assertRaises(fixture.CurrencyFixtureError): fixture.checked_url(url)
        with self.assertRaises(fixture.CurrencyFixtureError):
            fixture.PinnedRedirects().redirect_request(None, None, 302, "redirect", {}, "https://evil.example/file.jar")

    def test_tampered_bytes_are_rejected_before_native_inspection(self):
        mod, data = self.artifact()
        with self.assertRaisesRegex(fixture.CurrencyFixtureError, "byte verification"):
            fixture.verify_artifact(mod, data + b"tampered")

    def test_correct_hash_cannot_hide_wrong_native_identity_or_missing_api(self):
        for options in ({"identity": "other"}, {"missing_api": True}):
            mod, data = self.artifact(**options)
            with self.subTest(options=options), self.assertRaises(fixture.CurrencyFixtureError):
                fixture.verify_artifact(mod, data)

    def test_actual_dependency_floors_and_unknown_dependencies_are_checked(self):
        mod, data = self.artifact()
        report = fixture.verify_artifact(mod, data)
        self.assertFalse(report["nativeGameplayPassed"])
        with self.assertRaisesRegex(fixture.CurrencyFixtureError, "floor"):
            fixture.verify_artifact(mod, data, neoforge="21.1.196")
        mod, data = self.artifact(extra_dependency=True)
        with self.assertRaisesRegex(fixture.CurrencyFixtureError, "Unexpected required"):
            fixture.verify_artifact(mod, data)

    def test_range_boundaries_do_not_accept_adjacent_minecraft_release(self):
        self.assertTrue(fixture.version_in_range("1.21.1", "[1.21.1,1.21.2)"))
        self.assertFalse(fixture.version_in_range("1.21.2", "[1.21.1,1.21.2)"))
        self.assertFalse(fixture.version_in_range("1.21", "[1.21.1,1.21.2)"))
        with self.assertRaises(fixture.CurrencyFixtureError): fixture.version_in_range("latest", "[1,)")

    def test_cached_offline_fixture_only_writes_ignored_templates(self):
        with tempfile.TemporaryDirectory() as temp:
            root, folder = self.root_with_cache(temp)
            active = root / "config/lightmanscurrency-common.txt"
            active.parent.mkdir(); active.write_text("active config must remain unchanged")
            with patch("urllib.request.build_opener", side_effect=AssertionError("offline must not open network")):
                report = fixture.prepare(root, offline=True)
            self.assertEqual("active config must remain unchanged", active.read_text())
            self.assertFalse((root / "defaultconfigs").exists())
            self.assertFalse(report["integrationAllowed"])
            self.assertFalse(report["nativeGameplayPassed"])
            for name, content in fixture.templates().items():
                self.assertEqual(content, (folder / name).read_text())
                self.assertEqual(hashlib.sha256(content.encode()).hexdigest(), report["templateHashes"][name])

    def test_missing_offline_cache_and_unexpected_extra_jar_fail(self):
        with tempfile.TemporaryDirectory() as temp:
            root, folder = self.root_with_cache(temp)
            (folder / fixture.FILENAME).unlink()
            with self.assertRaisesRegex(fixture.CurrencyFixtureError, "Missing"): fixture.prepare(root, offline=True)
        with tempfile.TemporaryDirectory() as temp:
            root, folder = self.root_with_cache(temp)
            (folder / "other.jar").write_bytes(b"not authorized")
            with self.assertRaisesRegex(fixture.CurrencyFixtureError, "Unexpected"): fixture.prepare(root, offline=True)

    def test_fixture_output_symlinks_and_parent_traversal_are_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            root, folder = self.root_with_cache(temp)
            outside = root / "outside"; outside.mkdir()
            (folder / "config").symlink_to(outside, target_is_directory=True)
            with self.assertRaisesRegex(fixture.CurrencyFixtureError, "symlink"): fixture.prepare(root, offline=True)
            self.assertEqual([], list(outside.iterdir()))
            with self.assertRaisesRegex(fixture.CurrencyFixtureError, "escaped"):
                fixture.safe_output(folder, "../../outside/escape.txt")

    def test_native_config_syntax_disables_automatic_sources_and_preserves_coin_values(self):
        # LC's parser does not trim spaces before '='. TOML parsing here additionally catches malformed sections.
        self.assertTrue(all(" =" not in line for line in fixture.COMMON.splitlines() if "=" in line))
        config = tomllib.loads(fixture.COMMON)
        self.assertEqual({"canCraftCoinMint": False, "canMint": False, "canMelt": False}, config["crafting"]["coin_mint"])
        self.assertFalse(config["loot"]["entities"]["enabled"])
        self.assertFalse(config["loot"]["chests"]["enabled"])
        self.assertTrue(all(value is False for value in config["events"].values()))
        self.assertTrue(all(value is False for value in config["villagers"]["modification"].values()))
        self.assertEqual({"interest": 0.0, "forceInterest": False}, tomllib.loads(fixture.SERVER)["bank_accounts"])
        chain = fixture.coin_config()["Chains"][0]
        self.assertEqual("main", chain["chain"])
        self.assertEqual({"text": "{value} Credits"}, chain["displayFormat"])
        self.assertTrue(chain["CoreChain"][0]["baseUnit"])
        self.assertEqual([10] * 5, [entry["exchangeRate"] for entry in chain["CoreChain"][1:]])
        self.assertEqual(6, len(chain["SideChains"]))
        self.assertEqual("lightmanscurrency", tomllib.loads(fixture.BACKEND)["worldCurrency"]["backend"])


if __name__ == "__main__":
    unittest.main()
