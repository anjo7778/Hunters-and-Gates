import json
import re
import unittest
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
class LargeRigCheckpointTests(unittest.TestCase):
    def test_exact_reviewed_geometry_and_source_bindings(self):
        data=json.loads((ROOT/"asset-library/phase6-large-rig-checkpoint.json").read_text())
        source=json.loads((ROOT/"asset-library/phase6-monster-source-checkpoint.json").read_text())
        pilots={e["id"]:e for e in source["pilot"]}
        self.assertEqual(data["status"],"locally_converted_not_packaged")
        self.assertEqual(data["archive_sha256"],source["archive_sha256"])
        self.assertEqual({e["id"] for e in data["entries"]},{"orc_warrior","young_dragon"})
        for e in data["entries"]:
            p=pilots[e["id"]]
            for key in ("source_sha256","triangles","joints"):
                self.assertEqual(e[key],p[key])
            self.assertLessEqual(e["vertices"],p["vertices"])
            self.assertEqual(e["frames"][2]-1,p["attack_ticks"])
            self.assertEqual(e["raw_bytes"],4+21*e["vertices"]+6*e["triangles"]+
                             sum(2+f*e["joints"]*12*2 for f in e["frames"]))
            self.assertTrue(all(re.fullmatch("[a-f0-9]{64}",e[k]) for k in ("raw_sha256","compressed_sha256","texture_sha256")))
            self.assertLess(e["compressed_bytes"],e["raw_bytes"])
