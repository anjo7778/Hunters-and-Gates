"""Synthetic gate controls only; none of these fixtures is native qualification."""
from copy import deepcopy
import gzip
import hashlib
import json
from pathlib import Path
import shutil
import struct
import subprocess
import sys
import tempfile
import unittest
import uuid
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_city_food_save_failures as gate

SOURCE = "a" * 40
MANIFEST = {"shipment_id": "shipment:1", "sequence": 1, "source": "warehouse", "destination": "f/0/0/shop/0",
            "commodity": "minecraft:bread", "quantity": 8, "payment": 32,
            "position": {"dimension": "minecraft:overworld", "x": 10, "y": 64, "z": 0}}
POSITION = {"dimension": "minecraft:overworld", "x": 0, "y": 64, "z": 0}
INTAKE = {"shipmentSequence": 1, "source": "warehouse", "destination": "f/0/0/shop/0", "good": "BREAD", "quantity": 8, "payment": 32}
SOURCE_RECEIPT = {key: value for key, value in MANIFEST.items() if key != "shipment_id"}
NOT, RESERVED, READY, RECEIVED, PAID = ("NOT_RESERVED", "NOT_APPLIED"), ("RESERVED", "NOT_APPLIED"), ("READY", "NOT_APPLIED"), ("READY", "APPLIED"), ("RETIRED", "APPLIED")
BOUNDARIES = {
    "reservation": [NOT, NOT, RESERVED, NOT],
    "ready": [READY, RESERVED, READY, RESERVED],
    "receiver": [READY, READY, RECEIVED, READY],
    "ack": [RECEIVED, RECEIVED, PAID, RECEIVED],
}


def encoded(value):
    return json.dumps(value, separators=(",", ":")).encode()


def nbt(fields):
    def string(value):
        raw = value.encode(); return struct.pack(">H", len(raw)) + raw
    def payload(kind, value):
        if kind in (1, 3, 4): return struct.pack({1: ">b", 3: ">i", 4: ">q"}[kind], value)
        if kind == 7: return struct.pack(">i", len(value)) + value
        if kind == 8: return string(value)
        if kind == 9:
            subtype, values = value
            return bytes([subtype]) + struct.pack(">i", len(values)) + b"".join(payload(subtype, part) for part in values)
        if kind == 10:
            return b"".join(bytes([part[0]]) + string(key) + payload(*part) for key, part in value.items()) + b"\0"
        raise AssertionError("Unsupported synthetic NBT tag")
    return gzip.compress(b"\x0a\0\0" + payload(10, fields), mtime=0)


def domains(state, driver):
    source, receiver = state
    pending = source in ("RESERVED", "READY"); acknowledged = source == "RETIRED"; applied = receiver == "APPLIED"
    food = {"schema": 1, "now": 0, "mealInterval": 2400, "cursor": 0, "shipmentSequence": 0 if source == "NOT_RESERVED" else 1,
            "orderSequence": 0, "productionCount": 0, "deliveryCount": int(acknowledged), "purchaseCount": 0, "mealCount": 0,
            "districts": [], "foods": {"minecraft:bread": {"id": "minecraft:bread", "nutrition": 5, "wholesalePrice": 4}},
            "recipes": {}, "menuOverrides": {}, "consumptionRemainders": {}, "unavailableNamespaces": [],
            "businesses": {"warehouse": {"id": "warehouse", "name": "Synthetic gate warehouse", "kind": "WAREHOUSE", "position": POSITION,
                "balance": 1030 if acknowledged else 998, "stock": {"minecraft:bread": 16 if source == "NOT_RESERVED" else 8},
                "workers": [{"id": driver, "role": "DRIVER", "paidUntil": 1200}], "jobs": {}, "menu": {}, "open": True}},
            "citizens": {driver: {"id": driver, "kind": "CIVILIAN", "position": POSITION, "balance": 102,
                                  "employer": "warehouse", "pantry": {}, "available": True}}, "shipments": {}, "orders": {}}
    if pending:
        food["shipments"] = {"shipment:1": {"id": "shipment:1", "from": "warehouse", "to": "f/0/0/shop/0", "courier": driver,
            "item": "minecraft:bread", "quantity": 8, "escrow": 0, "status": "WAITING_FOR_PICKUP" if source == "RESERVED" else "WAITING_FOR_CITY_RECEIPT",
            "citySupply": deepcopy(SOURCE_RECEIPT)}}
    if acknowledged: food["citySupplyAcknowledgements"] = {"f/0/0/shop/0": deepcopy(SOURCE_RECEIPT)}
    city = {"schema": 1, "infrastructure": "a" * 64, "initialCapital": 1_000_000, "externalInflow": 0,
            "externalOutflow": 32 if applied else 0, "facilityCursor": 0, "personCursor": 0, "incidentCursor": 0,
            "businessCursor": 0, "parcelCursor": 0, "hunterCursor": 0, "density": 1,
            "properties": [{"id": "f/0/0/shop/0", "kind": "SHOP", "synthetic_gate_only": True}],
            "civilians": [], "households": [], "incidents": [], "reports": [], "trainingSessions": [], "recovery": [],
            "repairs": [], "parcels": [], "hunterJourneys": [], "publicFunds": [{"country": 0, "amount": 995_000}],
            "businesses": [{"facility": "f/0/0/shop/0", "finiteFoodSupplier": "warehouse", "cash": 4968 if applied else 5000,
                "stock": {"BREAD": 24 if applied else 16, "APPLE": 16, "BAKED_POTATO": 16, "COOKED_BEEF": 16},
                "employees": [], "totalSales": 0, "totalWages": 0}]}
    if applied: city["businesses"][0]["lastFoodIntake"] = deepcopy(INTAKE)
    return food, city


