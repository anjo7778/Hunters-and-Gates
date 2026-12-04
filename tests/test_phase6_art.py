import hashlib
import importlib.util
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("voxel", ROOT/"tools/convert_phase6_voxel_weapons.py")
voxel=importlib.util.module_from_spec(spec)
spec.loader.exec_module(voxel)

class Phase6ArtTests(unittest.TestCase):
    def test_actual_imports_and_resource_models(self):
        manifest=json.loads((ROOT/"asset-library/phase6-art.json").read_text())
        self.assertEqual(len(manifest["assets"]),68)
        for item in manifest["assets"]:
            p=ROOT/item["path"]
            raw=p.read_bytes()
            self.assertEqual(hashlib.sha256(raw).hexdigest(),item["sha256"])
            self.assertTrue(item["license_verified"])
            self.assertEqual(item["license"],"MIT" if item["source"]=="Cleannrooster Assets" else "CC0-1.0")
            if p.suffix==".png":
                self.assertEqual(raw[:8],b"\x89PNG\r\n\x1a\n")
                size=128 if p.stem=="voxel_palette" else 32
                self.assertEqual(int.from_bytes(raw[16:20],"big"),item.get("width",size))
                self.assertEqual(int.from_bytes(raw[20:24],"big"),item.get("height",size))
        for item in manifest["generated_definitions"]:
            self.assertEqual(hashlib.sha256((ROOT/item["path"]).read_bytes()).hexdigest(),item["sha256"])

    def test_new_blade_components_have_exact_first_party_resource_records(self):
        manifest=json.loads((ROOT/"asset-library/phase6-art.json").read_text())
        definitions={item["path"]:item for item in manifest["generated_definitions"]}
        prefix="addon/src/main/resources/assets/huntersgates/"
        translations=json.loads((ROOT/(prefix+"lang/en_us.json")).read_text())
        for kind,texture in (("sword","iron_ingot"),("dagger","flint")):
            item="argentite_"+kind+"_blade"
            path=prefix+"models/item/"+item+".json"
            raw=(ROOT/path).read_bytes()
            self.assertEqual(definitions[path]["sha256"],hashlib.sha256(raw).hexdigest())
            self.assertEqual(json.loads(raw),{
                "parent":"minecraft:item/generated",
                "textures":{"layer0":"minecraft:item/"+texture}})
            self.assertEqual(translations["item.huntersgates."+item],"Argentite "+kind.title()+" Blade")
        # The combined city/equipment tree has one shared first-party
        # language asset. Keep the hash check and require exactly one
        # provenance record rather than duplicate an asset across manifests.
        self.assert_language_record(ROOT, manifest, prefix+"lang/en_us.json")

    def assert_language_record(self, root, phase6, path):
        library=json.loads((root/"asset-library/manifest.json").read_text())
        generated=[entry for entry in phase6["generated_definitions"] if entry["path"]==path]
        tracked=[entry for entry in library["assets"] if entry["path"]==path]
        self.assertEqual(len(generated)+len(tracked),1,"The language asset requires one unique provenance record")
        if tracked:
            record=tracked[0]
            self.assertEqual(record["source"],"Hunters & Gates original appearance localization")
            self.assertIn("Hunters & Gates original smartphone resources"," ".join(record.get("modifications",[])))
            self.assertEqual(record["license"],"PROJECT-ORIGINAL")
            self.assertIs(record["license_verified"],True)
            self.assertEqual(record["author"],"Hunters & Gates project")
            self.assertIn("Phase 6 equipment translations",record["purpose"])
        else:
            record=generated[0]
            self.assertEqual(record["provenance"],"First-party Phase 6 Minecraft model, blockstate or translation definition")
        self.assertEqual(record["sha256"],hashlib.sha256((root/path).read_bytes()).hexdigest())

    def test_shared_language_record_rejects_missing_duplicate_changed_and_unlicensed_assets(self):
        import tempfile
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            (root/"asset-library").mkdir()
            path="addon/src/main/resources/assets/huntersgates/lang/en_us.json"
            actual=root/path
            actual.parent.mkdir(parents=True)
            actual.write_bytes(b'{"item.huntersgates.argentite_sword_blade":"Argentite Sword Blade"}')
            digest=hashlib.sha256(actual.read_bytes()).hexdigest()
            generated={"path":path,"sha256":digest,
                       "provenance":"First-party Phase 6 Minecraft model, blockstate or translation definition"}
            shared={"path":path,"sha256":digest,"source":"Hunters & Gates original appearance localization",
                    "license":"PROJECT-ORIGINAL","license_verified":True,"author":"Hunters & Gates project",
                    "modifications":["Integrated original provenance: Hunters & Gates original appearance localization; Hunters & Gates original smartphone resources."],
                    "purpose":"Includes the Phase 6 equipment translations."}
            def verify(records, definitions):
                (root/"asset-library/manifest.json").write_text(json.dumps({"assets":records}))
                self.assert_language_record(root,{"generated_definitions":definitions},path)
            verify([], [generated])
            verify([shared], [])
            for records,definitions in (([],[]),([shared],[generated]),([shared,shared],[]),
                                        ([],[generated,generated]),([dict(shared,license_verified=False)],[]),
                                        ([dict(shared,sha256="0"*64)],[]),([dict(shared,source="Other")],[]),
                                        ([dict(shared,modifications=[])],[])):
                with self.subTest(records=records,definitions=definitions),self.assertRaises(AssertionError):
                    verify(records,definitions)
            actual.write_text("{}")
            with self.assertRaises(AssertionError):
                verify([shared],[])

    def test_baked_weapon_geometry_reproduces_source_face_records(self):
        catalog=json.loads((ROOT/"asset-library/phase6-weapon-faces.json").read_text())
        self.assertEqual({e["id"]:e["face_count"] for e in catalog["entries"]},
                         {"argentite_sword":127,"argentite_dagger":84,"adamantite_greatsword":174,"orichalcum_runeblade":157})
        for e in catalog["entries"]:
            path=ROOT/"addon/src/main/resources/assets/huntersgates/models/item"/(e["id"]+".json")
            model=json.loads(path.read_text())
            self.assertEqual(model["elements"],voxel.elements(e))
            for part in model["elements"]:
                self.assertEqual(len(part["faces"]),1)
                self.assertTrue(all(-16<=a<b<=32 for a,b in zip(part["from"],part["to"])))
