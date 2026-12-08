"""Synthetic reader controls only; these fixtures are never native execution evidence."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_development_restart import verify_pair


def receipts():
    run = "39fb1197-eb69-465c-a61c-6c9b2022bf20"
    worker = "431cb848-0f1e-42aa-832f-e895ff1ab1df"
    owners = {path: "a" * 64 for path in ("level.dat", "data/huntersgates_infrastructure.dat",
              "data/huntersgates_road_construction.dat", "data/hunter_society.dat", "playerdata/one.dat",
              "playerdata/two.dat", "playerdata/three.dat", "region/r.1.1.mca")}
    cut = dict(schema=1, run=run, stage="checkpoint", status="checkpoint_saved", pid=101,
               process_started="2026-12-06T20:00:00Z", native_stop_returned=True, tick_rate=20,
               native_seed=606, world="/isolated/native-world", source_items=374, worker_gold=245, wages=45,
               owner_sha256=owners, worker=worker, cursor=2, cargo=17, cargo_item="minecraft:white_concrete",
               escrow=5391, checkpoint_nbt_sha256="b" * 64, saved_time=24249, build_started=24100,
               build_cycle=1, money=34509255, last_placement=24201)
    resume = dict(cut, stage="resume", status="passed", pid=102, process_started="2026-12-06T20:21:00Z",
                  same_logical_worker=worker, initial_cursor=2, initial_cargo=17, initial_escrow=5391,
                  cursor=19, cargo=0, cargo_item="", escrow=5374, exact_saved_services_loaded=True,
                  exact_saved_infrastructure_loaded=True, native_playerdata_loaded=True, original_body_absent=True,
                  boot_time=24249, saved_time=24581, normal_view_materialized_tick=24250,
                  initial_money=cut["money"], walked=30.0, largest_step=0.55, last_placement=24580,
                  placements=[dict(tick=24260 + i * 20, paid_tick=24260 + i * 20, cursor=3 + i,
                                   cargo=16 - i, escrow=5390 - i, money=cut["money"]) for i in range(17)])
    host = dict(run=run, checkpoint_exit=0, checkpoint_timed_out=False, checkpoint_pid=101,
                resume_exit=0, resume_timed_out=False, resume_pid=102)
    return cut, resume, host


class EvidenceTests(unittest.TestCase):
    def test_original_native_world_accepts_both_hosts_but_not_relative_or_traversal_paths(self):
        from verify_development_restart import original_native_world
        for value in ('/isolated/native-world', r'C:\isolated\native-world'):
            self.assertTrue(original_native_world(value))
        for value in ('native-world', '/isolated/../native-world', r'C:\isolated\..\native-world', r'C:relative\native-world'):
            self.assertFalse(original_native_world(value))

    def test_complete_synthetic_pair_retains_narrow_scope(self):
        result = verify_pair(*receipts())
        self.assertEqual(result["paid_placements"], 17)
        self.assertIn("no full-shop", result["scope"])

    def test_incomplete_or_substituted_phase_rejected(self):
        cases = [(0, "status", "passed"), (1, "status", "running"), (1, "stage", "checkpoint"),
                 (1, "run", "f1ef13ca-5b04-49a8-b4de-1f8b159d1bb9"), (2, "resume_exit", 74),
                 (2, "checkpoint_timed_out", True), (2, "resume_pid", 999)]
        for index, key, value in cases:
            with self.subTest(key=key, value=value):
                rows = list(receipts()); rows[index][key] = value
                with self.assertRaises(ValueError): verify_pair(*rows)

    def test_same_jvm_or_world_replacement_rejected(self):
        for key, value in (("pid", 101), ("process_started", "2026-12-06T20:00:00Z"),
                           ("world", "/substitute/native-world"), ("native_seed", 607),
                           ("same_logical_worker", "3b61bce2-9ac5-4e88-a347-9429034bca66")):
            with self.subTest(key=key):
                a, b, c = receipts(); b[key] = value
                if key == "pid": c["resume_pid"] = value
                with self.assertRaises(ValueError): verify_pair(a, b, c)

    def test_clock_edits_and_deadline_extension_rejected(self):
        for key, value in (("tick_rate", 100), ("boot_time", 24250), ("saved_time", 26649), ("build_cycle", 2), ("build_started", 24500)):
            with self.subTest(key=key):
                a, b, c = receipts(); b[key] = value
                with self.assertRaises(ValueError): verify_pair(a, b, c)

    def test_saved_custody_and_money_cannot_be_fabricated(self):
        for key, value in (("cursor", 20), ("cargo", 1), ("escrow", 5375), ("source_items", 375), ("worker_gold", 290),
                           ("wages", 90), ("initial_money", 34509256), ("money", 34509256), ("initial_cargo", 16)):
            with self.subTest(key=key):
                a, b, c = receipts(); b[key] = value
                with self.assertRaises(ValueError): verify_pair(a, b, c)

    def test_missing_or_rebuilt_owner_witness_rejected(self):
        for key in ("native_stop_returned", "exact_saved_services_loaded", "exact_saved_infrastructure_loaded",
                    "native_playerdata_loaded", "original_body_absent"):
            with self.subTest(key=key):
                a, b, c = receipts(); b[key] = False
                with self.assertRaises(ValueError): verify_pair(a, b, c)

    def test_native_witness_bytes_and_owner_manifest_required(self):
        a, b, c = receipts(); b["checkpoint_nbt_sha256"] = "c" * 64
        with self.assertRaises(ValueError): verify_pair(a, b, c)
        a, b, c = receipts(); b["owner_sha256"] = deepcopy(b["owner_sha256"]); del b["owner_sha256"]["level.dat"]
        with self.assertRaises(ValueError): verify_pair(a, b, c)

    def test_society_custody_owner_cannot_be_replaced_by_another_region(self):
        a, b, c = receipts()
        b["owner_sha256"] = deepcopy(b["owner_sha256"])
        del b["owner_sha256"]["data/hunter_society.dat"]
        b["owner_sha256"]["region/r.1.2.mca"] = "a" * 64
        with self.assertRaises(ValueError): verify_pair(a, b, c)

    def test_boolean_and_float_custody_aliases_rejected(self):
        for key, value in (("cargo", False), ("cursor", 19.0), ("initial_cargo", 17.0),
                           ("escrow", 5374.0), ("money", 34509255.0), ("build_cycle", True)):
            with self.subTest(key=key):
                a, b, c = receipts(); b[key] = value
                with self.assertRaises(ValueError): verify_pair(a, b, c)
        a, b, c = receipts(); b["placements"][-1]["cargo"] = False
        with self.assertRaises(ValueError): verify_pair(a, b, c)
        a, b, c = receipts(); del a["build_cycle"]; del b["build_cycle"]
        with self.assertRaises(ValueError): verify_pair(a, b, c)

    def test_missing_duplicate_or_replayed_payment_rejected(self):
        a, b, c = receipts(); b["placements"].pop()
        with self.assertRaises(ValueError): verify_pair(a, b, c)
        a, b, c = receipts(); b["placements"][1] = deepcopy(b["placements"][0])
        with self.assertRaises(ValueError): verify_pair(a, b, c)
        a, b, c = receipts(); b["placements"][1]["paid_tick"] = b["placements"][0]["paid_tick"] + 19
        with self.assertRaises(ValueError): verify_pair(a, b, c)

    def test_native_walking_required_without_relaxing_bound(self):
        for key, value in (("walked", 0), ("largest_step", 1.50001), ("largest_step", float("nan")), ("walked", float("inf"))):
            with self.subTest(key=key):
                a, b, c = receipts(); b[key] = value
                with self.assertRaises(ValueError): verify_pair(a, b, c)


if __name__ == "__main__":
    unittest.main()
