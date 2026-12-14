"""Offline observations. No live authority or gameplay inferred."""
import sys
from pathlib import Path
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from alpha21_hunter_bands import classify, summarize
from verify_native_parking_commission import NbtTag


def profile(identifier, power, rank="E", state="ACTIVE"):
    return NbtTag(10, dict(hunterId=NbtTag(11, (0,0,0,identifier)), power=NbtTag(4,power),
                          rank=NbtTag(8,rank), level=NbtTag(3,1), raids=NbtTag(4,0),
                          equipmentPowerBonus=NbtTag(4,77), status=NbtTag(8,state)))


class BandObservations(unittest.TestCase):
    def test_integer_limits_use_current_java(self):
        points = [0,1,199,200,499,500,999,1000,2499,2500,4999,5000,12999,13000,33999,
                  34000,89999,90000,239999,240000,2**63-1]
        expected = "ZERO E E D D C C B B A A S S SS SS SSS SSS EX EX X X".split()
        self.assertEqual(dict(zip(points,expected,strict=True)),classify(points))

    def test_direct_saved_power_without_gear_twice(self):
        rows = [profile(1,199),profile(2,201),profile(3,201,"D"),profile(4,700,"S","DEAD")]
        result = summarize(rows,lambda values: {199:"E",201:"D"})
        self.assertEqual((3,1),(result["active"],result["excluded"]))
        self.assertEqual({"E":1,"D":1},result["ranks"]["E"]["bands"])
        self.assertEqual(1,result["ranks"]["E"]["other_band"])
        self.assertNotIn("S",result["ranks"])
        self.assertFalse(result["combat_outcomes_verified"] or result["admission_authorized"])

    def test_invalid_or_repeated_profiles_are_rejected(self):
        for bad in (profile(1,140),profile(2,-1),profile(2,200,"unknown"),profile(0,170)):
            with self.assertRaises(ValueError):
                summarize([profile(1,140),bad],lambda values: {})
