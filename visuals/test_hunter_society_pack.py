import io
import json
import unittest
import zipfile

import generate_hunter_society_pack as society
from generate_city_packs import png


class HunterSocietyMaterialsTests(unittest.TestCase):
    def fixture(self,change=None):
        data=png([[(45,48,52,255)]*16 for _ in range(16)])
        sha=society.digest(data)
        protected={name:sha for name in society.PROTECTED}
        model={"textures":{str(i):"hunter_society:block/computer/"+stem for i,stem in
                         enumerate(("clavier","souris","ecran","bras","supp","connect"))},
               "elements":[{"faces":{face:{"texture":"#"+str(i),"uv":[0,0,16,16]}
                                    for face in ("north","south","east","west","up","down")}}
                           for i in range(6)]}
        model["textures"]["particle"]=model["textures"]["0"]
        if change=="binding":model["textures"]["3"]=model["textures"]["2"]
        if change=="uv":model["elements"][3]["faces"]["north"]["uv"]=[0,0,17,16]
        stream=io.BytesIO()
        with zipfile.ZipFile(stream,"w") as z:
            z.writestr(society.MODEL,json.dumps(model))
            for stem in list(society.BINDINGS)+list(protected):
                if change=="missing" and stem=="bras":continue
                z.writestr(society.PREFIX+stem+".png",data if not(change=="protected" and stem=="ecran") else data+b"changed")
                if change=="animated" and stem=="connect":
                    z.writestr(society.PREFIX+stem+".png.mcmeta","{}")
        return zipfile.ZipFile(io.BytesIO(stream.getvalue())),sha,protected

    def test_only_three_shared_opaque_mounts(self):
        archive,sha,protected=self.fixture()
        with archive:specs=society.original_specs(archive,sha,protected)
        files=society.catalog(specs)
        self.assertEqual(set(files),set(specs)|{"pack.mcmeta","pack.png"})
        self.assertEqual(len({society.digest(files[p]) for p in specs}),1)
        for p in specs:
            self.assertEqual(society.dimensions(files[p]),(16,16))
            self.assertTrue(society.opaque(files[p]))
        self.assertFalse(any(society.PREFIX+stem+".png" in files for stem in protected))
        society.check()

    def test_changed_protected_art_model_or_metadata_refused(self):
        for change in ("binding","uv","missing","protected","animated"):
            archive,sha,protected=self.fixture(change)
            with self.subTest(change=change),archive,self.assertRaises(ValueError):
                society.original_specs(archive,sha,protected)


if __name__=="__main__":unittest.main()
