import hashlib
import json
import struct
import tempfile
import unittest
import zipfile
from pathlib import Path
import generate_equipment_pilot as gear


class EquipmentPilotTest(unittest.TestCase):
    def test_original_scope_and_dimensions(self):
        files,_=gear.catalog()
        self.assertEqual(set(files),gear.expected_paths()|{"pack.mcmeta","pack.png"})
        self.assertEqual(len(gear.expected_paths()),21)
        self.assertEqual(len({hashlib.sha256(files[p]).hexdigest() for p in gear.expected_paths()}),21)
        for path in gear.expected_paths():
            expected=(128,64) if "/models/armor/" in path else (64,64)
            self.assertEqual(struct.unpack(">II",files[path][16:24]),expected)
            self.assertEqual(files[path][24:29],bytes([8,6,0,0,0]))
        self.assertEqual(json.loads(files["pack.mcmeta"])["pack"]["pack_format"],34)

    def test_uv_coverage_and_clear_face(self):
        for palette in gear.MATERIALS.values():
            for x,y in [(24,25),(24,30),(125,63),(70,4),(60,16)]:
                self.assertEqual(gear.armor_pixel(palette,1,x,y),gear.TRANSPARENT)
            # Helmet crown, chest front, shoulder front, boot front, leggings.
            for layer,x,y in [(1,20,5),(1,48,48),(1,92,43),(1,12,59),(2,48,42),(2,12,49)]:
                self.assertEqual(gear.armor_pixel(palette,layer,x,y)[3],255)
            self.assertEqual(gear.armor_pixel(palette,2,22,8),gear.TRANSPARENT)
            for layer in (1,2):
                pixels=[gear.armor_pixel(palette,layer,x,y) for x in range(128) for y in range(64)]
                self.assertTrue(all(p[3] in (0,255) for p in pixels))
                self.assertTrue(.1<sum(p[3]==255 for p in pixels)/len(pixels)<.8)

    def test_item_cutouts_and_grip(self):
        for palette in gear.MATERIALS.values():
            for piece in gear.PIECES:
                fn=gear.sword_pixel if piece=="sword" else lambda p,x,y:gear.icon_pixel(p,piece,x,y)
                pixels=[fn(palette,x,y) for x in range(64) for y in range(64)]
                coverage=sum(p[3]==255 for p in pixels)/len(pixels)
                self.assertTrue(.06<coverage<.65,(piece,coverage))
                for x,y in ((0,0),(63,63),(0,63),(63,0)):
                    self.assertEqual(fn(palette,x,y),gear.TRANSPARENT)
            for x,y in ((12,52),(21,43),(40,24),(53,11)):
                self.assertEqual(gear.sword_pixel(palette,x,y)[3],255)

    def test_deterministic_optional_archive(self):
        with tempfile.TemporaryDirectory() as a,tempfile.TemporaryDirectory() as b:
            first=gear.build(a);second=gear.build(b)
            self.assertEqual(first,second)
            self.assertFalse(first["default_enabled"])
            self.assertEqual((Path(a)/gear.PACK).read_bytes(),(Path(b)/gear.PACK).read_bytes())
            with zipfile.ZipFile(Path(a)/gear.PACK) as z:
                self.assertIsNone(z.testzip())
                self.assertEqual(set(z.namelist()),gear.expected_paths()|{"pack.mcmeta","pack.png"})
                self.assertTrue(all("/textures/" in n for n in z.namelist() if n.startswith("assets/")))
                for p,record in first["resources"].items():
                    self.assertEqual(hashlib.sha256(z.read(p)).hexdigest(),record["sha256"])


if __name__=="__main__":unittest.main()
