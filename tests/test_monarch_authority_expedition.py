"""Synthetic receipt-parser controls; none of these fixtures is native journey acceptance."""
import copy
import gzip
import hashlib
import json
from pathlib import Path
import struct
import tempfile
import unittest
import uuid

from tools import verify_monarch_authority_expedition as verify


def ident(label):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "synthetic-parser-control/" + label))


def n(kind, value):
    return verify.Nbt(kind, value)


def uid(value):
    return n(11, struct.unpack(">4i", uuid.UUID(value).bytes))


def comp(value):
    return n(10, value)


def listing(value):
    return n(9, tuple(comp(item) for item in value))


def string(value):
    return n(8, value)


def write_nbt(root):
    def utf(value):
        data = value.encode("utf-8")
        return struct.pack(">H", len(data)) + data
    def payload(tag):
        if tag.kind in (1, 3, 4):
            return struct.pack({1: ">b", 3: ">i", 4: ">q"}[tag.kind], tag.value)
        if tag.kind == 8:
            return utf(tag.value)
        if tag.kind == 11:
            return struct.pack(">i", len(tag.value)) + b"".join(struct.pack(">i", word) for word in tag.value)
        if tag.kind == 9:
            kind = tag.value[0].kind if tag.value else 0
            assert all(item.kind == kind for item in tag.value)
            return struct.pack(">Bi", kind, len(tag.value)) + b"".join(payload(item) for item in tag.value)
        if tag.kind == 10:
            return b"".join(bytes([item.kind]) + utf(name) + payload(item) for name, item in tag.value.items()) + b"\0"
        raise AssertionError(tag.kind)
    return gzip.compress(b"\x0a\0\0" + payload(comp(root)), mtime=0)


def fact(value):
    result = {"event": uid(value["event"]), "objective": string(value["objective"]),
              "encounter": uid(value["encounter"]), "tick": n(4, value["tick"])}
    for name in ("target", "native_cast"):
        if value.get(name) is not None:
            result[name] = uid(value[name])
    return result


