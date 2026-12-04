"""Negative controls keep the genuine native source gate separate from trial certification."""
from pathlib import Path
import sys
import tempfile
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_npc_authority_acquisition as verifier


def evidence():
    row = dict(schema=1, test=verifier.TEST, world_directory=verifier.WORLD, scope=verifier.SCOPE,
               status="pass", synthetic_fragment_receipt=False, family="gravity", earned_authority="NONE",
               real_deaths=1, real_drops=1, native_attacks=5, native_melee_hits=2, native_damage=36.0,
               attuned_at=123, encounter="god_boss_room", marker="boss:0",
               divine_stage="OMEGA_QUALIFIED", divine_victories=1)
    row.update({name: True for name in verifier.FLAGS})
    row.update({name: str(uuid.uuid4()) for name in (
        "fresh_world_run", "gate", "instance", "native_hunter", "original_body", "fragment", "original_fragment_drop")})
    return row


class NativeAuthorityEvidenceTest(unittest.TestCase):
    def test_actual_source_is_not_completed_authority(self):
        row = evidence()
        self.assertIs(verifier.verify_evidence(row), row)
        for stage in ("PARTIAL", "COMPLETE", "GOD"):
            with self.subTest(stage=stage), self.assertRaises(ValueError):
                verifier.verify_evidence({**row, "earned_authority": stage})

    def test_one_original_victory_cannot_claim_later_divine_milestones(self):
        row = evidence()
        for changes in ({"divine_stage": "GOD_QUALIFIED"}, {"divine_stage": "GRAVITY_ASCENSION_CERTIFIED"},
                        {"divine_victories": 2}, {"divine_victories": 0}, {"divine_victories": True}):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                verifier.verify_evidence({**row, **changes})

    def test_requires_every_native_custody_observation_and_disclosed_control(self):
        row = evidence()
        for flag in verifier.FLAGS:
            with self.subTest(flag=flag), self.assertRaises(ValueError):
                verifier.verify_evidence({k: v for k, v in row.items() if k != flag})
        with self.assertRaises(ValueError):
            verifier.verify_evidence({**row, "synthetic_fragment_receipt": True})

    def test_rejects_duplicate_source_and_invalid_combat(self):
        row = evidence()
        for changes in ({"fragment": row["original_fragment_drop"]}, {"real_drops": 2}, {"real_deaths": 0},
                        {"native_melee_hits": 6}, {"native_damage": float("nan")}, {"native_attacks": True},
                        {"attuned_at": -1}, {"family": "sans"}, {"marker": ""}):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                verifier.verify_evidence({**row, **changes})

    def test_xml_requires_exactly_the_executed_case(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "report.xml"
            case = f'<testcase name="{verifier.TEST}" classname="huntersgates:empty"/>'
            path.write_text(f'<testsuite tests="1">{case}</testsuite>')
            self.assertEqual(len(verifier.verify_report(path)), 64)
            for contents in ("", case + case, case.replace(verifier.TEST, "another_test"),
                             case.replace("/>", "><failure/></testcase>"),
                             case.replace("/>", "><skipped/></testcase>"),
                             case.replace("/>", "><error/></testcase>")):
                path.write_text(f'<testsuite>{contents}</testsuite>')
                with self.subTest(contents=contents), self.assertRaises(ValueError):
                    verifier.verify_report(path)
            path.write_text(f'<testsuite failures="1">{case}</testsuite>')
            with self.assertRaises(ValueError):
                verifier.verify_report(path)


if __name__ == "__main__":
    unittest.main()
