import unittest
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]/"tools"))
from verify_slr_system_route_recovery import verify_order


class RecoveredRouteEvidenceTests(unittest.TestCase):
    def test_exact_eligible_native_key(self):
        proof = dict(original_priority="NORMAL", sls_priority="NORMAL", dungeon_priority="LOW",
                     sls_handler="original", dungeon_handler="takeover", receive_canceled=False,
                     closed_before_key=True, native_key="key.sololeveling.open_panel",
                     window="com.nexs.sls.client.hud.StatusWindow", native_eligibility=True,
                     post_architect_unlock_proven=False, scope="loaded-annotation-and-native-key-eligible-fixture")
        verify_order(proof)
        for field, value in (("dungeon_priority","NORMAL"),("native_key","direct-call"),
                             ("native_eligibility",False),("post_architect_unlock_proven",True),
                             ("closed_before_key",False),("window","fake")):
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify_order({**proof,field:value})


if __name__=="__main__":
    unittest.main()
