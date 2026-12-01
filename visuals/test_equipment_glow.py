import hashlib
import struct
import tempfile
import unittest
import zipfile
from pathlib import Path
import generate_equipment_pilot as gear
import generate_equipment_glow as glow


class EquipmentGlowTest(unittest.TestCase):
    def test_exact_original_accent_coverage(self):
        for material,palette in gear.MATERIALS.items():
            for layer in (1,2):
                count=0
                for x in range(128):
                    for y in range(64):
                        base=gear.armor_pixel(palette,layer,x,y)
                        mask=glow.mask_pixel(material,layer,x,y)
                        if base==gear.rgba(palette[2]):
                            self.assertEqual(mask,glow.GLOW[material]+(255,))
                            count+=1
                        else:
                            self.assertEqual(mask,gear.TRANSPARENT)
                self.assertGreater(count,20)
                self.assertLess(count,500)

    def test_mask_scope_and_dimensions(self):
        files,_=glow.catalog()
        paths={glow.mask_path(m,l) for m in gear.MATERIALS for l in (1,2)}
        self.assertEqual(set(files),paths|{"pack.mcmeta","pack.png"})
        self.assertFalse(paths&gear.expected_paths())
        self.assertEqual(len({hashlib.sha256(files[p]).hexdigest() for p in paths}),6)
        for path in paths:
            self.assertEqual(struct.unpack(">II",files[path][16:24]),(128,64))
            self.assertEqual(files[path][24:29],bytes([8,6,0,0,0]))

    def test_reproducible_independent_optional_zip(self):
        with tempfile.TemporaryDirectory() as a,tempfile.TemporaryDirectory() as b:
            first=glow.build(a);second=glow.build(b)
            self.assertEqual(first,second)
            self.assertFalse(first["default_enabled"])
            self.assertIn(gear.PACK,first["requires"])
            self.assertEqual((Path(a)/glow.PACK).read_bytes(),(Path(b)/glow.PACK).read_bytes())
            with zipfile.ZipFile(Path(a)/glow.PACK) as archive:
                self.assertIsNone(archive.testzip())
                self.assertEqual(set(archive.namelist()),set(first["resources"])|{"pack.mcmeta","pack.png"})
                for path,r in first["resources"].items():
                    self.assertEqual(hashlib.sha256(archive.read(path)).hexdigest(),r["sha256"])
                    self.assertIn(r["base_texture"],gear.expected_paths())


if __name__=="__main__":unittest.main()
