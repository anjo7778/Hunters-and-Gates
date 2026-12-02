"""Dungeon assets stay distinct from the optional city palettes."""
import hashlib
import tempfile
import unittest
import zipfile
from pathlib import Path

import generate_city_packs as city
import generate_dungeon_pack as dungeon
from test_city_packs import pixels


class DungeonPackTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.files,cls.samples=dungeon.catalog()

    def test_exact_scope_and_no_city_collision(self):
        dungeon.check_catalog(self.files)
        self.assertEqual(len(self.files),42)
        self.assertEqual(len(self.samples),40)
        self.assertEqual(len(dungeon.MATERIALS),10)
        arch,road,_=city.catalog()
        self.assertEqual(set(self.files)&(set(arch)|set(road)),{"pack.mcmeta","pack.png"})
        bad=dict(self.files)
        bad["assets/minecraft/blockstates/obsidian.json"]=b"{}"
        with self.assertRaisesRegex(ValueError,"Unexpected"):
            dungeon.check_catalog(bad)

    def test_valid_opaque_materials_and_distinct_palettes(self):
        digests=set()
        for _,block,_,data in self.samples:
            image=pixels(data)
            self.assertEqual({p[3] for row in image for p in row},{255},block)
            self.assertGreater(len({p for row in image for p in row}),8,block)
            digests.add(hashlib.sha256(data).hexdigest())
        self.assertEqual(len(digests),40)
        omega=pixels(self.files["assets/minecraft/textures/block/crying_obsidian.png"])
        self.assertTrue(any(b>r+30 and r>g+30 for row in omega for r,g,b,a in row))
        frost=pixels(self.files["assets/minecraft/textures/block/blue_ice.png"])
        self.assertTrue(all(b>r for row in frost for r,g,b,a in row))

    def test_expanded_themes_retain_four_unique_materials_each(self):
        for theme in ("volcanic","forest","celestial","corrupted"):
            self.assertEqual(len(dungeon.MATERIALS[theme]),4)
        def image(name):
            return pixels(self.files["assets/minecraft/textures/block/"+name+".png"])
        basalt=image("smooth_basalt")
        self.assertTrue(any(r>g+15 for row in basalt for r,g,b,a in row))
        moss=image("moss_block")
        self.assertTrue(all(g>r and g>b for row in moss for r,g,b,a in row))
        gold=image("gold_block")
        self.assertTrue(all(r>g>b for row in gold for r,g,b,a in row))
        self.assertNotEqual(image("warped_wart_block"),image("nether_wart_block"))

    def test_deterministic_artifacts(self):
        with tempfile.TemporaryDirectory() as a,tempfile.TemporaryDirectory() as b:
            a,b=Path(a),Path(b)
            m=dungeon.build(a)
            self.assertEqual(m,dungeon.build(b))
            for file in a.iterdir():
                self.assertEqual(file.read_bytes(),(b/file.name).read_bytes())
            with zipfile.ZipFile(a/dungeon.PACK_NAME) as z:
                self.assertEqual(set(z.namelist()),set(m["pack"]["entries"]))
                for path,digest in m["pack"]["entries"].items():
                    self.assertEqual(hashlib.sha256(z.read(path)).hexdigest(),digest)
            self.assertEqual((a/"dungeon-material-gallery.html").read_text().count("<article>"),40)


if __name__=="__main__":
    unittest.main()
