from pathlib import Path
from copy import deepcopy
import sys
import unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
from osteoforge_evidence import CAPTURES, FORMS, ITEMS, verify_osteoforge

class OsteoforgeEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.result={"screenshots":{},"family_render_audit":{"sans_osteoforge":[
            "sans:osteoforge_summon","sans:osteoforge_held_spear","sans:osteoforge_held_staff",
            "sans:osteoforge_held_eclipse","sans:osteoforge_morph"]}}
        for i,name in enumerate(CAPTURES):
            generation=i//2+1;form=FORMS[generation-1]
            data={"owner":"11111111-1111-1111-1111-111111111111","source":"22222222-2222-2222-2222-222222222222",
                  "generation":generation,"form":form,"phase":"morph" if i%2 else "held","native_item":ITEMS[form]}
            if i%2:data["to"]=FORMS[generation]
            self.result["screenshots"][name]={"family_phase":data,"source_ability":"sans_osteoforge","world_frame":10+i,"sha256":f"{i:064x}"}

    def test_ordered_distinct_actual_forms(self):
        verify_osteoforge(self.result)

    def test_invalid_native_identity_generation_and_order_fail_closed(self):
        for field,value in (("generation",1),("generation",True),("native_item","wukong:jingubang"),("form","SPEAR"),
                            ("owner","bad"),("source","33333333-3333-3333-3333-333333333333")):
            bad=deepcopy(self.result);bad["screenshots"][CAPTURES[2]]["family_phase"][field]=value
            with self.assertRaises(ValueError):verify_osteoforge(bad)
        for field,value in (("world_frame",10),("sha256","0"*64)):
            bad=deepcopy(self.result);bad["screenshots"][CAPTURES[2]][field]=value
            with self.assertRaises(ValueError):verify_osteoforge(bad)

    def test_missing_morph_or_wrong_destination_never_passes(self):
        for name in CAPTURES:
            bad=deepcopy(self.result);del bad["screenshots"][name]
            with self.assertRaises(ValueError):verify_osteoforge(bad)
        bad=deepcopy(self.result);bad["screenshots"][CAPTURES[1]]["family_phase"]["to"]="ECLIPSE"
        with self.assertRaises(ValueError):verify_osteoforge(bad)

    def test_renderer_audit_is_mandatory(self):
        bad=deepcopy(self.result);bad["family_render_audit"]["sans_osteoforge"].remove("sans:osteoforge_morph")
        with self.assertRaises(ValueError):verify_osteoforge(bad)
