"""Keep authored HUD/audio labels closed without relaxing existing text bounds."""
from pathlib import Path
import hashlib
import json
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_asset_library as assets


class SansPresentationLocalizationTests(unittest.TestCase):
    def setUp(self):
        work = ROOT / "work"
        work.mkdir(exist_ok=True)
        self.temp = tempfile.TemporaryDirectory(prefix="sans-presentation-language-", dir=work)
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()
        for name in (assets.OSTEOFORGE_LANG, assets.PHASE6_LANGUAGE_KEYS, assets.FOOD_LANGUAGE_KEYS,
                     assets.SANS_RANGED_LANGUAGE_KEYS, assets.AUTHORITY_LANGUAGE_KEYS, assets.SANS_PRESENTATION_LANGUAGE_KEYS):
            target = self.root / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes((ROOT / name).read_bytes())
        self.target = self.root / assets.OSTEOFORGE_LANG
        self.original = self.target.read_bytes()
        self.values = json.loads(self.original)
        self.catalog = self.root / assets.SANS_PRESENTATION_LANGUAGE_KEYS
        self.keys = set(json.loads(self.catalog.read_bytes())["keys"])
        self.hosts = [self.root / "addon/src/main/java/com/huntersandgates/families/sans/client/ranged" / name
                      for name in ("RangedHudClient.java", "RangedPresentationSettingsScreen.java")]
        for host in self.hosts:
            host.parent.mkdir(parents=True, exist_ok=True)
            host.write_text("// Synthetic operational UI presence only.\n", encoding="utf-8")

    def write(self, values):
        self.target.write_text(json.dumps(values, ensure_ascii=False), encoding="utf-8")

    def test_original_combined_table_has_102_disjoint_presentation_keys(self):
        self.assertEqual(assets.verify_osteoforge_language(self.root), self.original)
        # Preserve the original 102 labels and the idle preference.
        extra={"hud.huntersgates.sans.value.partial_required":"Partial Authority needed",
               "hud.huntersgates.sans.hall_status":"Hall %s","hud.huntersgates.sans.gate_status":"Gate %s"}
        self.assertEqual({key:self.values[key] for key in extra},extra)
        idle = "gui.huntersgates.sans.presentation.auto_hide"
        original = self.keys - {idle} - set(extra)
        self.assertEqual(len(original), 102)
        self.assertEqual(hashlib.sha256("\n".join(sorted(original)).encode()).hexdigest(),
                         "2258aaf26b76bc945a7d624dbaeb08e9f2e98e15ca9ae63a8a1573f00a3381c4")
        self.assertEqual(self.keys, original | {idle} | set(extra))
        self.assertEqual(len(json.loads(self.catalog.read_bytes())["keys"]), 106)
        self.assertEqual(self.values[idle], "Hide when idle")
        old = set(assets.OSTEOFORGE_KEYS)
        for name in (assets.PHASE6_LANGUAGE_KEYS, assets.FOOD_LANGUAGE_KEYS,
                     assets.SANS_RANGED_LANGUAGE_KEYS, assets.AUTHORITY_LANGUAGE_KEYS):
            old.update(json.loads((ROOT / name).read_bytes())["keys"])
        self.assertEqual(len(old), 696)
        self.assertTrue(self.keys.isdisjoint(old))
        self.assertEqual(set(self.values), old | self.keys)
        self.assertEqual(hashlib.sha256(self.catalog.read_bytes()).hexdigest(), assets.SANS_PRESENTATION_LANGUAGE_KEYS_SHA256)

    def test_missing_new_or_original_keys_are_rejected(self):
        for key in ("gui.huntersgates.sans.presentation.auto_hide", "hud.huntersgates.sans.title", "gui.huntersgates.sans.presentation.file",
                    "key.huntersgates.monarch.position_1", "key.huntersgates.sans_menu"):
            with self.subTest(key=key):
                self.write({k: v for k, v in self.values.items() if k != key})
                with self.assertRaisesRegex(ValueError, "keys or values"):
                    assets.verify_osteoforge_language(self.root)

    def test_new_keys_under_the_same_hud_prefix_are_not_implicitly_admitted(self):
        self.write(dict(self.values, **{"hud.huntersgates.sans.unreviewed": "Unreviewed"}))
        with self.assertRaisesRegex(ValueError, "keys or values"):
            assets.verify_osteoforge_language(self.root)

    def test_catalog_changes_cannot_expand_the_closed_set(self):
        data = json.loads(self.catalog.read_bytes())
        data["keys"].append("hud.huntersgates.sans.unreviewed")
        self.catalog.write_text(json.dumps(data), encoding="utf-8")
        self.write(dict(self.values, **{"hud.huntersgates.sans.unreviewed": "Unreviewed"}))
        with self.assertRaisesRegex(ValueError, "Sans presentation localization key catalog integrity"):
            assets.verify_osteoforge_language(self.root)

    def test_catalog_and_label_deletion_cannot_downgrade_either_operational_ui(self):
        self.catalog.unlink()
        self.write({k: v for k, v in self.values.items() if k not in self.keys})
        with self.assertRaisesRegex(ValueError, "Missing, linked or oversized art"):
            assets.verify_osteoforge_language(self.root)
        self.hosts[0].unlink()
        with self.assertRaisesRegex(ValueError, "Missing, linked or oversized art"):
            assets.verify_osteoforge_language(self.root)
        # The preserved earlier table remains valid when the new UI is absent.
        self.hosts[1].unlink()
        assets.verify_osteoforge_language(self.root)

    def test_duplicate_presentation_key_is_rejected(self):
        raw = self.original.decode("utf-8").rstrip()[:-1] + ',"hud.huntersgates.sans.title":"Duplicate"}\n'
        self.target.write_text(raw, encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            assets.verify_osteoforge_language(self.root)

    def test_new_text_keeps_256_character_bound_and_native_text_keeps_128(self):
        for key, bound in (("hud.huntersgates.sans.title", 256), ("key.huntersgates.sans_menu", 128)):
            with self.subTest(key=key):
                self.write(dict(self.values, **{key: "x" * bound}))
                assets.verify_osteoforge_language(self.root)
                for value in ("x" * (bound + 1), "\n", " ", 1, ["text"]):
                    self.write(dict(self.values, **{key: value}))
                    with self.assertRaisesRegex(ValueError, "keys or values"):
                        assets.verify_osteoforge_language(self.root)

    def test_combined_file_limit_is_still_65536_bytes(self):
        self.assertLess(len(self.original), 65536)
        self.target.write_bytes(self.original + b" " * (65536 - len(self.original)))
        assets.verify_osteoforge_language(self.root)
        self.target.write_bytes(self.target.read_bytes() + b" ")
        with self.assertRaisesRegex(ValueError, "Oversized Osteoforge localization"):
            assets.verify_osteoforge_language(self.root)


if __name__ == "__main__":
    unittest.main()
