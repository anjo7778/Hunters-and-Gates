from copy import deepcopy
from pathlib import Path
import struct
import sys
import unittest
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_alpha21_gate_returns as proof
from verify_native_parking_commission import NbtTag as T


class GateReturns(unittest.TestCase):
    def setUp(self):
        self.log = ""
        self.bank = {}
        for i, red in enumerate(("false", "true")):
            owner, gate, receipt = [UUID(int=i*3+n) for n in range(1, 4)]
            self.log += f"{proof.CALL}gate={gate} observed={gate} rank=2 expectedRed={red} red={red} exact=true calls=1\n"
            self.log += f"{proof.LEDGER}owner={owner} gate={gate} red={red} retained={i} registration={receipt}\n"
            def words(value):
                return T(11, list(struct.unpack(">4i", value.bytes)))
            self.bank[str(owner)+"/iron_body"] = T(10, {
                "owner": words(owner), "registration": words(receipt), "monarch": T(8, "iron_body"),
                "gates": T(10, {"0": words(gate)} if i else {}), "elites": T(10, {}), "apex": T(10, {})})
        self.saved = {"independent_monarch_evidence_v1": T(10, self.bank)}

    def test_exact_pair_is_read_only(self):
        before = deepcopy(self.saved)
        proof.verify(self.log, self.saved)
        self.assertEqual(before, self.saved)

    def test_mismatched_and_replayed_console(self):
        for log in (self.log*2, self.log.split("\n", 1)[1], self.log.replace("rank=2", "rank=4"),
                    self.log.replace("exact=true", "exact=false"), self.log.replace("calls=1", "calls=2"),
                    self.log.replace("retained=0", "retained=1"), self.log.replace("expectedRed=true", "expectedRed=false"),
                    self.log.replace(str(UUID(int=5)), str(UUID(int=2))),
                    self.log.replace(str(UUID(int=4)), str(UUID(int=0)))):
            with self.subTest(log=log), self.assertRaises(ValueError):
                proof.verify(log, self.saved)

    def test_mismatched_or_additional_world_evidence(self):
        ordinary, red = [v.value for v in self.bank.values()]
        for index, key, bad in ((1, "registration", ordinary["registration"]), (0, "owner", red["owner"]),
                                (0, "gates", red["gates"]), (1, "gates", ordinary["gates"]),
                                (1, "gates", T(10, {"0": red["owner"]})), (1, "monarch", T(8, "void")),
                                (1, "elites", red["gates"]), (0, "apex", red["gates"]), (1, "other", T(1, 1))):
            with self.subTest(key=key, index=index), self.assertRaises(ValueError):
                copy = deepcopy(self.saved)
                list(copy["independent_monarch_evidence_v1"].value.values())[index].value[key] = bad
                proof.verify(self.log, copy)