def summary(state):
    source, receiver = state
    reserved, pending, paid, applied = source != "NOT_RESERVED", source in ("RESERVED", "READY"), source == "RETIRED", receiver == "APPLIED"
    return {"source_state": source, "receiver_state": receiver, "source_stock": 8 if reserved else 16,
            "receiver_stock": 24 if applied else 16, "source_balance": 1030 if paid else 998, "driver_balance": 102,
            "shop_cash": 4968 if applied else 5000, "food_total_money": 1132 if paid else 1100,
            "city_total_money": 999968 if applied else 1000000, "external_outflow": 32 if applied else 0,
            "completed_deliveries": int(paid), "shipment_count": int(pending), "pending_manifest": deepcopy(MANIFEST) if pending else None,
            "latest_ack": deepcopy(MANIFEST) if paid else None, "receiver_receipt": deepcopy(INTAKE) if applied else None,
            "pending_receiver_payment": 32 if applied and not paid else 0, "accounted_money": 1_001_100, "accounted_bread": 32}


def owner_bytes(food, city, owner):
    if owner == "food":
        data = {"schema": (3, 1), "enabled": (1, 1), "economy": (7, encoded(food)),
                "materialized": (9, (8, [])), "native_hunters": (9, (8, []))}
    else:
        data = {"huntersgates_society_services": (10, {"citylife": (7, encoded(city)), "native_sentinel": (3, 17)})}
    return nbt({"DataVersion": (3, 3955), "data": (10, data)})


def fixture_actions(phase):
    rows = {
        "reservation": [("failed", "admit", "RESERVE", False, True, False), ("repeated", "advance", "WAIT_FOR_ARRIVAL", False, False, False)],
        "ready": [("prepare_reservation", "admit", "RESERVE", True, True, False), ("failed", "advance", "WAIT_FOR_SOURCE_READY_SAVE", False, False, False), ("repeated", "advance", "WAIT_FOR_SOURCE_READY_SAVE", False, False, False)],
        "receiver": [("prepare_reservation", "admit", "RESERVE", True, True, False), ("prepare_ready", "advance", "WAIT_FOR_SOURCE_READY_SAVE", True, False, False), ("failed", "advance", "APPLY_RECEIVER", False, False, True), ("repeated", "advance", "WAIT_FOR_RECEIVER_SAVE", False, False, False)],
        "ack": [("prepare_reservation", "admit", "RESERVE", True, True, False), ("prepare_ready", "advance", "WAIT_FOR_SOURCE_READY_SAVE", True, False, False), ("prepare_receiver", "advance", "APPLY_RECEIVER", True, False, True), ("failed", "advance", "ACKNOWLEDGE_SOURCE", False, True, False), ("repeated", "advance", "WAIT_FOR_SOURCE_ACK_SAVE", False, False, False)],
    }[phase]
    def convert(row):
        return dict(zip(("name", "call", "decision", "checkpoint_verified", "food_changed", "city_changed"), row))
    result = [convert(row) for row in rows]
    result.append({"name": "repair", "call": "visitMapped", "operational": phase == "ready", "checkpoint_verified_by_readback": True,
                   "fresh_driver_predicate_called": False, "live_domains_unchanged": True})
    trailing = {
        "reservation": [("complete_ready", "advance", "WAIT_FOR_SOURCE_READY_SAVE", True, False, False), ("complete_receiver", "advance", "APPLY_RECEIVER", True, False, True), ("complete_ack", "advance", "ACKNOWLEDGE_SOURCE", True, True, False)],
        "ready": [("complete_receiver", "advance", "APPLY_RECEIVER", True, False, True), ("complete_ack", "advance", "ACKNOWLEDGE_SOURCE", True, True, False)],
        "receiver": [("complete_ack", "advance", "ACKNOWLEDGE_SOURCE", True, True, False)], "ack": []}
    return result + [convert(row) for row in trailing[phase]] + [convert(("completed_replay", "advance", "COMPLETE", True, False, False))]


