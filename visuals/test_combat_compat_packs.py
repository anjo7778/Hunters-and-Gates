import io
import json
import tempfile
import unittest
import zipfile
from pathlib import Path

import generate_combat_compat_packs as combat


class CombatSkillArtworkTests(unittest.TestCase):
    def archive(self,ns,missing=None,animated=None,duplicate=None):
        stream=io.BytesIO()
        with zipfile.ZipFile(stream,"w") as z:
            for i,a in enumerate(combat.entries(ns)):
                p=combat.texture_path(a)
                if p==missing:continue
                data=combat.render(a,16+i*8,32)
                z.writestr(p,data)
                if p==animated:z.writestr(p+".mcmeta","{}")
                if p==duplicate:z.writestr(p.upper(),data)
        return zipfile.ZipFile(io.BytesIO(stream.getvalue()))

    def test_exact_independent_scope_dimensions_and_determinism(self):
        paths=set()
        for ns in combat.PINS:
            with self.archive(ns) as z:specs=combat.original_specs(z,ns)
            files=combat.catalog(ns,specs)
            self.assertEqual(set(files),set(specs)|{"pack.mcmeta","pack.png"})
            self.assertEqual(len(specs),5)
            self.assertFalse(paths&set(specs))
            paths.update(specs)
            self.assertEqual(files,combat.catalog(ns,specs))
            for p,spec in specs.items():
                self.assertEqual(list(combat.dimensions(files[p])),spec["dimensions"])
        self.assertEqual(len(paths),10)
        combat.check()

    def test_missing_animated_or_ambiguous_targets_fail_closed(self):
        for ns in combat.PINS:
            p=combat.texture_path(combat.entries(ns)[0])
            for case in ("missing","animated","duplicate"):
                with self.subTest(ns=ns,case=case),self.archive(ns,**{case:p}) as z,self.assertRaises(ValueError):
                    combat.original_specs(z,ns)

    def test_unapproved_mapping_rejected(self):
        for ns in combat.PINS:
            with self.archive(ns) as z:specs=combat.original_specs(z,ns)
            with self.assertRaisesRegex(ValueError,"Unexpected"):
                combat.catalog(ns,dict(specs,**{"assets/minecraft/textures/gui/heart.png":{"dimensions":[32,32]}}))


    def donor_locks(self,folder):
        root=Path(folder);(root/"addon").mkdir()
        pack=json.loads((combat.ROOT/"pack.lock.json").read_text(encoding="utf-8"))
        extra=json.loads((combat.ROOT/"addon/dependencies.lock.json").read_text(encoding="utf-8"))
        self.write_locks(root,pack,extra)
        return root,pack,extra

    @staticmethod
    def write_locks(root,pack,extra):
        (root/"pack.lock.json").write_text(json.dumps(pack),encoding="utf-8")
        (root/"addon/dependencies.lock.json").write_text(json.dumps(extra),encoding="utf-8")

    def test_actual_modrinth_food_records_preserve_exact_numeric_combat_providers(self):
        with tempfile.TemporaryDirectory() as folder:
            root,pack,extra=self.donor_locks(folder)
            mods=combat.verified_mods(root)
            foods=[mod for mod in extra["mods"] if mod.get("runtimeGroup")=="food"]
            self.assertEqual(9,len(foods))
            for mod in foods:
                self.assertNotIn("projectID",mod)
                self.assertEqual(mod,mods[("modrinth",mod["modrinthProjectID"])])
            for pin in combat.PINS.values():
                selected=mods[("curseforge",pin["project_id"])]
                self.assertEqual({key:pin[key] for key in ("filename","size","sha256")},
                                 {key:selected[key] for key in ("filename","size","sha256")})

    def test_namespaced_donors_cannot_satisfy_a_missing_required_combat_provider(self):
        with tempfile.TemporaryDirectory() as folder:
            root,pack,extra=self.donor_locks(folder)
            project=combat.PINS["epicfight"]["project_id"]
            pack["mods"]=[mod for mod in pack["mods"] if mod.get("projectID")!=project]
            extra["mods"]=[mod for mod in extra["mods"] if mod.get("projectID")!=project]
            self.write_locks(root,pack,extra)
            with self.assertRaises(KeyError):
                combat.load_pinned(root,"epicfight")

    def test_mixed_source_locks_still_reject_conflicting_and_changed_native_pins(self):
        with tempfile.TemporaryDirectory() as folder:
            root,pack,extra=self.donor_locks(folder)
            project=combat.PINS["epicfight"]["project_id"]
            donor=next(mod for mod in pack["mods"] if mod.get("projectID")==project)
            conflicting=dict(donor,size=donor["size"]+1)
            extra["mods"].append(conflicting)
            self.write_locks(root,pack,extra)
            with self.assertRaisesRegex(ValueError,"Conflicting donor"):
                combat.verified_mods(root)
            extra["mods"].pop()
            for lock in (pack,extra):
                for mod in lock["mods"]:
                    if mod.get("projectID")==project:mod["sha256"]="0"*64
            self.write_locks(root,pack,extra)
            with self.assertRaisesRegex(ValueError,"Combat mod pin changed"):
                combat.load_pinned(root,"epicfight")


if __name__=="__main__":unittest.main()
