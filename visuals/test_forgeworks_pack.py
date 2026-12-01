import io
import json
import unittest
import zipfile

import generate_forgeworks_pack as forge
from generate_city_packs import png


class ForgeworksMaterialTests(unittest.TestCase):
    def fixture(self,missing=None,unbound=None,alpha=None,animated=None):
        stream=io.BytesIO()
        with zipfile.ZipFile(stream,"w") as z:
            for i,m in enumerate(forge.MATERIALS):
                name=m[0]
                if name!=missing:
                    data=forge.render(m,32,32)
                    if name==alpha:data=png([[(0,0,0,100)]*32 for _ in range(32)])
                    z.writestr(forge.PREFIX+name+".png",data)
                if name==animated:z.writestr(forge.PREFIX+name+".png.mcmeta","{}")
                if name!=unbound:
                    z.writestr("assets/slrforge/models/block/test_"+str(i)+".json",
                               json.dumps({"textures":{"side":"slrforge:block/"+name}}))
        return zipfile.ZipFile(io.BytesIO(stream.getvalue()))

    def test_exact_scope_dimensions_bindings_and_opacity(self):
        with self.fixture() as z:specs=forge.original_specs(z)
        files=forge.catalog(specs)
        self.assertEqual(set(files),set(specs)|{"pack.mcmeta","pack.png"})
        self.assertEqual(files,forge.catalog(specs))
        self.assertEqual(len(specs),4)
        for path,record in specs.items():
            self.assertEqual(record["dimensions"],[32,32])
            self.assertTrue(record["model_bindings"])
            self.assertTrue(forge.opaque(files[path]))
        with self.assertRaisesRegex(ValueError,"Unexpected"):
            forge.catalog(dict(specs,extra={}))

    def test_unapproved_source_is_refused(self):
        name=forge.MATERIALS[0][0]
        for kwargs,message in (({"missing":name},"Missing"),({"unbound":name},"No conventional"),
                               ({"alpha":name},"Nonopaque"),({"animated":name},"Animated")):
            with self.subTest(kwargs=kwargs),self.fixture(**kwargs) as z,self.assertRaisesRegex(ValueError,message):
                forge.original_specs(z)

    def test_original_master_is_distinct(self):
        self.assertEqual(len({forge.digest(forge.render(m,64,64)) for m in forge.MATERIALS}),4)


if __name__=="__main__":unittest.main()
