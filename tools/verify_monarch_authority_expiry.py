"""Verify the separate actual native-player idle-expiry regression and original saved journal.

The entrant, earned mastery and starting physical Fragment are explicit prerequisites.
This gate verifies automatic expiry and rejection of a later actual paid action. It
does not replace the separate two-expedition acceptance or claim a server restart.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path
import shutil
import xml.etree.ElementTree as ET

try:
    from tools import verify_monarch_authority_expedition as native
except ModuleNotFoundError:
    import verify_monarch_authority_expedition as native

ROOT = Path(__file__).resolve().parents[1]
TEST = "huntersgates:monarch_void_native_authority_idle_expiry"
WORLD = "gametest-monarch-authority-expiry"
SCOPE = "native_monarch_authority_player_idle_expiry"
EVIDENCE = "monarch-authority-expiry-evidence.json"
MANIFEST = "monarch-authority-expiry-source.json"
CHECKPOINTS = ("attuned-player.dat", "world-policy.dat")
SOURCE = "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyMonarchAuthorityExpiryGameTests.java"
PREREQUISITES = ("explicit earned mastery, System, Job Change, starting physical Fragment and controlled entrant; "
                 "original native gate and first paid trial outcome are real")
FLAGS = {"native_time_unmodified": True, "direct_tick_or_outcome_calls": False,
         "automatic_player_tick_abandonment": True, "later_paid_outcome_cannot_resume": True,
         "original_fragment_consumed_once": True, "world_owner_disk_readback": True,
         "partial_or_complete_granted": False, "completed_expedition_acceptance": False}
require, integer, identity = native.require, native.integer, native.identity
field, rows, uid = native.field, native.rows, native.uid


def verify_report(path: Path) -> dict:
    raw = native.shared.bounded_bytes(path)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected native XML declarations")
    root = ET.fromstring(raw)
    cases = list(root.iter("testcase"))
    require(len(cases) == 1, "Idle expiry requires exactly one actual native case")
    case = cases[0]
    require(case.get("name") == TEST and case.get("classname") == "huntersgates:empty"
            and case.get("status", "run") in {"run", "pass", "passed"}, "Wrong or unexecuted native expiry case")
    require(not any(list(root.iter(name)) for name in ("failure", "error", "skipped", "disabled")),
            "A failed, skipped or disabled native expiry case is not acceptance")
    for suite in root.iter("testsuite"):
        require(all(suite.get(name, "0") == "0" for name in ("failures", "errors", "skipped", "disabled")),
                "The native expiry report records a failure or skip")
    return {"test": TEST, "expected": 1, "passed": 1, "xml_sha256": hashlib.sha256(raw).hexdigest()}


def verify_evidence(row: dict) -> dict:
    expected = {"schema", "scope", "test", "run", "result", "holder", "instance", "attempt", "fragment", "trial_started",
                "idle_started", "authored_deadline", "abandoned_at", "late_paid_cast_at", "native_player_ticks_while_idle",
                "actual_paid_casts", "facts_retained", "prerequisites", "native_checkpoints", *FLAGS}
    require(set(row) == expected and type(row.get("schema")) is int and row["schema"] == 1
            and row.get("scope") == SCOPE and row.get("test") == TEST and row.get("result") == "pass",
            "Malformed or unrelated native expiry receipt")
    require(row.get("prerequisites") == PREREQUISITES and all(row.get(name) is value for name, value in FLAGS.items()),
            "Native expiry prerequisites, lifecycle observations or acceptance limitations changed")
    for name in ("run", "instance", "attempt", "fragment"):
        identity(row.get(name), name)
    holder = row.get("holder")
    require(type(holder) is str and holder.startswith("PLAYER:"), "Expiry must use the original actual player holder")
    owner = identity(holder[7:], "native player")
    require(len({owner, row["instance"], row["attempt"], row["fragment"]}) == 4, "Original native identities were aliased")
    start = integer(row, "trial_started", 0, 2**63 - 1)
    idle = integer(row, "idle_started", start + 1, start + 2401)
    deadline = integer(row, "authored_deadline", idle, start + 2640)
    abandoned = integer(row, "abandoned_at", deadline + 1, deadline + 20)
    late = integer(row, "late_paid_cast_at", abandoned, abandoned + 240)
    require(abandoned % 20 == 0, "Abandonment did not occur on the original native maintenance cadence")
    require(integer(row, "native_player_ticks_while_idle", 1, 4000) == late + 40 - idle,
            "Disclosed actual player events do not span the unchanged idle interval and forty later native ticks")
    integer(row, "facts_retained", 3, 3)
    payments = row.get("actual_paid_casts")
    require(type(payments) is list and len(payments) == 2, "Expiry needs exactly its original and later real paid casts")
    keys = {"expedition", "ability", "native_cast", "native_tick", "world_tick", "mana_before", "mana_after", "paid",
            "actual_movement", "holder", "dimension", "borrowed", "payment_kind"}
    for payment in payments:
        require(type(payment) is dict and set(payment) == keys, "Malformed actual expiry payment receipt")
        require(integer(payment, "expedition", 1, 1) == 1 and payment.get("ability") == native.EVASION
                and payment.get("holder") == holder and payment.get("dimension") == native.DIMENSION
                and payment.get("borrowed") is False and payment.get("payment_kind") == "PLAYER_MANA",
                "Expiry used a borrowed, free, unrelated or replacement native cast")
        identity(payment.get("native_cast"), "original paid cast")
        integer(payment, "native_tick", 1, 2**63 - 1); integer(payment, "world_tick", start + 1, late)
        amount = integer(payment, "paid", 1, 2**31 - 1)
        for name in ("mana_before", "mana_after", "actual_movement"):
            value = payment.get(name)
            require(type(value) in (int, float) and math.isfinite(value) and value >= 0, "Invalid actual native payment amount or movement")
        require(payment["mana_before"] - payment["mana_after"] == amount and 4 <= payment["actual_movement"] <= 10,
                "The original cast lacks its exact positive native debit or required actual evasion")
    first, later = payments
    require(first["world_tick"] + 1 == idle and first["world_tick"] + 240 == deadline
            and later["world_tick"] == late and first["native_cast"] != later["native_cast"]
            and first["world_tick"] - first["native_tick"] == later["world_tick"] - later["native_tick"],
            "The authored deadline, later payment or unmodified native clocks disagree")
    return row


def verify_native_saves(row: dict, saves: dict[str, dict]) -> None:
    owner = row["holder"][7:]
    authority = field(field(saves["world-policy.dat"], "data", 10), "authority_v1", 10)
    require(field(authority, "schema", 3) == 1 and field(authority, "revision", 4) > 0,
            "Unsupported or empty original Authority owner")
    fragments = native.records(rows(authority, "fragments"), "id")
    transactions = native.records(rows(authority, "transactions"), "id")
    attempts = native.records(rows(authority, "attempts"), "id")
    progress, discoveries = rows(authority, "progress"), rows(authority, "discoveries")
    require(set(fragments) == {row["fragment"]} and len(transactions) == 2 and len(attempts) == 2
            and len(progress) == len(discoveries) == 1, "Idle expiry invented, resumed or duplicated native progression/custody")
    retained = progress[0]
    require(set(retained) == {"holder", "monarch", "fragment", "attunement"}
            and field(retained, "holder", 8) == row["holder"] and field(retained, "monarch", 8) == "void"
            and uid(retained, "fragment") == row["fragment"], "Saved progression is not the original ATTUNED-only holder")
    attunement = uid(retained, "attunement")
    require(set(attempts) == {attunement, row["attempt"]}, "The abandoned original was replaced or resumed by another attempt")
    fragment = fragments[row["fragment"]]
    require(field(fragment, "monarch", 8) == "void" and field(fragment, "issued", 1) == 1
            and field(fragment, "consumed", 1) == 1 and field(fragment, "revision", 4) == 2 and "reservation" not in fragment,
            "Original consumed Fragment was refunded, replaced or reserved again")
    native.custody(field(fragment, "custody", 10), owner)
    provenance = field(fragment, "provenance", 10)
    require(field(provenance, "source", 8) == "fixture_fragment_custody"
            and field(provenance, "dimension", 8) == "minecraft:overworld", "Explicit starting Fragment was misrepresented as natural discovery")
    uid(provenance, "event"); uid(provenance, "encounter")
    issue = [tx for tx in transactions.values() if field(tx, "kind", 8) == "ISSUE"]
    consume = [tx for tx in transactions.values() if field(tx, "kind", 8) == "CONSUME"]
    require(len(issue) == len(consume) == 1, "Original issuance/consumption pair was duplicated or substituted")
    issue, consume = issue[0], consume[0]
    native.transaction(issue, row["fragment"], "ISSUE", owner, 0)
    native.transaction(consume, row["fragment"], "CONSUME", owner, 1, attunement)
    require(uid(issue, "native_receipt") != uid(consume, "native_receipt"), "Original native custody receipts were reused")
    discovery = discoveries[0]
    require(field(discovery, "provenance", 10) == provenance and uid(discovery, "fragment") == row["fragment"]
            and uid(discovery, "transaction") == uid(issue, "id"), "Starting discovery lost its original actual issuance")
    first, expired = attempts[attunement], attempts[row["attempt"]]
    for attempt in attempts.values():
        require(field(attempt, "holder", 8) == row["holder"] and field(attempt, "monarch", 8) == "void"
                and uid(attempt, "fragment") == row["fragment"], "Original journal changed holder, identity or Fragment")
    require(field(first, "stage", 8) == "ATTUNED" and field(first, "status", 8) == "COMPLETED"
            and uid(first, "consumed_by") == uid(consume, "id"), "Original attunement is not its committed physical consumption")
    attuned_facts = [native.fact(value) for value in rows(first, "facts")]
    qualifiers = [uid(value, "event") for value in rows(first, "qualifying")]
    require(len(attuned_facts) == len(qualifiers) == 1 and qualifiers[0] == attuned_facts[0]["event"], "Attunement proof was changed")
    attuned = attuned_facts[0]
    require(attuned["objective"] == "authority_void_attuned_original_v1"
            and attuned["encounter"] == native.derived("authority_attunement:" + attunement)
            and attuned["target"] == row["fragment"] and attuned["native_cast"] is None,
            "Attunement does not name the original physical Fragment")
    require(0 <= field(provenance, "tick", 4) == field(issue, "started_at", 4)
            <= field(issue, "ended_at", 4) <= field(first, "started_at", 4) <= attuned["tick"]
            <= field(consume, "started_at", 4) <= field(consume, "ended_at", 4) <= field(first, "ended_at", 4)
            < row["trial_started"], "Original discovery/issuance/attunement/consumption chronology is invalid")
    require(field(expired, "stage", 8) == "PARTIAL" and field(expired, "status", 8) == "ABANDONED"
            and field(expired, "started_at", 4) == row["trial_started"] and field(expired, "ended_at", 4) == row["abandoned_at"]
            and "consumed_by" not in expired and not rows(expired, "qualifying"), "The saved original attempt did not remain abandoned without a grant")
    facts = [native.fact(value) for value in rows(expired, "facts")]
    require(len(facts) == row["facts_retained"] == 3 and len({value["event"] for value in facts} | {attuned["event"]}) == 4,
            "Original facts were duplicated, replayed across attunement or changed after abandonment")
    by_objective = {value["objective"]: value for value in facts}
    prefix = "authority_void_partial/"
    require(set(by_objective) == {prefix + "expedition_v1", native.MANA + native.EVASION, prefix + "spatial_evasion"},
            "A late action added an unearned goal, boundary or terminal to the abandoned original")
    require(by_objective[prefix + "expedition_v1"] == {"event": row["attempt"], "objective": prefix + "expedition_v1",
            "encounter": row["instance"], "target": owner, "native_cast": None, "tick": row["trial_started"]},
            "Original saved admission header changed")
    payment, late = row["actual_paid_casts"]
    cast = payment["native_cast"]
    require(by_objective[native.MANA + native.EVASION] == {"event": native.derived("authority_payment:" + cast),
            "objective": native.MANA + native.EVASION, "encounter": row["instance"], "target": owner,
            "native_cast": cast, "tick": payment["world_tick"]}, "Saved original payment was replaced by the later cast")
    goal = by_objective[prefix + "spatial_evasion"]
    require(goal["encounter"] == row["instance"] and goal["target"] not in {None, owner}
            and goal["native_cast"] == cast and goal["tick"] == payment["world_tick"]
            and all(value["native_cast"] != late["native_cast"] for value in facts),
            "The abandoned journal credited or resumed from the later real paid action")
    require(not native.player_fragments(saves["attuned-player.dat"], owner), "Original physical consumed Fragment reappeared")
    native.native_marker(saves["attuned-player.dat"], consume, "CONSUMED", 2)


def verify_run(directory: Path, source_root: Path | None = None) -> tuple[dict, dict[str, Path]]:
    require(directory.name == WORLD and directory.is_dir() and not directory.is_symlink(), "Use the separate fresh native expiry directory")
    report = verify_report(directory / "gametest-results.xml")
    raw = native.shared.bounded_bytes(directory / EVIDENCE)
    row = verify_evidence(native.document(raw))
    marker = native.shared.bounded_bytes(directory / "fresh-world.marker", 128).decode("utf-8").strip()
    require(marker == row["run"], "Native expiry evidence belongs to a different fresh world")
    manifest = native.verify_manifest(directory, marker, source_root, manifest_name=MANIFEST, additional_sources=(SOURCE,),
            additional_test_classes=("NativeSocietyMonarchAuthorityExpiryGameTests.class", "NativeSocietyMonarchAuthorityExpiryGameTests$Fixture.class"))
    metadata = row["native_checkpoints"]
    require(type(metadata) is dict and set(metadata) == set(CHECKPOINTS), "Missing exact original native expiry checkpoints")
    saves = {}
    files = {"native.xml": directory / "gametest-results.xml", "evidence.json": directory / EVIDENCE,
             "source-manifest.json": directory / MANIFEST, "fresh-world.marker": directory / "fresh-world.marker"}
    for name in CHECKPOINTS:
        value = metadata[name]
        require(type(value) is dict and set(value) == {"native_path", "bytes", "sha256", "nbt_accounted_bytes"}, "Malformed original checkpoint metadata")
        expected = "world/playerdata/" + row["holder"][7:] + ".dat" if name == "attuned-player.dat" else "world/data/huntersgates_world_powers.dat"
        require(value["native_path"] == expected, "Expiry checkpoint was not copied from its original native save owner")
        data = native.shared.bounded_bytes(directory / name, native.FILE_LIMIT)
        require(integer(value, "bytes", 1, native.FILE_LIMIT) == len(data) and value["sha256"] == hashlib.sha256(data).hexdigest(),
                "Original native expiry checkpoint bytes were replaced")
        integer(value, "nbt_accounted_bytes", 1, native.NBT_LIMIT)
        saves[name] = native.read_nbt(data); files["native-data/" + name] = directory / name
    verify_native_saves(row, saves)
    return {**report, **manifest, "schema": 1, "scope": SCOPE, "status": "pass", "fresh_world_run": marker,
            "evidence_sha256": hashlib.sha256(raw).hexdigest(), "actual_paid_casts": 2, "original_fragment_consumptions": 1,
            "facts_retained": 3, "authored_deadline": row["authored_deadline"], "abandoned_at": row["abandoned_at"],
            "late_paid_cast_at": row["late_paid_cast_at"], "native_player_events": row["native_player_ticks_while_idle"],
            "saved_stage": "ATTUNED", "saved_attempt_status": "ABANDONED", "native_checkpoint_semantics_verified": True,
            "late_cast_absent_from_original_facts": True, "completed_expedition_acceptance": False, "full_server_restart": False}, files


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source-root", type=Path, default=ROOT)
    parser.add_argument("--run-dir", type=Path)
    parser.add_argument("--source", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    root = args.source_root.resolve()
    actual = native.shared.assert_clean_source(root, args.source)
    result, files = verify_run(args.run_dir or root / "addon/build" / WORLD, root)
    result.update(source_commit=actual, committed_source_clean=True)
    for name, original in files.items():
        destination = args.output / name
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(original, destination)
    (args.output / "result.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
