"""Negative evidence-checker controls; synthetic objects are not native proof."""
from copy import deepcopy
from pathlib import Path
import struct
import sys
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_regional_locker_reopen as gate
from verify_native_parking_commission import NbtTag as T

RUN = "00000000-0000-0000-0000-000000000001"
LOCKER = "00000000-0000-0000-0000-000000000002"


def reports():
    host = {"schema": 1, "status": "passed", "source_mode": "exact_committed", "source": "a" * 40,
            "run": RUN, "prepared_manifest_sha256": "b" * 64, "runtime_profile": gate.PROFILE,
            "timeout_seconds": gate.TIMEOUT, "scope": gate.SCOPE, "world": "/disposable/native-world", "processes": []}
    rows = {}
    for index, stage in enumerate(gate.STAGES):
        row = {"schema": 1, "status": "passed", "stage": stage, "run": RUN, "source": host["source"],
               "prepared_manifest_sha256": host["prepared_manifest_sha256"], "pid": index + 10,
               "process_started": f"2026-12-08T12:0{index}:00Z", "world": host["world"], "position": gate.POSITION,
               "native_seed": 606, "normal_dedicated_server": True, "java": "21.0.13.1", "os": "Linux",
               "provider": "sun.nio.fs.LinuxFileSystemProvider", "file_store": "ext4",
               "loaded_mods": {name: "fixture" for name in ("huntersgates", "huntersgates_test", "hunter_society", "slrforge")},
               "locker": LOCKER, "boot_time": 0 if stage == "create" else 5, "finished_tick": 5,
               "checkpoint_failures": 1 if stage == "create" else 0, "saved_tick": 5}
        rows[stage] = row
        host["processes"].append({"stage": stage, "pid": row["pid"], "exit_code": 0,
                                  "timed_out": False, "normal_shutdown": True, "wall_seconds": 20})
    return host, rows


def barrels():
    original = ("", {"id": T(8, "minecraft:barrel"), **{name: T(3, value) for name, value in zip(("x", "y", "z"), gate.POSITION)},
                "Items": T(9, (10, [T(10, {"Slot": T(1, slot), "id": T(8, item), "count": T(3, count)})
                                       for slot, item, count in ((0, "minecraft:stick", 7), (4, "minecraft:leather", 2))])),
                "native_envelope": T(10, {"fixture_unrelated_owner": T(8, RUN)})})
    expected = deepcopy(original)
    expected[1]["native_envelope"].value[gate.KEY] = T(10, {
        "schema": T(3, 1), "locker": T(11, struct.unpack(">4i", uuid.UUID(LOCKER).bytes)),
        "infrastructure": T(8, "a" * 64), "destination": T(8, "f/0/0/government/0"), "pending": T(1, 0)})
    return original, expected, deepcopy(expected), deepcopy(expected)


class LockerReopenEvidenceTests(unittest.TestCase):
    def test_complete_control_accepts_two_native_receipts_and_exact_typed_nbt(self):
        gate.validate_reports(*reports(), "Linux")
        gate.validate_barrels(*barrels(), RUN, LOCKER)

    def test_partial_failed_wrong_source_and_nonclean_processes_are_refused(self):
        for field, value in (("exit_code", 137), ("timed_out", True), ("normal_shutdown", False)):
            host, rows = reports(); host["processes"][1][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError): gate.validate_reports(host, rows)
        host, rows = reports(); rows["reopen"]["source"] = "c" * 40
        with self.assertRaises(ValueError): gate.validate_reports(host, rows)
        host, rows = reports(); host["processes"].pop()
        with self.assertRaises(ValueError): gate.validate_reports(host, rows)

    def test_same_pid_or_start_identity_and_post_tick_reconstruction_are_refused(self):
        for field in ("pid", "process_started"):
            host, rows = reports(); rows["reopen"][field] = rows["create"][field]
            if field == "pid": host["processes"][1]["pid"] = rows["create"][field]
            with self.subTest(field=field), self.assertRaises(ValueError): gate.validate_reports(host, rows)
        host, rows = reports(); rows["reopen"]["finished_tick"] = 6
        with self.assertRaises(ValueError): gate.validate_reports(host, rows)

    def test_changed_native_inventory_or_nbt_type_is_refused(self):
        original, expected, disk, live = barrels()
        live[1]["Items"].value[1][0].value["count"] = T(3, 8)
        with self.assertRaises(ValueError): gate.validate_barrels(original, expected, disk, live, RUN, LOCKER)
        original, expected, disk, live = barrels(); disk[1]["x"] = T(4, gate.POSITION[0])
        with self.assertRaises(ValueError): gate.validate_barrels(original, expected, disk, live, RUN, LOCKER)

    def test_matching_fabricated_markers_cannot_replace_original_identity_or_metadata(self):
        for field, replacement in (("pending", T(1, 1)), ("locker", T(11, (0, 0, 0, 3)))):
            original, expected, _, _ = barrels(); expected[1]["native_envelope"].value[gate.KEY].value[field] = replacement
            with self.subTest(field=field), self.assertRaises(ValueError):
                gate.validate_barrels(original, expected, deepcopy(expected), deepcopy(expected), RUN, LOCKER)
        original, expected, _, _ = barrels(); expected[1]["unrelated_new_metadata"] = T(8, "changed")
        with self.assertRaises(ValueError): gate.validate_barrels(original, expected, deepcopy(expected), deepcopy(expected), RUN, LOCKER)


if __name__ == "__main__":
    unittest.main()
