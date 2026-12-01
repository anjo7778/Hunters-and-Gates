import hashlib
import io
import json
import unittest
import zipfile
from generate_slr_compat_pack import dimensions
import generate_epic_trails as trails


class EpicTrailTests(unittest.TestCase):
    def fixture(self,change=None):
        out=io.BytesIO()
        with zipfile.ZipFile(out,"w") as z:
            for m in trails.PALETTES:
                t={"color":[216,216,216],"begin_pos":[0.0,0.1,-0.1],"end_pos":[0.0,-0.05,-0.95],
                   "lifetime":4,"interpolations":5,"texture_path":"epicfight:textures/particle/swing_trail.png",
                   "particle_type":"epicfight:swing_trail"}
                value={"trail":t}
                if change and m=="iron":change(value)
                z.writestr(trails.skin_path(m),json.dumps(value))
        return zipfile.ZipFile(io.BytesIO(out.getvalue()))

    def test_preserves_native_semantics(self):
        with self.fixture() as z:specs=trails.original_specs(z)
        first,_=trails.catalog(specs);second,_=trails.catalog(specs)
        self.assertEqual(first,second)
        self.assertEqual(len(first),8)
        for m,rgb in trails.PALETTES.items():
            t=json.loads(first[trails.skin_path(m)])["trail"]
            self.assertEqual(t["color"],rgb)
            self.assertEqual(t["texture_path"],trails.texture_id(m))
            self.assertEqual((t["block_light"],t["sky_light"]),(15,15))
            for k in ("begin_pos","end_pos","lifetime","interpolations","particle_type"):
                self.assertEqual(t[k],specs[m]["native"][k])
            self.assertNotIn("start_time",t);self.assertNotIn("end_time",t)
            self.assertEqual(dimensions(first[trails.texture_path(m)]),(128,64))
        self.assertEqual(len({hashlib.sha256(first[trails.texture_path(m)]).hexdigest() for m in trails.PALETTES}),3)
        self.assertEqual({p for p in first if p.startswith("assets/")},
                         {trails.skin_path(m) for m in trails.PALETTES}|{trails.texture_path(m) for m in trails.PALETTES})

    def test_reject_unknown_native_shapes(self):
        for change in (lambda x:x.update(foo=3),lambda x:x["trail"].update(begin_pos=[0,0,0]),
                       lambda x:x["trail"].update(lifetime=99),lambda x:x["trail"].update(joint="Other"),
                       lambda x:x["trail"].update(particle_type="minecraft:flame")):
            with self.fixture(change) as z,self.assertRaises(ValueError):trails.original_specs(z)

    def test_mask_not_opaque_rectangle(self):
        for m in trails.PALETTES:
            pixels=[trails.mask_pixel(m,x,y) for x in range(128) for y in range(64)]
            self.assertTrue(all(r==g==b and 0<=a<=255 for r,g,b,a in pixels))
            self.assertLess(max(trails.mask_pixel(m,0,y)[3] for y in range(64)),20)
            self.assertGreater(max(p[3] for p in pixels),150)
            self.assertLess(max(trails.mask_pixel(m,x,63)[3] for x in range(128)),20)


if __name__=="__main__":unittest.main()
