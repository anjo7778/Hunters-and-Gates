import json
from pathlib import Path
import sys
import unittest
ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"addon/src/main/resources/data/huntersgates"
sys.path.insert(0,str(ROOT/"tools"))
import create_phase6_mine_gallery as gallery

class NativeOreTrialTests(unittest.TestCase):
    def test_single_rank_native_trial_and_safe_authored_markers(self):
        d=json.loads((DATA/"slr/dungeons/ore_gallery_trial.json").read_text())
        self.assertEqual(d["format_version"],3)
        self.assertEqual(d["generation"],"preset")
        self.assertEqual(d["ranks"],["D"])
        self.assertEqual(d["size"],list(gallery.SIZE))
        self.assertEqual(d["structure"],"huntersgates:gates/ore_gallery")
        self.assertEqual(d["shell"],{"enabled":True,"block":"minecraft:bedrock","thickness":1,"cover_floor":True,"cover_ceiling":True})
        states=dict(gallery.blocks())
        self.assertEqual(len({m["id"] for m in d["markers"]}),5)
        for marker in d["markers"]:
            p=tuple(marker["position"])
            self.assertNotIn(p,gallery.CELLS)
            self.assertEqual(states[p],0)
            self.assertEqual(states[(p[0],p[1]+1,p[2])],0)
        self.assertEqual(len(d["encounters"]),1)
        self.assertEqual(d["encounters"][0]["trigger_region"],"gallery")
        waves=d["encounters"][0]["waves"]
        self.assertEqual([w["boss"] for w in waves],[False,True])
        self.assertEqual(waves[-1]["delay_ticks"],20)
        self.assertEqual(sum(w["count"] for w in waves),3)
        self.assertEqual(sum(w["boss"] for w in waves),1)
        for wave in waves:
            matching=[m for m in d["markers"] if m.get("group")==wave["marker_group"]]
            self.assertEqual(len(matching),wave["count"])
            self.assertTrue(all((m["type"]=="boss_spawn")==wave["boss"] for m in matching))
            pool=json.loads((DATA/"slr/mob_pools"/(wave["pool"].split(":")[1]+".json")).read_text())
            self.assertEqual(pool["entries"],[{"entity":"huntersgates:"+("orc_warrior" if wave["boss"] else "green_slime"),"weight":1,"xp":0}])
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        self.assertFalse(catalog["worldgen_enabled"])
        self.assertFalse(catalog["gate_rewards_enabled"])
        self.assertEqual(catalog["native_gallery_trial"]["blocks"],6)
