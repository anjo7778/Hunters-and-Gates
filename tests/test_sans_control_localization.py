"""Keep new control text under the original closed localization validator."""
from pathlib import Path
import json,sys,tempfile,unittest
ROOT=Path(__file__).resolve().parents[1];sys.path.insert(0,str(ROOT/'tools'))
import verify_asset_library as assets

class SansControlLocalizationTests(unittest.TestCase):
    def setUp(self):
        work=Path.cwd()/'work';work.mkdir(exist_ok=True);self.temp=tempfile.TemporaryDirectory(dir=work);self.addCleanup(self.temp.cleanup);self.root=Path(self.temp.name).resolve()
        assert self.root.is_relative_to(work.resolve())
        for name in (assets.OSTEOFORGE_LANG,assets.PHASE6_LANGUAGE_KEYS,assets.FOOD_LANGUAGE_KEYS,assets.SANS_RANGED_LANGUAGE_KEYS,assets.AUTHORITY_LANGUAGE_KEYS,assets.SANS_PRESENTATION_LANGUAGE_KEYS):
            target=self.root/name;target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes((ROOT/name).read_bytes())
        self.host=self.root/'addon/src/main/java/com/huntersandgates/monarch/input/MonarchInputHost.java';self.host.parent.mkdir(parents=True,exist_ok=True);self.host.write_text('// Synthetic operational-source presence only.\n')
    def test_exact_native_control_table_is_accepted(self):self.assertEqual(assets.verify_osteoforge_language(self.root),(ROOT/assets.OSTEOFORGE_LANG).read_bytes())
    def test_missing_control_catalog_cannot_downgrade_an_operational_host(self):
        (self.root/assets.SANS_RANGED_LANGUAGE_KEYS).unlink()
        with self.assertRaises(ValueError):assets.verify_osteoforge_language(self.root)
    def test_added_unreviewed_control_key_is_rejected(self):
        path=self.root/assets.OSTEOFORGE_LANG;data=json.loads(path.read_text(encoding='utf-8'));data['key.huntersgates.monarch.unreviewed']='Unreviewed';path.write_text(json.dumps(data),encoding='utf-8')
        with self.assertRaises(ValueError):assets.verify_osteoforge_language(self.root)
    def test_changed_control_catalog_cannot_expand_the_allowlist(self):
        path=self.root/assets.SANS_RANGED_LANGUAGE_KEYS;data=json.loads(path.read_text(encoding='utf-8'));data['keys'].append('key.huntersgates.monarch.unreviewed');path.write_text(json.dumps(data),encoding='utf-8')
        with self.assertRaises(ValueError):assets.verify_osteoforge_language(self.root)
    def test_duplicate_control_translation_is_rejected(self):
        path=self.root/assets.OSTEOFORGE_LANG;data=path.read_text(encoding='utf-8');path.write_text(data.rstrip()[:-1]+',"key.categories.huntersgates.monarch":"Duplicate"}\n',encoding='utf-8')
        with self.assertRaises(ValueError):assets.verify_osteoforge_language(self.root)

    def test_missing_authority_catalog_cannot_downgrade_its_item(self):
        host=self.root/'addon/src/main/java/com/huntersandgates/equipment/AuthorityFragmentItem.java';host.parent.mkdir(parents=True,exist_ok=True);host.write_text('// Synthetic operational item presence only.\n')
        (self.root/assets.AUTHORITY_LANGUAGE_KEYS).unlink()
        with self.assertRaises(ValueError):assets.verify_osteoforge_language(self.root)
    def test_changed_authority_catalog_cannot_expand_the_allowlist(self):
        path=self.root/assets.AUTHORITY_LANGUAGE_KEYS;data=json.loads(path.read_text(encoding='utf-8'));data['keys'].append('item.huntersgates.unreviewed');path.write_text(json.dumps(data),encoding='utf-8')
        with self.assertRaises(ValueError):assets.verify_osteoforge_language(self.root)

if __name__=='__main__':unittest.main()
