"""Original compatibility textures: native dimensions, pin refusal and strict scope."""
import io
import json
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


    def inventory_fixture(self,folder):
        root=Path(folder);jars=root/"addon/.runtime-libs";jars.mkdir(parents=True)
        extra=json.loads((compat.ROOT/"addon/dependencies.lock.json").read_text(encoding="utf-8"))
        foods=[dict(mod) for mod in extra["mods"] if mod.get("runtimeGroup")=="food"]
        self.assertEqual(9,len(foods))
        native={"projectID":compat.PROJECT_ID,"filename":compat.DONOR_FILENAME,"modId":"sololeveling"}
        for mod in [native,*foods]:
            stream=io.BytesIO()
            with zipfile.ZipFile(stream,"w") as archive:
                archive.writestr("assets/"+mod["modId"]+"/models/block/fixture.json","{}")
                archive.writestr("assets/"+mod["modId"]+"/textures/block/fixture.png",
                                 compat.render(compat.ART[0],32,32))
            data=stream.getvalue()
            mod.update(size=len(data),sha256=compat.digest(data))
            (jars/mod["filename"]).write_bytes(data)
        pack={"mods":[native],"external_runtime":[dict(foods[0])]}
        extra={"mods":foods}
        self.write_inventory_locks(root,pack,extra)
        return root,pack,extra

    @staticmethod
    def write_inventory_locks(root,pack,extra):
        (root/"pack.lock.json").write_text(json.dumps(pack),encoding="utf-8")
        (root/"addon/dependencies.lock.json").write_text(json.dumps(extra),encoding="utf-8")

    def test_inventory_keeps_all_modrinth_identities_and_verifies_actual_jar_bytes(self):
        with tempfile.TemporaryDirectory() as folder:
            root,pack,extra=self.inventory_fixture(folder)
            report=compat.inventory(root)
            self.assertEqual(10,len(report["mods"]))
            native=next(row for row in report["mods"] if row["project_id"]==compat.PROJECT_ID)
            self.assertEqual(["sololeveling"],native["namespaces"])
            for mod in extra["mods"]:
                row=next(row for row in report["mods"] if row.get("modrinth_project_id")==mod["modrinthProjectID"])
                self.assertIsNone(row["project_id"])
                self.assertEqual(mod["modrinthVersionID"],row["modrinth_version_id"])
                self.assertEqual(mod["sha256"],row["sha256"])
                self.assertEqual([mod["modId"]],row["namespaces"])
                self.assertEqual((1,1),(row["texture_count"],row["block_model_count"]))
            (root/"addon/.runtime-libs"/extra["mods"][-1]["filename"]).write_bytes(b"changed donor")
            with self.assertRaisesRegex(ValueError,"exact verified pin"):
                compat.inventory(root)

    def test_inventory_rejects_conflicting_namespaced_pin_and_missing_identity(self):
        with tempfile.TemporaryDirectory() as folder:
            root,pack,extra=self.inventory_fixture(folder)
            original=extra["mods"][0]["sha256"]
            extra["mods"][0]["sha256"]="0"*64
            self.write_inventory_locks(root,pack,extra)
            with self.assertRaisesRegex(ValueError,"Conflicting donor"):
                compat.inventory(root)
            extra["mods"][0]["sha256"]=original
            extra["mods"][-1].pop("modrinthProjectID")
            self.write_inventory_locks(root,pack,extra)
            with self.assertRaisesRegex(ValueError,"Invalid visual donor"):
                compat.inventory(root)


if __name__=="__main__":
    unittest.main()
