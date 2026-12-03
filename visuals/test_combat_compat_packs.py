import io
import unittest
import zipfile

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


if __name__=="__main__":unittest.main()