class Artifact:
    """Intentionally synthetic schema inputs; this class launches no server."""
    def __init__(self, root):
        self.root, self.xml, self.rows, self.payloads = root / "city-food-save-failures", root / "gametest-results.xml", {}, {}
        self.root.mkdir()
        self.xml.write_text('<testsuite tests="4">' + ''.join('<testcase classname="huntersgates:empty" name="huntersgates:city_food_save_failure_' + phase + '"/>' for phase in gate.PHASES) + '</testsuite>')
        for index, phase in enumerate(gate.PHASES):
            directory = self.root / phase; directory.mkdir(); (directory / "native-data").mkdir()
            driver = str(uuid.UUID(int=index + 201)); target = "society" if phase == "receiver" else "food"
            row = {"schema": 1, "phase": phase, "status": "passed", "scope": gate.SCOPE, "game_test": "huntersgates:city_food_save_failure_" + phase,
                   "synthetic_gate_control": "No native process or filesystem denial was executed by this fixture.",
                   "run": str(uuid.UUID(int=index + 101)), "driver": driver, "process_id": 12345, "source_sha": SOURCE,
                   "os": "Linux", "java": "21.0.13.1+2-LTS", "file_store": {"type": "synthetic-posix", "name": "synthetic-gate-only"},
                   "filesystem_provider": "sun.nio.fs.LinuxFileSystemProvider", "native_directory": "/synthetic-gate-only/city-food-save-failures/" + phase + "/native-data",
                   "started": "2026-12-08T17:00:00Z", "finished": "2026-12-08T17:00:01Z", "owner_files": deepcopy(gate.OWNER_FILES),
                   "target_owner": target, "original_owners_retained": True, "arrival_and_mapping_declared": True,
                   "driver_materialization_claimed": False, "initial_accounted_money": 1_001_100, "initial_accounted_bread": 32,
                   "startup_wage": {"source_before": 1000, "driver_before": 100, "source_after": 998, "driver_after": 102,
                                    "amount": 2, "food_money_before": 1100, "food_money_after": 1100, "paid_until": 1200},
                   "manifest": deepcopy(MANIFEST), "snapshots": {}, "actions": fixture_actions(phase), "failed_save_attempts": 2,
                   "permissions": {"original": ["OWNER_EXECUTE", "OWNER_READ", "OWNER_WRITE"], "blocked": ["OWNER_EXECUTE", "OWNER_READ"],
                                   "restored": ["OWNER_EXECUTE", "OWNER_READ", "OWNER_WRITE"]}, "permissions_restored": True}
            before_live, before_saved, failed_live, failed_saved = BOUNDARIES[phase]
            states = {"baseline": (NOT, NOT), "before": (before_live, before_saved), "failed": (failed_live, failed_saved),
                      "repeated": (failed_live, failed_saved), "retried": (failed_live, failed_live), "completed": (PAID, PAID)}
            for name, (live_state, saved_state) in states.items():
                folder = directory / name; folder.mkdir()
                live = domains(live_state, driver); saved = domains(saved_state, driver)
                self.payloads[(phase, name)] = (deepcopy(live), deepcopy(saved))
                (folder / "live-food.json").write_bytes(encoded(live[0])); (folder / "live-city.json").write_bytes(encoded(live[1]))
                for owner in gate.OWNER_FILES: (folder / (owner + ".dat")).write_bytes(owner_bytes(*saved, owner))
                dirty = {"food": False, "society": False}
                if name in ("failed", "repeated"): dirty[target] = True
                if name == "before" and phase == "ready": dirty["food"] = True
                row["snapshots"][name] = {"sha256": {filename: gate.digest(folder / filename) for filename in gate.FILES},
                                           "live": summary(live_state), "primary": summary(saved_state), "dirty": dirty}
            before = row["snapshots"]["before"]["sha256"]
            row["preconditions"] = {"regular_original_primaries": True, "distinct_primary_files": True, "both_primary_force_succeeded": True,
                                    "both_primary_reads_succeeded": True, "temporary_creation_exception": "java.nio.file.AccessDeniedException",
                                    "owner_sha256": {owner: before[owner + ".dat"] for owner in gate.OWNER_FILES}}
            row["native_failures"] = []
            for attempt in (1, 2):
                file = row["native_directory"] + "/" + (f".hg-society-{attempt}.tmp" if target == "society" else f"huntersgates_food_economy.dat{attempt}.neoforge-tmp")
                stack = ["java.base/java.nio.file.Files.createTempFile(Files.java:1)",
                         "TRANSFORMER/com.huntersandgates.society.AtomicSocietySave.write(AtomicSocietySave.java:2)" if target == "society" else "TRANSFORMER/net.neoforged.neoforge.common.IOUtilities.atomicWrite(IOUtilities.java:2)",
                         "TRANSFORMER/net.minecraft.world.level.saveddata.SavedData.huntersgates$atomicSocietyFile(SavedData.java:3)" if target == "society" else "TRANSFORMER/net.minecraft.world.level.saveddata.SavedData.lambda$save$0(SavedData.java:3)"]
                failure = {"action": "failed" if attempt == 1 else "repeated", "exception_class": "java.nio.file.AccessDeniedException",
                           "file": file, "target_primary": row["native_directory"] + "/" + gate.OWNER_FILES[target],
                           "original_native_writer": True, "writer": "AtomicSocietySave.write" if target == "society" else "IOUtilities.atomicWrite",
                           "logger": "SyntheticNativeLogger", "thread": "synthetic-gate-thread", "message": "Synthetic writer exception schema",
                           "stack": stack, "log_file": f"native-failure-{attempt}.log"}
                log = directory / failure["log_file"]
                log.write_text(failure["exception_class"] + ": " + file + "\n" + "".join("\tat " + frame + "\n" for frame in stack))
                failure["log_sha256"] = gate.digest(log); row["native_failures"].append(failure)
            completed = row["snapshots"]["completed"]["sha256"]
            row["completed_replay"] = {"unchanged": True, "owner_sha256": {owner: completed[owner + ".dat"] for owner in gate.OWNER_FILES},
                                       "live_food_sha256": completed["live-food.json"], "live_city_sha256": completed["live-city.json"]}
            for owner, filename in gate.OWNER_FILES.items(): shutil.copyfile(directory / "completed" / (owner + ".dat"), directory / "native-data" / filename)
            self.rows[phase] = row
        self.save()

    def save(self):
        for phase, row in self.rows.items(): (self.root / phase / "result.json").write_bytes(encoded(row))

    def verify(self, source=SOURCE):
        self.save(); return gate.verify_run(self.root, self.xml, source, "Linux")

    def rehash(self, phase, snapshot, filename):
        self.rows[phase]["snapshots"][snapshot]["sha256"][filename] = gate.digest(self.root / phase / snapshot / filename)

    def rewrite(self, phase, snapshot, filename, change):
        live = filename.startswith("live-"); domain = 0 if filename in ("food.dat", "live-food.json") else 1
        values = deepcopy(self.payloads[(phase, snapshot)][0 if live else 1]); change(values[domain])
        raw = encoded(values[domain]) if live else owner_bytes(*values, "food" if domain == 0 else "society")
        (self.root / phase / snapshot / filename).write_bytes(raw); self.rehash(phase, snapshot, filename)


