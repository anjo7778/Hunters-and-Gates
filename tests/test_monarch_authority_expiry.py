"""Independent synthetic parser/tamper controls; these are not native expiry acceptance."""
import copy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from tools import verify_monarch_authority_expiry as verify
from tests.test_monarch_authority_expedition import EvidenceFixture, ident, n, uid, comp, listing, string, write_nbt


class ExpiryFixture:
    def __init__(self, temporary):
        original = EvidenceFixture(temporary)
        self.directory = Path(temporary) / verify.WORLD
        self.directory.mkdir()
        self.owner, self.holder = original.owner, original.holder
        first = copy.deepcopy(original.row["actual_paid_casts"][0])
        later = {**first, "native_cast": ident("later-expiry-cast"), "world_tick": 360, "native_tick": 365}
        self.row = {"schema": 1, "scope": verify.SCOPE, "test": verify.TEST, "run": ident("fresh-expiry-world"),
                    "result": "pass", "holder": self.holder, "instance": original.row["stages"][0]["instance"],
                    "attempt": original.row["stages"][0]["attempt"], "fragment": original.fragment,
                    "trial_started": 100, "idle_started": 111, "authored_deadline": 350, "abandoned_at": 360,
                    "late_paid_cast_at": 360, "native_player_ticks_while_idle": 289,
                    "actual_paid_casts": [first, later], "facts_retained": 3, "prerequisites": verify.PREREQUISITES,
                    "native_checkpoints": {}, **verify.FLAGS}
        self.authority = original.authority
        self.attuned = self.authority["attempts"].value[0].value
        self.expired = self.authority["attempts"].value[1].value
        self.expired.update(status=string("ABANDONED"), ended_at=n(4, 360), qualifying=listing([]),
                            facts=n(9, self.expired["facts"].value[:3]))
        del self.expired["consumed_by"]
        for name, count in (("attempts", 2), ("fragments", 1), ("transactions", 2), ("discoveries", 1)):
            self.authority[name] = n(9, self.authority[name].value[:count])
        retained = self.authority["progress"].value[0].value
        del retained["partial"]; del retained["complete"]
        self.saves = {name: original.saves[name] for name in verify.CHECKPOINTS}
        self.manifest = original.manifest
        self.manifest["fresh_world_run"] = self.row["run"]
        self.manifest["source_files"][verify.SOURCE] = "a" * 64
        prefix = "addon/build/classes/java/gameTest-" + self.manifest["runtime_profile"] + "/com/huntersandgates/test/"
        for name in ("NativeSocietyMonarchAuthorityExpiryGameTests.class", "NativeSocietyMonarchAuthorityExpiryGameTests$Fixture.class"):
            self.manifest["compiled_files"][prefix + name] = "b" * 64
        self.xml = f'<testsuite failures="0" errors="0"><testcase name="{verify.TEST}" classname="huntersgates:empty"/></testsuite>'
        self.flush()

    def flush(self):
        for name, save in self.saves.items():
            data = write_nbt(save)
            (self.directory / name).write_bytes(data)
            original = "world/playerdata/" + self.owner + ".dat" if name == "attuned-player.dat" else "world/data/huntersgates_world_powers.dat"
            self.row["native_checkpoints"][name] = {"bytes": len(data), "sha256": hashlib.sha256(data).hexdigest(),
                    "native_path": original, "nbt_accounted_bytes": 10_000}
        (self.directory / verify.EVIDENCE).write_text(json.dumps(self.row))
        (self.directory / verify.MANIFEST).write_text(json.dumps(self.manifest))
        (self.directory / "gametest-results.xml").write_text(self.xml)
        (self.directory / "fresh-world.marker").write_text(self.row["run"] + "\n")


class ExpiryEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.fixture = ExpiryFixture(self.temp.name)

    def rejected(self):
        self.fixture.flush()
        with self.assertRaises((ValueError, KeyError)):
            verify.verify_run(self.fixture.directory)

    def test_synthetic_parser_control_is_explicitly_not_completed_native_expedition(self):
        result, files = verify.verify_run(self.fixture.directory)
        self.assertEqual((result["saved_stage"], result["saved_attempt_status"]), ("ATTUNED", "ABANDONED"))
        self.assertEqual(result["actual_paid_casts"], 2)
        self.assertFalse(result["workspace_bytes_verified"])
        self.assertFalse(result["completed_expedition_acceptance"])
        self.assertFalse(result["full_server_restart"])
        self.assertEqual(len(files), 6)

    def test_empty_skipped_failed_duplicate_and_other_native_case_are_rejected(self):
        original = self.fixture.xml
        for altered in ("<testsuite/>", original.replace("/>", "><skipped/></testcase>"),
                        original.replace('failures="0"', 'failures="1"'),
                        original.replace("</testsuite>", '<testcase name="duplicate"/></testsuite>'),
                        original.replace(verify.TEST, verify.native.TEST)):
            with self.subTest(xml=altered):
                self.fixture.xml = altered; self.rejected()

    def test_stale_marker_and_omitted_actual_expiry_class_fail(self):
        (self.fixture.directory / "fresh-world.marker").write_text(ident("old-expiry"))
        with self.assertRaisesRegex(ValueError, "different fresh world"):
            verify.verify_run(self.fixture.directory)
        key = next(name for name in self.fixture.manifest["compiled_files"] if name.endswith("MonarchAuthorityExpiryGameTests.class"))
        del self.fixture.manifest["compiled_files"][key]
        self.rejected()

    def test_current_source_and_loaded_class_bytes_and_inventory_are_required(self):
        root = Path(self.temp.name) / "synthetic-checkout"
        for kind in ("source_files", "compiled_files"):
            for relative in self.fixture.manifest[kind]:
                path = root / relative; path.parent.mkdir(parents=True, exist_ok=True)
                data = ("explicit parser-only bytes: " + relative).encode(); path.write_bytes(data)
                self.fixture.manifest[kind][relative] = hashlib.sha256(data).hexdigest()
        self.fixture.flush()
        self.assertTrue(verify.verify_run(self.fixture.directory, root)[0]["workspace_bytes_verified"])
        extra = root / "addon/build/classes/java/main/Unrecorded.class"
        extra.write_bytes(b"unexpected")
        with self.assertRaisesRegex(ValueError, "class inventory"):
            verify.verify_run(self.fixture.directory, root)
        extra.unlink()
        (root / verify.SOURCE).write_text("changed expiry source")
        with self.assertRaisesRegex(ValueError, "bytes changed"):
            verify.verify_run(self.fixture.directory, root)

    def test_authored_deadline_maintenance_cadence_and_event_count_cannot_change(self):
        original = copy.deepcopy(self.fixture.row)
        for name, value in (("authored_deadline", 351), ("abandoned_at", 350), ("abandoned_at", 370),
                            ("native_player_ticks_while_idle", 288), ("late_paid_cast_at", 359), ("facts_retained", 4)):
            with self.subTest(name=name, value=value):
                self.fixture.row = {**copy.deepcopy(original), name: value}; self.rejected()

    def test_free_borrowed_replayed_or_nonmoving_later_action_is_not_a_paid_negative_control(self):
        original = copy.deepcopy(self.fixture.row["actual_paid_casts"][1])
        for name, value in (("paid", 0), ("borrowed", True), ("native_cast", self.fixture.row["actual_paid_casts"][0]["native_cast"]),
                            ("actual_movement", 0), ("mana_after", 999), ("native_tick", 364)):
            with self.subTest(name=name):
                self.fixture.row["actual_paid_casts"][1] = {**original, name: value}; self.rejected()

    def test_rehashed_saved_later_cast_cannot_replace_original_earned_goal(self):
        goal = self.fixture.expired["facts"].value[2].value
        goal["native_cast"] = uid(self.fixture.row["actual_paid_casts"][1]["native_cast"])
        goal["tick"] = n(4, self.fixture.row["late_paid_cast_at"])
        self.rejected()

    def test_rehashed_active_or_completed_attempt_cannot_replace_abandonment(self):
        for value in ("ACTIVE", "COMPLETED"):
            with self.subTest(status=value):
                self.fixture.expired["status"] = string(value); self.rejected()

    def test_partial_grant_or_second_consumption_cannot_hide_in_native_owner(self):
        retained = self.fixture.authority["progress"].value[0].value
        retained["partial"] = uid(self.fixture.row["attempt"])
        self.rejected()
        del retained["partial"]
        txs = self.fixture.authority["transactions"].value
        self.fixture.authority["transactions"] = n(9, (*txs, comp(copy.deepcopy(txs[1].value))))
        self.rejected()

    def test_actual_player_marker_must_match_original_physical_consumption(self):
        self.fixture.authority["transactions"].value[1].value["native_receipt"] = uid(ident("forged-consumption-receipt"))
        self.rejected()

    def test_custody_chronology_and_starting_discovery_link_cannot_be_forged(self):
        tx = self.fixture.authority["transactions"].value[1].value
        tx["started_at"], tx["ended_at"] = n(4, 1000), n(4, 1001)
        self.rejected()
        tx["started_at"], tx["ended_at"] = n(4, 20), n(4, 20)
        self.fixture.authority["discoveries"].value[0].value["transaction"] = uid(ident("absent-original-issuance"))
        self.rejected()

    def test_attunement_event_cannot_replay_original_partial_header(self):
        event = uid(self.fixture.row["attempt"])
        self.fixture.attuned["facts"].value[0].value["event"] = event
        self.fixture.attuned["qualifying"].value[0].value["event"] = event
        self.rejected()

    def test_raw_checkpoint_replacement_fails_before_semantic_checks(self):
        path = self.fixture.directory / "world-policy.dat"
        path.write_bytes(path.read_bytes() + b"altered")
        with self.assertRaisesRegex(ValueError, "bytes were replaced"):
            verify.verify_run(self.fixture.directory)


if __name__ == "__main__":
    unittest.main()
