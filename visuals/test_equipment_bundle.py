import tempfile
import unittest
from pathlib import Path
import generate_equipment_pilot as gear
import generate_equipment_glow as armor
import generate_weapon_glow as weapon
import generate_epic_trails as trails
import index_equipment_bundle as bundle
from generate_city_packs import write_zip


class EquipmentBundleTest(unittest.TestCase):
    def fixture(self,root):
        spec={"begin_pos":[0,0.1,-0.1],"end_pos":[0,-0.05,-0.95],"color":[216,216,216],
              "lifetime":4,"interpolations":5,"particle_type":"epicfight:swing_trail",
              "texture_path":"epicfight:textures/particle/swing_trail.png"}
        configs={m:{"native":spec} for m in trails.PALETTES}
        for mod,files in ((gear,gear.catalog()[0]),(armor,armor.catalog()[0]),
                          (weapon,weapon.catalog()[0]),(trails,trails.catalog(configs)[0])):
            write_zip(root/mod.PACK,files)

    def test_four_pack_exact_scope_and_reproducibility(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);self.fixture(root)
            receipt=bundle.index(root)
            self.assertEqual(receipt["resource_count"],42)
            self.assertEqual([p["resource_count"] for p in receipt["packs"]],[21,6,9,6])
            self.assertTrue(all(p["optional"] and not p["default_enabled"] for p in receipt["packs"]))
            self.assertIn(gear.PACK,receipt["packs"][1]["requires"])
            all_paths=[path for p in receipt["packs"] for path in p["resources"]]
            self.assertEqual(len(all_paths),len(set(all_paths)))
            first=bundle.write_index(root).read_bytes()
            self.assertEqual(first,bundle.write_index(root).read_bytes())

    def test_reject_extra_or_missing_pack_and_unreviewed_asset(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);self.fixture(root)
            (root/"HG-Unreviewed.zip").write_bytes(b"invalid")
            with self.assertRaises(ValueError):bundle.index(root)
            (root/"HG-Unreviewed.zip").unlink()
            (root/gear.PACK).unlink()
            with self.assertRaises(ValueError):bundle.index(root)
            self.fixture(root)
            files=gear.catalog()[0];files["assets/minecraft/textures/item/extra.png"]=files["pack.png"]
            write_zip(root/gear.PACK,files)
            with self.assertRaises(ValueError):bundle.index(root)


if __name__=="__main__":unittest.main()