class NativeSaveFailureGateTest(unittest.TestCase):
    def control(self, mutate, message=None):
        with tempfile.TemporaryDirectory() as temporary:
            fixture = Artifact(Path(temporary)); mutate(fixture)
            if message:
                with self.assertRaisesRegex(ValueError, message): fixture.verify()
            else:
                with self.assertRaises(ValueError): fixture.verify()

    def test_all_four_synthetic_phases_and_local_source_boundary(self):
        with tempfile.TemporaryDirectory() as temporary:
            fixture = Artifact(Path(temporary)); result = fixture.verify()
            self.assertEqual((result["native_cases"], result["failed_native_writes"], result["decoded_owner_snapshots"]), (4, 8, 48))
            for phase in result["phases"]:
                self.assertEqual(phase["completed"]["source_balance"], 1030)
                self.assertEqual(phase["completed"]["accounted_money"], 1_001_100)
            for row in fixture.rows.values(): row["source_sha"] = "local"
            self.assertEqual(fixture.verify(None)["source_sha"], "local")
            with self.assertRaisesRegex(ValueError, "Local or foreign"): fixture.verify()

    def test_rejects_missing_duplicate_extra_failed_skipped_native_cases(self):
        for mode in ("empty", "duplicate", "extra", "failure", "skipped", "count"):
            def mutate(fixture, mode=mode):
                tree = ET.parse(fixture.xml); suite = tree.getroot()
                if mode == "empty": suite.clear()
                elif mode == "duplicate": suite[1].set("name", suite[0].get("name"))
                elif mode == "extra": ET.SubElement(suite, "testcase", {"name": "foreign", "classname": "huntersgates:empty"})
                elif mode == "count": suite.set("tests", "0")
                else: ET.SubElement(suite[0], mode)
                tree.write(fixture.xml)
            with self.subTest(mode=mode): self.control(mutate)

    def test_rejects_wrong_source_runtime_and_reused_identity(self):
        changes = {"source_sha": "b" * 40, "process_id": 54321, "os": "Windows", "java": "17.0.1", "phase": "ready",
                   "run": str(uuid.UUID(int=102)), "driver": str(uuid.UUID(int=202)), "scope": "synthetic success", "status": "failed"}
        for key, value in changes.items():
            with self.subTest(key=key): self.control(lambda f, k=key, v=value: f.rows["reservation"].__setitem__(k, v))

    def test_rejects_missing_corrupt_and_rehashed_payloads(self):
        for mode in ("missing", "nbt", "json", "duplicate_json", "oversized"):
            def mutate(f, mode=mode):
                filename = "food.dat" if mode in ("missing", "nbt", "oversized") else "live-food.json"
                path = f.root / "reservation/failed" / filename
                if mode == "missing": path.unlink()
                else:
                    path.write_bytes(b"x" * (8 * 1024 * 1024 + 1) if mode == "oversized" else b"bad original NBT" if mode == "nbt" else b'{' if mode == "json" else b'{"schema":1,"schema":1}')
                    f.rehash("reservation", "failed", filename)
            with self.subTest(mode=mode): self.control(mutate)

    def test_rejects_reported_summary_dirty_and_wage_forgeries(self):
        changes = [lambda f: f.rows["ack"]["snapshots"]["failed"]["live"].__setitem__("source_balance", 1030.0),
                   lambda f: f.rows["receiver"]["snapshots"]["failed"]["dirty"].__setitem__("society", False),
                   lambda f: f.rows["ready"]["snapshots"]["retried"]["dirty"].__setitem__("food", True),
                   lambda f: f.rows["reservation"]["startup_wage"].__setitem__("amount", 0)]
        for change in changes:
            with self.subTest(change=change): self.control(change)

    def test_rejects_forged_receipt_ack_and_manifest_position(self):
        self.control(lambda f: f.rewrite("receiver", "failed", "live-city.json", lambda c: c["businesses"][0]["lastFoodIntake"].__setitem__("payment", 64)))
        self.control(lambda f: f.rewrite("ack", "failed", "live-food.json", lambda food: food["citySupplyAcknowledgements"]["f/0/0/shop/0"]["position"].__setitem__("x", 11)))
        self.control(lambda f: f.rewrite("ready", "failed", "food.dat", lambda food: food["shipments"]["shipment:1"]["citySupply"].__setitem__("sequence", 2)))

    def test_rejects_duplicate_cargo_goods_and_balances_even_when_rehashed(self):
        for change in [lambda food: food["shipments"].__setitem__("shipment:2", deepcopy(food["shipments"]["shipment:1"])),
                       lambda food: food["businesses"]["warehouse"]["stock"].__setitem__("minecraft:bread", 16),
                       lambda food: food["businesses"]["warehouse"].__setitem__("balance", 1030),
                       lambda food: food["citizens"][next(iter(food["citizens"]))].__setitem__("balance", 104)]:
            with self.subTest(change=change): self.control(lambda f, change=change: f.rewrite("reservation", "failed", "live-food.json", change))
        self.control(lambda f: f.rewrite("receiver", "failed", "live-city.json", lambda city: city["publicFunds"][0].__setitem__("amount", 995032)))

    def test_failed_primary_rewrite_is_rejected_even_with_updated_hash(self):
        def mutate(f):
            p = f.root / "reservation/failed/food.dat"; p.write_bytes(gzip.compress(gzip.decompress(p.read_bytes()), mtime=1)); f.rehash("reservation", "failed", "food.dat")
        self.control(mutate, "Failed native save changed")

    def test_repeated_live_change_is_rejected_even_with_updated_hash(self):
        self.control(lambda f: f.rewrite("receiver", "repeated", "live-food.json", lambda food: food.__setitem__("now", 1)), "Retry repeated or changed")

    def test_repair_cannot_write_opposite_owner_or_keep_stale_primary(self):
        def opposite(f):
            p = f.root / "ack/retried/society.dat"; p.write_bytes(gzip.compress(gzip.decompress(p.read_bytes()), mtime=1)); f.rehash("ack", "retried", "society.dat")
        self.control(opposite, "opposite original owner")
        def stale(f):
            shutil.copyfile(f.root / "ready/before/food.dat", f.root / "ready/retried/food.dat"); f.rehash("ready", "retried", "food.dat")
        self.control(stale)

    def test_rejects_permissions_precondition_canary_or_fresh_driver_substitution(self):
        changes = [lambda f: f.rows["receiver"]["permissions"]["blocked"].append("OWNER_WRITE"),
                   lambda f: f.rows["ack"]["permissions"].__setitem__("restored", ["OWNER_READ"]),
                   lambda f: f.rows["ready"]["preconditions"].__setitem__("both_primary_force_succeeded", False),
                   lambda f: f.rows["reservation"]["preconditions"].__setitem__("temporary_creation_exception", "java.io.IOException"),
                   lambda f: next(a for a in f.rows["receiver"]["actions"] if a["name"] == "repair").__setitem__("fresh_driver_predicate_called", True)]
        for change in changes:
            with self.subTest(change=change): self.control(change)

    def test_rejects_missing_or_substitute_native_writer_exceptions(self):
        self.control(lambda f: f.rows["ack"]["native_failures"].pop())
        self.control(lambda f: f.rows["ready"]["native_failures"][0].__setitem__("file", f.rows["ready"]["native_directory"] + "/permission-probe-1.tmp"))
        def mutate(f):
            row = f.rows["receiver"]["native_failures"][0]
            row["stack"][1] = "synthetic.SubstituteWriter.write(Other.java:2)"
            log = f.root / "receiver" / row["log_file"]
            log.write_text(row["exception_class"] + ": " + row["file"] + "\n" + "".join("\tat " + s + "\n" for s in row["stack"]))
            row["log_sha256"] = gate.digest(log)
        self.control(mutate, "original native atomic save writer")

    def test_rejects_changed_exception_log_even_with_updated_digest(self):
        def mutate(f):
            row = f.rows["reservation"]["native_failures"][0]; path = f.root / "reservation" / row["log_file"]
            path.write_text(path.read_text() + "\tat synthetic.AddedFrame.run(Other.java:1)\n"); row["log_sha256"] = gate.digest(path)
        self.control(mutate, "log and actual stack witness disagree")

    def test_rejects_changed_replay_and_final_original_primary(self):
        self.control(lambda f: f.rows["ack"]["completed_replay"]["owner_sha256"].__setitem__("food", "0" * 64))
        def mutate(f):
            p = f.root / "receiver/native-data" / gate.OWNER_FILES["society"]
            p.write_bytes(gzip.compress(gzip.decompress(p.read_bytes()), mtime=1))
        self.control(mutate, "Post-replay original primary changed")

    def test_rejects_linked_evidence_path_escape_and_output_overwrite(self):
        def linked(f):
            p = f.root / "reservation/failed/food.dat"; p.unlink(); p.symlink_to(f.root / "reservation/before/food.dat")
        self.control(linked)
        self.control(lambda f: f.rows["reservation"]["native_failures"][0].__setitem__("log_file", "../foreign.log"))
        with tempfile.TemporaryDirectory() as temporary:
            f = Artifact(Path(temporary)); output = Path(temporary) / "retained.json"; output.write_text("original evidence")
            result = subprocess.run([sys.executable, str(ROOT / "tools/verify_city_food_save_failures.py"), "--root", str(f.root),
                                     "--xml", str(f.xml), "--source", SOURCE, "--require-os", "Linux", "--output", str(output)], capture_output=True, text=True)
            self.assertNotEqual(result.returncode, 0); self.assertEqual(output.read_text(), "original evidence")


if __name__ == "__main__":
    unittest.main()
