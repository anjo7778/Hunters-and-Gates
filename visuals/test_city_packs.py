"""Independent optional city packs: exact scope, transparency, models and determinism."""
import hashlib
import json
import tempfile
import unittest
import zipfile
import zlib
import struct
from pathlib import Path

import generate_city_packs as city


def pixels(data):
    pos=8
    idat=[]
    while pos<len(data):
        n=struct.unpack(">I",data[pos:pos+4])[0]
        kind=data[pos+4:pos+8]
        chunk=data[pos+8:pos+8+n]
        if zlib.crc32(kind+chunk)!=struct.unpack(">I",data[pos+8+n:pos+12+n])[0]:
            raise AssertionError("Bad PNG chunk")
        if kind==b"IDAT":idat.append(chunk)
        pos+=12+n
    raw=zlib.decompress(b"".join(idat))
    stride=city.SIZE*4+1
    assert len(raw)==city.SIZE*stride
    result=[]
    for y in range(city.SIZE):
        row=raw[y*stride:(y+1)*stride]
        assert row[0]==0
        result.append([tuple(row[i:i+4]) for i in range(1,stride,4)])
    return result


class CityPackTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.arch,cls.road,cls.samples=city.catalog()

    def test_exact_scope_and_models(self):
        city.check_catalog(self.arch,self.road)
        self.assertEqual(len(self.arch),23)
        self.assertEqual(len(self.road),11)
        self.assertEqual(len(self.samples),26)
        self.assertEqual(set(self.arch)&set(self.road),{"pack.mcmeta","pack.png"})
        for path in self.road:
            if path.endswith(".json"):
                model=json.loads(self.road[path])
                self.assertEqual(model["parent"],"minecraft:block/cube_bottom_top")
                self.assertEqual(model["textures"]["side"],"minecraft:block/black_concrete")
                self.assertEqual(model["textures"]["bottom"],"minecraft:block/black_concrete")
        bad=dict(self.road)
        bad["assets/minecraft/blockstates/stone.json"]=b"{}"
        with self.assertRaisesRegex(ValueError,"Unexpected"):
            city.check_catalog(self.arch,bad)

    def test_opaque_blocks_and_clear_windows(self):
        for files in (self.arch,self.road):
            for path,data in files.items():
                if not path.endswith(".png"):continue
                image=pixels(data)
                alpha=[p[3] for row in image for p in row]
                if path.endswith(("/glass.png","/glass_pane_top.png")):
                    self.assertEqual(set(alpha),{0,255})
                    self.assertGreater(alpha.count(0),len(alpha)//2)
                elif path.endswith("/gray_stained_glass.png"):
                    self.assertEqual(set(alpha),{66,148,220})
                    self.assertGreater(alpha.count(66),len(alpha)*.75)
                elif path.endswith("/gray_stained_glass_pane_top.png"):
                    self.assertEqual(set(alpha),{0,180})
                    self.assertGreater(alpha.count(0),len(alpha)//2)
                else:
                    self.assertEqual(set(alpha),{255})
        glass=pixels(self.arch["assets/minecraft/textures/block/glass.png"])
        self.assertEqual(glass[32][32][3],0)
        self.assertEqual(glass[0][0][3],255)

    def test_interior_surfaces_and_tinted_glass(self):
        def image(name):
            return pixels(self.arch["assets/minecraft/textures/block/"+name+".png"])
        metal=image("iron_block")
        self.assertLess(metal[0][31][0],metal[32][31][0])
        ceiling=image("quartz_block_top")
        self.assertEqual(ceiling,image("quartz_block_bottom"))
        self.assertLess(ceiling[32][15][0],ceiling[40][15][0])
        light=image("sea_lantern")
        self.assertGreater(light[32][32][0],light[0][32][0]+60)
        smoke=image("gray_stained_glass")
        self.assertEqual(smoke[32][32][3],66)
        self.assertGreater(smoke[0][32][3],smoke[32][32][3])
        self.assertNotEqual(image("polished_diorite"),image("polished_andesite"))

    def test_road_marking_layout_and_asphalt_match(self):
        base=pixels(self.road["assets/minecraft/textures/block/black_concrete.png"])
        for block,(_,kind) in city.ROADS.items():
            rows=pixels(self.road["assets/huntersgates_city/textures/block/"+kind+".png"])
            self.assertEqual(rows[0][0],base[0][0])
            self.assertEqual(rows[63][63],base[63][63])
            changed=sum(rows[y][x]!=base[y][x] for y in range(city.SIZE) for x in range(city.SIZE))
            self.assertGreater(changed,100)
            self.assertLess(changed,city.SIZE*city.SIZE//2)
        solid=pixels(self.road["assets/huntersgates_city/textures/block/white_line.png"])
        self.assertGreater(solid[0][31][0],150)
        self.assertGreater(solid[63][31][0],150)
        dashed=pixels(self.road["assets/huntersgates_city/textures/block/yellow_dash.png"])
        self.assertEqual(dashed[0][31],base[0][31])
        self.assertGreater(dashed[31][31][0],150)

    def test_artifacts_repeat_and_manifest_matches(self):
        with tempfile.TemporaryDirectory() as first,tempfile.TemporaryDirectory() as second:
            a,b=Path(first),Path(second)
            manifest=city.build(a)
            self.assertEqual(manifest,city.build(b))
            for file in a.iterdir():
                self.assertEqual(file.read_bytes(),(b/file.name).read_bytes())
            for name,record in manifest["packs"].items():
                self.assertEqual(hashlib.sha256((a/name).read_bytes()).hexdigest(),record["sha256"])
                with zipfile.ZipFile(a/name) as archive:
                    self.assertEqual(set(archive.namelist()),set(record["entries"]))
                    for path,digest in record["entries"].items():
                        self.assertEqual(hashlib.sha256(archive.read(path)).hexdigest(),digest)
            self.assertEqual((a/"city-material-gallery.html").read_text().count("<article>"),26)


if __name__=="__main__":
    unittest.main()
