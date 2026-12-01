import json
from pathlib import Path
import sys
import unittest
ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"addon/src/main/resources/data/huntersgates"
sys.path.insert(0,str(ROOT/"tools"))
import create_phase6_mine_gallery as gallery

class RankedGalleryTrialsTests(unittest.TestCase):
    def test_ranked_trials_are_bounded_and_use_existing_native_owners(self):
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        trials=catalog["native_ranked_gallery_trials"]
        expected={
            "D":{"argentite":6},
            "C":{"argentite":4,"mithril":6},
            "B":{"mithril":6,"adamantite":8},
            "A":{"adamantite":6,"orichalcum":10},
            "S":{"orichalcum":8,"aetherium":10},
        }
        self.assertEqual([t["rank"] for t in trials],list(expected))
        self.assertEqual(len({t["id"] for t in trials}),5)
        self.assertEqual([t["native_threat"] for t in trials],[2,3,4,5,6])
        states=dict(gallery.blocks())
        for trial in trials:
            rank=trial["rank"]
            d=json.loads((DATA/"slr/dungeons"/(trial["id"].split(":")[1]+".json")).read_text())
            self.assertEqual(d["ranks"],[rank])
            self.assertEqual(d["format_version"],3)
            self.assertEqual(d["generation"],"preset")
            self.assertEqual(d["size"],list(gallery.SIZE))
            self.assertEqual(d["structure"],trial["structure"])
            self.assertEqual(d["level"],trial["effective_level"])
            self.assertEqual(trial["dimension"],"sololeveling:dungeon_dimension_"+rank.lower())
            self.assertEqual(trial["deposits"],[{"ore":"huntersgates:"+metal+"_ore","count":count}
                for metal,count in expected[rank].items()])
            self.assertLessEqual(sum(expected[rank].values()),len(gallery.CELLS))
            self.assertEqual(len(d["encounters"]),1)
            self.assertEqual(d["encounters"][0]["trigger_region"],"gallery")
            waves=d["encounters"][0]["waves"]
            self.assertEqual([w["count"] for w in waves],[2,1])
            self.assertEqual([w["boss"] for w in waves],[False,True])
            self.assertEqual(waves[1]["delay_ticks"],20)
            for marker in d["markers"]:
                p=tuple(marker["position"])
                self.assertNotIn(p,gallery.CELLS)
                self.assertEqual(states[p],0)
                self.assertEqual(states[(p[0],p[1]+1,p[2])],0)
            for wave,entity in zip(waves,(trial["normal_entity"],trial["boss_entity"])):
                pool=json.loads((DATA/"slr/mob_pools"/(wave["pool"].split(":")[1]+".json")).read_text())
                entry={"entity":entity,"weight":1}
                if entity.startswith("huntersgates:"):entry["xp"]=0
                self.assertEqual(pool["entries"],[entry])
        self.assertFalse(catalog["worldgen_enabled"])
        self.assertFalse(catalog["gate_rewards_enabled"])
        self.assertFalse(catalog["unique_ownership_enabled"])
