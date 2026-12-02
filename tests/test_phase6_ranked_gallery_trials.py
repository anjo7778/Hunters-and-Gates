import json
import math
from pathlib import Path
import sys
import unittest
ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"addon/src/main/resources/data/huntersgates"
sys.path.insert(0,str(ROOT/"tools"))
import create_phase6_mine_gallery as gallery
import create_phase6_ranked_galleries as ranked
import gzip

class RankedGalleryTrialsTests(unittest.TestCase):
    def test_native_spawn_bodies_fit_the_authored_markers(self):
        # Exact SLR 1.3.3 entity dimension overrides matter, not just registered
        # EntityType sizes: Cerberus scales 3 x 3.5 by 3, Gem Golem by 1.5.
        # Demon Knight's multiplier can reach 1.25; reserve that full body.
        sizes = {
            "D": ((.9, .8), (.95, 2.3)),
            "C": ((.6, 1.8), (.8, 2.6)),
            "B": ((1, 1.8), (1.5, 4.5)),
            "A": ((.95, 2.3), (1.8, 1.5)),
            "S": ((.875, 3.25), (9, 10.5)),
        }
        catalog = json.loads((DATA / "equipment/catalog.json").read_text())
        for trial in catalog["native_ranked_gallery_trials"]:
            rank = trial["rank"]
            states = dict(gallery.blocks() if rank == "D" else ranked.blocks(rank))
            definition = json.loads((DATA / "slr/dungeons" / (trial["id"].split(":")[1] + ".json")).read_text())
            markers = [m for m in definition["markers"] if m["type"] in ("mob_spawn", "boss_spawn")]
            self.assertEqual(len(markers), 3)
            for marker in markers:
                width, height = sizes[rank][marker["type"] == "boss_spawn"]
                x, y, z = marker["position"]
                occupied = [(px, py, pz)
                    for px in range(math.floor(x + .5 - width / 2), math.ceil(x + .5 + width / 2))
                    for py in range(y, math.ceil(y + height))
                    for pz in range(math.floor(z + .5 - width / 2), math.ceil(z + .5 + width / 2))
                    if states.get((px, py, pz), -1) != 0]
                with self.subTest(rank=rank, marker=marker["id"]):
                    self.assertEqual(occupied, [], "Native spawn body intersects authored blocks")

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
        for trial in trials:
            rank=trial["rank"]
            if rank=="D":
                states=dict(gallery.blocks()); size=gallery.SIZE; cells=gallery.CELLS
            else:
                states=dict(ranked.blocks(rank)); size=ranked.LAYOUTS[rank]["size"]; cells=ranked.cells(rank)
                nbt=DATA/"structure/gates"/(ranked.LAYOUTS[rank]["name"]+".nbt")
                self.assertEqual(gzip.decompress(nbt.read_bytes()),ranked.structure_bytes(rank))
                self.assertEqual(len(states),size[0]*size[1]*size[2])
                self.assertEqual(trial["structure_size"],list(size))
                self.assertEqual(len(set(cells)),32)
                for x,y,z in cells:
                    self.assertIn(states[(x,y,z)],(1,2))
                    self.assertEqual(states[(x+1 if x==2 else x-1,y,z)],0)
                for x in range(size[0]):
                    for z in range(size[2]):
                        self.assertNotEqual(states[(x,0,z)],0)
                        self.assertNotEqual(states[(x,size[1]-1,z)],0)
            d=json.loads((DATA/"slr/dungeons"/(trial["id"].split(":")[1]+".json")).read_text())
            self.assertEqual(d["ranks"],[rank])
            self.assertEqual(d["format_version"],3)
            self.assertEqual(d["generation"],"preset")
            self.assertEqual(d["size"],list(size))
            self.assertEqual(d["structure"],trial["structure"])
            self.assertEqual(d["level"],trial["effective_level"])
            self.assertEqual(trial["dimension"],"sololeveling:dungeon_dimension_"+rank.lower())
            self.assertEqual(trial["deposits"],[{"ore":"huntersgates:"+metal+"_ore","count":count}
                for metal,count in expected[rank].items()])
            self.assertLessEqual(sum(expected[rank].values()),len(cells))
            self.assertEqual(len(d["encounters"]),1)
            self.assertEqual(d["encounters"][0]["trigger_region"],"gallery")
            waves=d["encounters"][0]["waves"]
            self.assertEqual([w["count"] for w in waves],[2,1])
            self.assertEqual([w["boss"] for w in waves],[False,True])
            self.assertEqual(waves[1]["delay_ticks"],20)
            for marker in d["markers"]:
                p=tuple(marker["position"])
                self.assertNotIn(p,cells)
                self.assertEqual(states[p],0)
                self.assertEqual(states[(p[0],p[1]+1,p[2])],0)
            for wave,entity in zip(waves,(trial["normal_entity"],trial["boss_entity"])):
                pool=json.loads((DATA/"slr/mob_pools"/(wave["pool"].split(":")[1]+".json")).read_text())
                entry={"entity":entity,"weight":1}
                if entity.startswith("huntersgates:"):entry["xp"]=0
                self.assertEqual(pool["entries"],[entry])
        self.assertFalse(catalog["worldgen_enabled"])
        self.assertFalse(catalog["gate_rewards_enabled"])
        # The single unique relic is created from a paid precursor, never
        # automatically awarded by a ranked gate or its replay.
        self.assertTrue(catalog["unique_ownership_enabled"])
        self.assertEqual(catalog["unique_contract"]["items"],["huntersgates:eternal_aegis"])
        self.assertEqual(catalog["unique_contract"]["max_per_world"],1)