class EvidenceFixture:
    def __init__(self, temporary):
        self.directory = Path(temporary) / verify.WORLD
        self.directory.mkdir()
        self.owner = ident("owner")
        self.holder = "PLAYER:" + self.owner
        self.fragment, self.attunement, self.consumption = map(ident, ("starting-fragment", "attunement", "consumption"))
        self.row = {
            "schema": 1, "scope": verify.SCOPE, "test": verify.TEST, "world_directory": verify.WORLD,
            "run": ident("fresh-world"), "result": "pass", "holder": self.holder, "monarch": "void",
            "prerequisites": {"earned_transcendent_system_job_change": "explicit_fixture",
                "starting_fragment": "explicit_fixture_native_physical_issue", "native_divine_blade": "explicit_fixture",
                "entrant_stats": "explicit_fixture_3000", "entrant_invulnerability": True, "navigation": "explicit_player_only",
                "difficulty_acceptance": False, "default_rarity_acceptance": False},
            "starting_fragment": self.fragment, "original_attunement": self.attunement, "original_consumption": self.consumption,
            "starting_fragment_consumed_once": True, "native_instances_distinct": True, "native_time_unmodified": True,
            "boss_health_ai_protection_unmodified": True, "trial_facts_synthetic": False, "world_owner_disk_readback": True,
            "native_deposit_disk_readback": True, "full_server_restart": False, "navigation_moves": 20, "bounded_pose_searches": 4,
            "stages": [], "actual_paid_casts": [], "actual_native_discoveries": [], "native_checkpoints": {},
        }
        self.saves = {}
        self.authority = {"schema": n(3, 1), "revision": n(4, 30),
                          "settings": comp({"discovery_per_million": n(3, 1_000_000)})}
        fragments, transactions, discoveries, attempts = [], [], [], []
        self.custody = {"kind": string("PLAYER_INVENTORY"), "owner": uid(self.owner), "container": uid(self.owner)}
        provenance = self.provenance(ident("starting-event"), "fixture_fragment_custody", ident("starting-encounter"), 5, "minecraft:overworld")
        fragments.append(self.fragment_row(self.fragment, "void", provenance, consumed=True))
        issue = self.transaction(ident("starting-issue"), self.fragment, "ISSUE", 0, 5)
        consumed = self.transaction(self.consumption, self.fragment, "CONSUME", 1, 20, self.attunement)
        transactions.extend([issue, consumed])
        discoveries.append({"provenance": comp(provenance), "fragment": uid(self.fragment), "transaction": issue["id"]})
        attuned_fact = {"event": ident("attunement-fact"), "objective": "authority_void_attuned_original_v1",
                        "encounter": verify.derived("authority_attunement:" + self.attunement), "target": self.fragment,
                        "native_cast": None, "tick": 15}
        attempts.append(self.attempt(self.attunement, "ATTUNED", 10, 20, [attuned_fact]))
        self.saves["attuned-player.dat"] = self.player([], consumed, "CONSUMED", 2)
        inventory = []
        for number, stage in enumerate(("PARTIAL", "COMPLETE"), 1):
            value = self.stage(number, stage)
            self.row["stages"].append(value)
            attempts.append(self.attempt(value["attempt"], stage, value["started_at"], value["ended_at"], value["facts"]))
            event = verify.derived("huntersgates:authority_exceptional_boss_v1/" + value["instance"])
            fragment, txid = ident(stage + "-fragment"), ident(stage + "-issuance")
            monarch = verify.native_monarch(value["seed"], value["instance"])
            provenance = self.provenance(event, "native_absolute_being_boss_v1", value["instance"], value["ended_at"])
            fragments.append(self.fragment_row(fragment, monarch, provenance, consumed=False))
            tx = self.transaction(txid, fragment, "ISSUE", 0, value["ended_at"])
            transactions.append(tx)
            discoveries.append({"provenance": comp(provenance), "fragment": uid(fragment), "transaction": uid(txid)})
            observed = {"instance": value["instance"], "fragment": fragment, "monarch": monarch,
                        "native_transaction": txid, "native_receipt": verify.uid(tx, "native_receipt"),
                        "configured_chance_per_million": 1_000_000, "default_rarity_test": False}
            self.row["actual_native_discoveries"].append(observed)
            mark = {"schema": n(3, 1), "fragment": uid(fragment), "event": uid(event), "monarch": string(monarch),
                    "revision": n(4, 1), "transaction": uid(txid), "receipt": tx["native_receipt"]}
            inventory.append({"Slot": n(1, number - 1), "id": string("huntersgates:authority_fragment"), "count": n(3, 1),
                "components": comp({"minecraft:custom_data": comp({"huntersgates:authority_fragment": comp(mark)})})})
            self.saves[stage.lower() + "-player.dat"] = self.player(copy.deepcopy(inventory), tx, "ISSUED", 1)
        progress = {"holder": string(self.holder), "monarch": string("void"), "fragment": uid(self.fragment), "attunement": uid(self.attunement),
                    "partial": uid(self.row["stages"][0]["attempt"]), "complete": uid(self.row["stages"][1]["attempt"])}
        self.authority.update(fragments=listing(fragments), transactions=listing(transactions), discoveries=listing(discoveries),
                              attempts=listing(attempts), progress=listing([progress]))
        self.saves["world-policy.dat"] = {"data": comp({"authority_v1": comp(self.authority)})}
        receipts = []
        for number, stage in enumerate(self.row["stages"]):
            cells = [{"x": n(3, 4000 + number * 100 + index), "y": n(3, 96), "z": n(3, 4000),
                      "metal": string("ASTRALITE" if index < 12 else "VOIDSTEEL" if index < 18 else "PRIMORDIUM")} for index in range(20)]
            receipts.append({"instance": uid(stage["instance"]), "dimension": string(verify.DIMENSION), "threat": n(3, 9), "blocks": n(3, 20),
                             "confirmed_cells": listing(cells), "original_cells": listing([])})
        self.deposits = {"schema": n(3, 3), "receipts": listing(receipts)}
        self.saves["gate-deposits.dat"] = {"data": comp(self.deposits)}
        profile = "pack-cities-transport-society-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"
        test_prefix = "addon/build/classes/java/gameTest-" + profile + "/com/huntersandgates/test/"
        sources = {*verify.shared.MANIFEST_SOURCES, *verify.EXTRA_SOURCES}
        classes = {test_prefix + "NativeSocietyGodAcquisitionGameTests.class", test_prefix + "mixin/DiagnosticGameTestFilterMixin.class",
                   test_prefix + "NativeSocietyMonarchVoidExpeditionGameTests.class", test_prefix + "NativeSocietyMonarchVoidExpeditionGameTests$Fixture.class"}
        classes.update(source.replace("addon/src/main/java/", "addon/build/classes/java/main/")[:-5] + ".class"
                       for source in sources if source.startswith("addon/src/main/java/") and source.endswith(".java"))
        self.manifest = {"schema": 1, "fresh_world_run": self.row["run"], "runtime_profile": profile,
                         "source_files": {name: "a" * 64 for name in sorted(sources)}, "compiled_files": {name: "b" * 64 for name in sorted(classes)}}
        self.xml = f'<testsuite tests="1" failures="0" errors="0"><testcase name="{verify.TEST}" classname="huntersgates:empty"/></testsuite>'
        self.flush()

    def provenance(self, event, source, instance, tick, dimension=verify.DIMENSION):
        return {"event": uid(event), "source": string(source), "encounter": uid(instance), "tick": n(4, tick), "dimension": string(dimension)}

    def fragment_row(self, fragment, monarch, provenance, *, consumed):
        return {"id": uid(fragment), "monarch": string(monarch), "provenance": comp(provenance), "custody": comp(self.custody),
                "revision": n(4, 2 if consumed else 1), "issued": n(1, 1), "consumed": n(1, int(consumed))}

    def transaction(self, txid, fragment, kind, revision, tick, attempt=None):
        row = {"id": uid(txid), "fragment": uid(fragment), "kind": string(kind), "status": string("COMMITTED"),
               "expected_revision": n(4, revision), "native_receipt": uid(ident(txid + "-receipt")), "started_at": n(4, tick), "ended_at": n(4, tick),
               "from" if kind == "CONSUME" else "to": comp(self.custody)}
        if attempt:
            row["attempt"] = uid(attempt)
        return row

    def attempt(self, attempt, stage, start, end, facts):
        return {"id": uid(attempt), "holder": string(self.holder), "monarch": string("void"), "stage": string(stage), "fragment": uid(self.fragment),
                "started_at": n(4, start), "ended_at": n(4, end), "status": string("COMPLETED"), "consumed_by": uid(self.consumption),
                "facts": listing([fact(value) for value in facts]), "qualifying": listing([{"event": uid(value["event"])} for value in facts])}

    def player(self, inventory, transaction, role, revision):
        txid = verify.uid(transaction, "id")
        marker = {"schema": n(3, 1), "transaction": transaction["id"], "fragment": transaction["fragment"], "receipt": transaction["native_receipt"],
                  "revision": n(4, revision), "role": string(role)}
        return {"UUID": uid(self.owner), "Inventory": listing(inventory),
                "NeoForgeData": comp({"huntersgates:authority_custody": comp({txid: comp(marker)})})}

    def stage(self, number, stage):
        start, end = (100, 200) if number == 1 else (300, 500)
        instance, attempt, boss = ident(stage + "-instance"), ident(stage + "-attempt"), ident(stage + "-boss")
        prefix = "authority_void_" + stage.lower() + "/"
        value = {"stage": stage, "instance": instance, "attempt": attempt, "gate": ident(stage + "-gate"), "boss": boss, "seed": number * 101,
                 "dungeon": verify.DUNGEON, "dimension": verify.DIMENSION, "encounter": "r1:boss:native_wave", "marker": "boss_0_0",
                 "started_at": start, "ended_at": end, "native_started_at": start + 5, "native_ticks": end - start,
                 "boss_original_health": 1000, "boss_original_max_health": 1000, "boss_ai_and_health_unmodified": True,
                 "native_hits": 100, "native_player_attacks": 102, "native_melee_damage": 1100, "native_deaths": 1, "native_drops": 1,
                 "native_solo_power": 30_000, "native_solo_requirement": 20_000}
        facts = [{"event": attempt, "objective": prefix + "expedition_v1", "encounter": instance, "target": self.owner, "native_cast": None, "tick": start}]
        names = ("spatial_evasion", "boundary_contains") if number == 1 else ("first_spatial_evasion", "first_boundary", "second_spatial_evasion", "second_boundary")
        ticks = (start + 10, start + 30) if number == 1 else (start + 10, start + 30, start + 100, start + 120)
        for index, (name, tick) in enumerate(zip(names, ticks, strict=True)):
            ability = verify.EVASION if index % 2 == 0 else verify.DOMAIN
            cast = ident(stage + "-cast-" + str(index)); target = ident(stage + "-target-" + str(index // 2))
            self.row["actual_paid_casts"].append({"expedition": number, "native_cast": cast, "ability": ability,
                "native_tick": tick + 5, "world_tick": tick, "holder": self.holder, "dimension": verify.DIMENSION,
                "payment_kind": "PLAYER_MANA", "borrowed": False, "mana_before": 1000, "mana_after": 990, "paid": 10,
                "actual_movement": 10 if index % 2 == 0 else 0})
            facts.extend([{"event": verify.derived("authority_payment:" + cast), "objective": verify.MANA + ability, "encounter": instance,
                           "target": self.owner, "native_cast": cast, "tick": tick},
                          {"event": ident(stage + "-goal-" + str(index)), "objective": prefix + name, "encounter": instance,
                           "target": target, "native_cast": cast, "tick": tick}])
        facts.append({"event": verify.derived("authority_terminal:" + self.holder + ":" + instance), "objective": prefix + "exceptional_defeat_v1",
                      "encounter": instance, "target": boss, "native_cast": None, "tick": end})
        value["facts"] = facts
        return value

    def flush(self):
        for name, save in self.saves.items():
            data = write_nbt(save)
            (self.directory / name).write_bytes(data)
            native = "world/playerdata/" + self.owner + ".dat" if name.endswith("-player.dat") else (
                "world/data/huntersgates_world_powers.dat" if name == "world-policy.dat" else "world/data/huntersgates_gate_deposits.dat")
            self.row["native_checkpoints"][name] = {"bytes": len(data), "nbt_accounted_bytes": 10_000,
                "sha256": hashlib.sha256(data).hexdigest(), "native_path": native}
        (self.directory / verify.EVIDENCE).write_text(json.dumps(self.row))
        (self.directory / verify.MANIFEST).write_text(json.dumps(self.manifest))
        (self.directory / "fresh-world.marker").write_text(self.row["run"] + "\n")
        (self.directory / "gametest-results.xml").write_text(self.xml)


class ExpeditionEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.fixture = EvidenceFixture(self.temp.name)

    def rejected(self):
        self.fixture.flush()
        with self.assertRaises((ValueError, KeyError)):
            verify.verify_run(self.fixture.directory)

    def test_complete_synthetic_parser_control_is_explicitly_not_native_acceptance(self):
        result, files = verify.verify_run(self.fixture.directory)
        self.assertEqual(result["earned_stages"], ["PARTIAL", "COMPLETE"])
        self.assertEqual(result["actual_native_discoveries"], 2)
        self.assertFalse(result["workspace_bytes_verified"])
        self.assertFalse(result["default_rarity_acceptance"])
        self.assertFalse(result["difficulty_acceptance"])
        self.assertEqual(len(files), 9)

    def test_empty_skipped_failed_or_duplicate_native_cases_fail(self):
        original = self.fixture.xml
        for value in ("<testsuite/>", original.replace("/>", "><skipped/></testcase>"),
                      original.replace("failures=\"0\"", "failures=\"1\""),
                      original.replace("</testsuite>", f'<testcase name="{verify.TEST}" classname="huntersgates:empty"/></testsuite>')):
            with self.subTest(xml=value):
                self.fixture.xml = value
                self.rejected()

    def test_another_fresh_world_marker_fails(self):
        (self.fixture.directory / "fresh-world.marker").write_text(ident("old-run"))
        with self.assertRaisesRegex(ValueError, "different fresh world"):
            verify.verify_run(self.fixture.directory)

    def test_stale_source_manifest_or_missing_actual_trial_class_fails(self):
        self.fixture.manifest["fresh_world_run"] = ident("old-source-run")
        self.rejected()
        self.fixture.manifest["fresh_world_run"] = self.fixture.row["run"]
        key = next(key for key in self.fixture.manifest["compiled_files"] if key.endswith("MonarchAuthorityTrials.class"))
        del self.fixture.manifest["compiled_files"][key]
        self.rejected()

    def test_current_source_and_loaded_class_bytes_must_match_complete_manifest(self):
        root = Path(self.temp.name) / "synthetic-checkout"
        for kind in ("source_files", "compiled_files"):
            for relative in self.fixture.manifest[kind]:
                path = root / relative
                path.parent.mkdir(parents=True, exist_ok=True)
                data = ("explicit parser-only bytes: " + relative).encode()
                path.write_bytes(data)
                self.fixture.manifest[kind][relative] = hashlib.sha256(data).hexdigest()
        self.fixture.flush()
        result, _ = verify.verify_run(self.fixture.directory, root)
        self.assertTrue(result["workspace_bytes_verified"])
        extra = root / "addon/src/main/java/Unrecorded.java"
        extra.write_text("unrecorded source")
        with self.assertRaisesRegex(ValueError, "source/resource inventory"):
            verify.verify_run(self.fixture.directory, root)
        extra.unlink()
        extra_class = root / "addon/build/classes/java/main/Stale.class"
        extra_class.write_bytes(b"stale compiled class")
        with self.assertRaisesRegex(ValueError, "class inventory"):
            verify.verify_run(self.fixture.directory, root)
        extra_class.unlink()
        changed = root / "addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityTrials.java"
        changed.write_text("different current source")
        with self.assertRaisesRegex(ValueError, "bytes changed"):
            verify.verify_run(self.fixture.directory, root)

    def test_original_checkpoint_byte_tampering_fails(self):
        path = self.fixture.directory / "world-policy.dat"
        path.write_bytes(path.read_bytes() + b"tampered")
        with self.assertRaisesRegex(ValueError, "bytes were replaced"):
            verify.verify_run(self.fixture.directory)

    def test_receipt_semantics_fail_even_after_attacker_recomputes_checkpoint_hash(self):
        transaction = self.fixture.authority["transactions"].value[1].value
        transaction["native_receipt"] = uid(ident("substituted-consumption-receipt"))
        self.rejected()

    def test_issuance_and_consumption_cannot_happen_after_completed_attunement(self):
        transactions = self.fixture.authority["transactions"].value
        for index in (0, 1):
            with self.subTest(transaction=index):
                row = transactions[index].value
                original = copy.deepcopy(row)
                row["started_at"], row["ended_at"] = n(4, 1_000_000), n(4, 1_000_001)
                self.rejected()
                row.clear(); row.update(original)

    def test_consumption_cannot_precede_its_original_attunement_fact(self):
        row = self.fixture.authority["transactions"].value[1].value
        row["started_at"] = n(4, 14)
        self.rejected()

    def test_starting_discovery_requires_its_own_actual_issuance(self):
        row = self.fixture.authority["discoveries"].value[0].value
        row["transaction"] = uid(ident("absent-starting-issuance"))
        self.rejected()

    def test_attunement_cannot_reuse_a_later_native_fact_event(self):
        attempt = self.fixture.authority["attempts"].value[0].value
        reused = uid(self.fixture.row["stages"][0]["attempt"])
        attempt["facts"].value[0].value["event"] = reused
        attempt["qualifying"].value[0].value["event"] = reused
        self.rejected()

    def test_discovery_custody_cannot_be_committed_after_its_terminal_callback(self):
        row = self.fixture.authority["transactions"].value[2].value
        row["ended_at"] = n(4, 210)
        self.rejected()

    def test_second_physical_original_is_not_duplicated_or_revised(self):
        inventory = self.fixture.saves["complete-player.dat"]["Inventory"].value
        inventory[0].value["count"] = n(3, 2)
        self.rejected()

    def test_consumed_starting_fragment_cannot_reappear(self):
        fragment = self.fixture.authority["fragments"].value[0].value
        fragment["consumed"] = n(1, 0)
        fragment["revision"] = n(4, 1)
        self.rejected()

    def test_pre_admission_free_and_borrowed_native_payments_fail(self):
        original = copy.deepcopy(self.fixture.row["actual_paid_casts"][0])
        for name, value in (("world_tick", 100), ("native_tick", 105), ("paid", 0), ("borrowed", True), ("payment_kind", "COMPATIBILITY")):
            with self.subTest(name=name):
                self.fixture.row["actual_paid_casts"][0] = {**original, name: value}
                self.rejected()

    def test_complete_cannot_reuse_partial_instance_or_first_target(self):
        stage = self.fixture.row["stages"][1]
        stage["instance"] = self.fixture.row["stages"][0]["instance"]
        self.rejected()
        stage["instance"] = ident("COMPLETE-instance")
        goals = {value["objective"].split("/")[-1]: value for value in stage["facts"] if value["objective"].startswith("authority_void_complete/")}
        goals["second_spatial_evasion"]["target"] = goals["first_spatial_evasion"]["target"]
        goals["second_boundary"]["target"] = goals["first_spatial_evasion"]["target"]
        self.rejected()

    def test_boss_receipt_cannot_finish_an_idle_or_wrong_target_trial(self):
        stage = self.fixture.row["stages"][0]
        terminal = stage["facts"][-1]
        terminal["target"] = ident("replacement-boss")
        self.rejected()
        terminal["target"] = stage["boss"]
        stage["ended_at"] += 3000; stage["native_ticks"] += 3000; terminal["tick"] += 3000
        self.rejected()

    def test_discovery_identity_and_rarity_are_not_relabelled(self):
        discovery = self.fixture.row["actual_native_discoveries"][0]
        original = discovery["monarch"]
        discovery["monarch"] = next(value for value in verify.MONARCHS if value != original)
        self.rejected()
        discovery["monarch"] = original; discovery["default_rarity_test"] = True
        self.rejected()

    def test_native_save_cannot_claim_complete_using_partial_attempt(self):
        progress = self.fixture.authority["progress"].value[0].value
        progress["complete"] = progress["partial"]
        self.rejected()

    def test_native_saved_facts_cannot_be_replaced_while_json_claims_success(self):
        attempt = self.fixture.authority["attempts"].value[2].value
        attempt["facts"].value[-1].value["target"] = uid(ident("foreign-native-boss"))
        self.rejected()

    def test_actual_native_deposit_allocation_is_required_for_both_instances(self):
        receipts = self.fixture.deposits["receipts"].value
        cells = receipts[1].value["confirmed_cells"].value
        receipts[1].value["confirmed_cells"] = n(9, cells[:-1] + (cells[0],))
        self.rejected()

    def test_missing_native_inventory_receipt_fails_even_with_matching_hash(self):
        self.fixture.saves["partial-player.dat"]["NeoForgeData"] = comp({"huntersgates:authority_custody": comp({})})
        self.rejected()

    def test_nbt_rejects_duplicate_keys_truncation_and_extra_root_bytes(self):
        for data in (b"\x0a\0\0\x03\0\x01x\0\0\0\1\x03\0\x01x\0\0\0\2\0", b"\x0a\0\0", b"\x0a\0\0\0trailing"):
            with self.subTest(data=data), self.assertRaises(ValueError):
                verify.read_nbt(gzip.compress(data))

    def test_json_rejects_duplicate_fields_and_nonfinite_values(self):
        for raw in (b'{"schema":1,"schema":1}', b'{"tick":NaN}'):
            with self.subTest(raw=raw), self.assertRaises(ValueError):
                verify.document(raw)


if __name__ == "__main__":
    unittest.main()
