import copy
import json
from pathlib import Path
import sys
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/"tools"))
from verify_slr_consolidated_trial import items_for,directories


class ConsolidatedTrialTests(unittest.TestCase):
    def setUp(self):
        self.addon=json.loads((ROOT/"addon/slr-addon-trial.audit.json").read_text())
        self.hunter=json.loads((ROOT/"addon/hunterlife-dependency-trial.audit.json").read_text())

    def test_exact_profile_order_and_isolation(self):
        roles=[x["role"] for x in items_for("both",self.addon,self.hunter)]
        self.assertEqual(roles[:2],["auras","hunterlife"])
        self.assertEqual(len(roles),11)
        self.assertEqual(len(items_for("hunterlife",self.addon,self.hunter)),10)
        self.assertEqual(len(items_for("auras",self.addon,self.hunter)),1)
        dirs=[directories(p,items_for(p,self.addon,self.hunter)) for p in ("baseline","auras","hunterlife","both")]
        self.assertEqual(len({name for pair in dirs for name in pair}),8)
        self.assertTrue(dirs[-1][1].endswith("-population-recovery"))

    def test_changed_or_duplicate_pin_refused(self):
        bad=copy.deepcopy(self.hunter);bad["hunter"]["sha256"]="f"*64
        with self.assertRaises(ValueError):items_for("both",self.addon,bad)
        bad=copy.deepcopy(self.hunter);bad["dependencies"][-1]=bad["dependencies"][0]
        with self.assertRaises(ValueError):items_for("both",self.addon,bad)


if __name__=="__main__":
    unittest.main()
