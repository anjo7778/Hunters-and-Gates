import gzip
import hashlib
import json
from pathlib import Path
import sys
import unittest
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/"tools"))
import create_phase6_mine_gallery as gallery

class MineGalleryTests(unittest.TestCase):
    def test_original_structure_and_deposit_faces(self):
        p=ROOT/"addon/src/main/resources/data/huntersgates/structure/gates/ore_gallery.nbt"
        self.assertEqual(p.read_bytes(),gallery.gzip_bytes())
        self.assertEqual(hashlib.sha256(p.read_bytes()).hexdigest(),"e4850165fbf4a4252ba6600f69fbe7ee87e1a68ceef1c0c73dbfcf1ff3f2ea8e")
        self.assertEqual(gzip.decompress(p.read_bytes()),gallery.structure_bytes())
        states=dict(gallery.blocks())
        self.assertEqual(gallery.SIZE,(15,7,13))
        self.assertEqual(len(states),1365)
        self.assertEqual(len(set(gallery.CELLS)),32)
        for x,y,z in gallery.CELLS:
            self.assertIn(states[(x,y,z)],(3,4))
            self.assertEqual(states[(x+1 if x==2 else x-1,y,z)],0)
        for z in (0,12):
            for x in range(6,9):
                for y in range(1,4):
                    self.assertEqual(states[(x,y,z)],0)
        self.assertTrue(all(states[(x,0,z)] in (1,5) for x in range(15) for z in range(13)))
        self.assertTrue(all(states[(x,6,z)]==1 for x in range(15) for z in range(13)))
