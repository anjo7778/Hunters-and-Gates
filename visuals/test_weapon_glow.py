import json
import hashlib
import struct
import tempfile
import unittest
import zipfile
from pathlib import Path
import generate_equipment_pilot as gear
import generate_weapon_glow as weapon


class WeaponGlowTests(unittest.TestCase):
    def test_masks_exactly_cover_original_accents(self):
        for name,palette in gear.MATERIALS.items():
            count=0
            for x in range(64):
                for y in range(64):
                    mask=weapon.mask_pixel(name,x,y)
                    base=gear.sword_pixel(palette,x,y)
                    if base==gear.rgba(palette[2]):
                        self.assertEqual(mask,weapon.GLOW[name]+(255,))
                        count+=1
                    else:self.assertEqual(mask,gear.TRANSPARENT)
            self.assertGreater(count,15)
            self.assertLess(count,300)

    def test_only_three_models_and_six_textures(self):
        files,_=weapon.catalog()
        paths={weapon.model_path(m) for m in gear.MATERIALS}|{
            weapon.texture_path(m,l) for m in gear.MATERIALS for l in ("base","glow")}
        self.assertEqual(set(files),paths|{"pack.mcmeta","pack.png"})
        self.assertFalse(paths&gear.expected_paths())
        original,_=gear.catalog()
        for m in gear.MATERIALS:
            self.assertEqual(files[weapon.texture_path(m,"base")],original[gear.item_path(m,"sword")])
            for layer in ("base","glow"):
                self.assertEqual(struct.unpack(">II",files[weapon.texture_path(m,layer)][16:24]),(64,64))
            model=json.loads(files[weapon.model_path(m)])
            self.assertEqual(model["loader"],"neoforge:item_layers")
            self.assertEqual(model["parent"],"minecraft:item/handheld")
            self.assertEqual(model["neoforge_data"],{"layers":{"1":{"block_light":15,"sky_light":15,"ambient_occlusion":False}}})
            self.assertEqual(model["render_types"],{"minecraft:cutout":[0,1]})

    def test_reproducible_optional_pack(self):
        with tempfile.TemporaryDirectory() as a,tempfile.TemporaryDirectory() as b:
            first=weapon.build(a);second=weapon.build(b)
            self.assertEqual(first,second)
            self.assertFalse(first["default_enabled"])
            self.assertEqual((Path(a)/weapon.PACK).read_bytes(),(Path(b)/weapon.PACK).read_bytes())
            with zipfile.ZipFile(Path(a)/weapon.PACK) as z:
                self.assertIsNone(z.testzip())
                self.assertEqual(len(first["resources"]),9)
                for p,r in first["resources"].items():
                    self.assertEqual(hashlib.sha256(z.read(p)).hexdigest(),r["sha256"])


if __name__=="__main__":unittest.main()
