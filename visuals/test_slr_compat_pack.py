"""Original compatibility textures: native dimensions, pin refusal and strict scope."""
import io
import tempfile
import unittest
import zipfile
from pathlib import Path

import generate_slr_compat_pack as compat


class SlrCompatibilityTests(unittest.TestCase):
    def archive(self, missing=None, animated=None):
        stream=io.BytesIO()
        with zipfile.ZipFile(stream,"w") as z:
            for i,a in enumerate(compat.ART):
                path=compat.PREFIX+a["stem"]+".png"
                if path==missing:continue
                z.writestr(path,compat.render(a,32+i*8,48))
                if path==animated:z.writestr(path+".mcmeta",'{"animation":{}}')
        return zipfile.ZipFile(io.BytesIO(stream.getvalue()))

    def test_exact_paths_and_dimensions(self):
        with self.archive() as z:
            specs=compat.original_specs(z)
        files=compat.catalog(specs)
        self.assertEqual(set(files),set(specs)|{"pack.mcmeta","pack.png"})
        self.assertEqual(len(specs),6)
        self.assertEqual(len({compat.digest(files[p]) for p in specs}),6)
        for p,record in specs.items():
            self.assertEqual(list(compat.dimensions(files[p])),record["dimensions"])
        self.assertEqual(files,compat.catalog(specs))
        with self.assertRaisesRegex(ValueError,"Unexpected"):
            compat.catalog(dict(specs,**{"assets/foreign/icon.png":{"dimensions":[32,32]}}))

    def test_unreviewed_or_animated_target_refused(self):
        path=compat.PREFIX+compat.ART[0]["stem"]+".png"
        with self.archive(missing=path) as z,self.assertRaisesRegex(ValueError,"Missing"):
            compat.original_specs(z)
        with self.archive(animated=path) as z,self.assertRaisesRegex(ValueError,"Animated"):
            compat.original_specs(z)

    def test_wrong_donor_pin_refused(self):
        with tempfile.TemporaryDirectory() as folder:
            jar=Path(folder)/compat.DONOR_FILENAME
            jar.write_bytes(b"unrelated jar")
            with self.assertRaisesRegex(ValueError,"exact verified pin"):
                compat.verify_pin(jar,compat.DONOR_SIZE,compat.DONOR_HASH)

    def test_bad_image_header_and_size_refused(self):
        with self.assertRaisesRegex(ValueError,"Invalid native PNG"):
            compat.dimensions(b"not a png")
        with self.assertRaisesRegex(ValueError,"Unsupported"):
            compat.dimensions(compat.render(compat.ART[0],8,8))


if __name__=="__main__":
    unittest.main()
