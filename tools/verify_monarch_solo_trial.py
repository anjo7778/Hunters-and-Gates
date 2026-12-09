"""Independently audit saved solo Plague awards and observed native payments.

Earlier identity, mastery, S-rank and original fragment discovery are disclosed
fixture prerequisites. This auditor accepts no supplied later-stage facts.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import uuid
import xml.etree.ElementTree as ET
from pathlib import Path

from verify_monarch_authority_expedition import read_nbt, field, rows, uid, records, fact

REALM = "huntersgates:monarch_trials"
DOMAIN = "monarch_plague_domain"
BROOD = "monarch_plague_brood"
FORM = "monarch_plague_manifestation"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def derived(text):
    return str(uuid.UUID(bytes=hashlib.md5(text.encode("utf-8")).digest(), version=3))


def load(path):
    return field(read_nbt(path.read_bytes()), "data", 10)


def audit(run: Path):
    launch = json.loads((run / "launch.json").read_text(encoding="utf-8"))
    require(launch.get("exit_code") == 0 and launch.get("fresh_native_outputs") is True
            and not launch.get("verification_error") and not launch.get("interrupted"), "No completed passing native execution")
    xml = ET.parse(run / "native/gametest-results.xml")
    cases = xml.findall(".//testcase")
    require(len(cases) == 1 and cases[0].attrib.get("name") == "sameplaguenpcearnspartialandcompleteacrossdistinctsolotrials"
            and not xml.findall(".//failure") and not xml.findall(".//error") and not xml.findall(".//skipped"), "Wrong or failed native campaign")
    saved = run / "actual-native-save"
    receipt = json.loads((saved / "capture.json").read_text(encoding="utf-8"))
    require(receipt["source"] == launch["source"] and receipt["completed_native_exit"] == 0 and receipt["fresh_xml"] is True,
            "Saved capture does not belong to this completed source")
    for item in receipt["files"]:
        raw = (saved / item["name"]).read_bytes()
        require(len(raw) == item["bytes"] and hashlib.sha256(raw).hexdigest() == item["sha256"], "Native capture was modified")
    authority = field(load(saved / "huntersgates_world_powers.dat"), "authority_v1", 10)
    private = load(saved / "huntersgates_monarch_solo_trials.dat")
    require(field(authority, "schema", 3) == 1 and field(private, "schema", 3) == 1, "Unknown saved protocol")
    progress = rows(authority, "progress")
    require(len(progress) == 1 and field(progress[0], "monarch", 8) == "plague", "Campaign has another Authority owner")
    progress = progress[0]
    holder = field(progress, "holder", 8)
    require(re.fullmatch(r"NATIVE_HUNTER:[0-9a-f-]{36}", holder), "Campaign is not one typed native NPC owner")
    fragments = records(rows(authority, "fragments"), "id")
    transactions = records(rows(authority, "transactions"), "id")
    attempts = records(rows(authority, "attempts"), "id")
    fragment_id = uid(progress, "fragment")
    require(len(fragments) == 1 and fragment_id in fragments and len(transactions) == 2, "Original fragment was replaced or duplicated")
    fragment = fragments[fragment_id]
    require(field(fragment, "consumed", 1) == 1 and field(fragment, "issued", 1) == 1 and field(fragment, "revision", 4) == 2
            and "reservation" not in fragment, "Original physical fragment was not consumed once")
    require(field(field(fragment, "provenance", 10), "source", 8) == "fixture_fragment_custody", "Earlier supplied discovery is not disclosed")
    attune_id = uid(progress, "attunement")
    attune = attempts[attune_id]
    require(field(attune, "stage", 8) == "ATTUNED" and field(attune, "status", 8) == "COMPLETED"
            and field(attune, "holder", 8) == holder and uid(attune, "fragment") == fragment_id, "Attunement does not share the original owner and fragment")
    attune_facts = [fact(item) for item in rows(attune, "facts")]
    require(len(attune_facts) == 1 and attune_facts[0]["objective"] == "authority_plague_attuned_original_v1"
            and attune_facts[0]["target"] == fragment_id and attune_facts[0]["encounter"] == derived("authority_attunement:" + attune_id), "Wrong original attunement fact")
    consumption = transactions[uid(attune, "consumed_by")]
    require(field(consumption, "kind", 8) == "CONSUME" and field(consumption, "status", 8) == "COMMITTED"
            and uid(consumption, "fragment") == fragment_id and uid(consumption, "attempt") == attune_id
            and field(consumption, "expected_revision", 4) == 1 and uid(consumption, "native_receipt"), "Native consumption receipt is missing")
    custody = field(consumption, "from", 10)
    require(field(custody, "kind", 8) == "HUNTER_LOT" and uid(custody, "owner") == holder.split(":", 1)[1], "Original native lot changed owner")
    visits = records(rows(private, "visits"), "instance")
    log = (run / "gradle.log").read_text(encoding="utf-8", errors="replace")
    payment_pattern = re.compile(r"HG_SOLO_NATIVE_PAYMENT holder=(\S+) body=(\S+) event=(\S+) ability=(\S+) paid=(\d+) tick=(\d+) world=(\S+) session=(\S+) fingerprint=([0-9a-f]{64})")
    payments = {}
    for match in payment_pattern.finditer(log):
        owner, body, event, ability, paid, tick, world, session, fingerprint = match.groups()
        row = dict(holder=owner, body=body, event=event, ability=ability, paid=int(paid), tick=int(tick), world=world, session=session, fingerprint=fingerprint)
        require(event not in payments or payments[event] == row, "A native payment event changed identity")
        payments[event] = row
    require(payments, "No independently observed native payment amounts")
    require(len({p["fingerprint"] for p in payments.values()}) == 1, "Native catalogue changed during the campaign")
    spawn_pattern = re.compile(r"HG_MONARCH_SOLO_ORIGINAL_SPAWN instance=(\S+) body=(\S+) encounter=(\S+) marker=(\S+) role=(\S+) level=(\d+) type=(\S+)")
    spawns = {}
    for match in spawn_pattern.finditer(log):
        instance, body, encounter, marker, role, level, kind = match.groups()
        require(body not in spawns, "Original hostile body was reused")
        spawns[body] = dict(instance=instance, encounter=encounter, marker=marker, role=role, level=int(level), type=kind)
    stages = []
    for stage, key in (("PARTIAL", "partial"), ("COMPLETE", "complete")):
        attempt_id = uid(progress, key)
        attempt = attempts[attempt_id]
        require(field(attempt, "status", 8) == "COMPLETED" and field(attempt, "stage", 8) == stage
                and field(attempt, "holder", 8) == holder and field(attempt, "monarch", 8) == "plague"
                and uid(attempt, "fragment") == fragment_id and uid(attempt, "consumed_by") == uid(attune, "consumed_by"), "Stage does not preserve original custody")
        facts = [fact(item) for item in rows(attempt, "facts")]
        by_objective = {item["objective"]: item for item in facts}
        require(len(by_objective) == len(facts), "Stage has duplicate objective observations")
        prefix = "authority_plague_" + stage.lower() + "/"
        header = by_objective[prefix + "solo_expedition_v3"]
        require(header["event"] == attempt_id and header["native_cast"] is None and header["tick"] == field(attempt, "started_at", 4), "Stage has no original solo header")
        instance, body = header["encounter"], header["target"]
        original_spawns = [s for s in spawns.values() if s["instance"] == instance]
        expected_level = 100 if stage == "PARTIAL" else 150
        require(len(original_spawns) == 5 and all(s["level"] == expected_level for s in original_spawns),
                "Trial does not have its original four guards and guardian at the authored native level")
        require({(s["encounter"], s["marker"], s["role"], s["type"]) for s in original_spawns} == {
            ("vanguard", "vanguard_" + str(n), "ELITE", "minecraft:vindicator") for n in range(4)
        } | {("sovereign", "sovereign_0", "BOSS", "minecraft:ravager")}, "Original native roster changed")
        visit = visits[instance]
        require(field(visit, "holder", 8) == holder and uid(visit, "body") == body and field(visit, "monarch", 8) == "plague"
                and field(visit, "stage", 8) == stage and field(visit, "status", 8) == "CLOSED" and field(visit, "victory", 1) == 1,
                "Saved personal return journal is not a closed victory for the same original body")
        require(field(field(visit, "home", 10), "dimension", 8) == "minecraft:overworld", "Wrong original return realm")
        require(all(item["encounter"] == instance for item in facts), "A foreign instance supplied a fact")
        sequence = [("colony_takes_hold_infection_v2", DOMAIN, 2400), ("brood_converges", BROOD, 200)] if stage == "PARTIAL" else [
            ("colony_origin_infection_v2", DOMAIN, 2400), ("colony_spreads_infection_v2", DOMAIN, 120),
            ("brood_reinforces", BROOD, 160), ("living_colony_strikes", FORM, 160)]
        outcomes = []
        used = {header["event"]}
        paid = set()
        last = header["tick"]
        sessions = set()
        for objective, ability, window in sequence:
            outcome = by_objective[prefix + objective]
            require(outcome["native_cast"] is not None and 0 <= outcome["tick"] - last <= window, "Paid solo sequence is missing or late")
            hostile = spawns.get(outcome["target"])
            require(hostile and hostile["instance"] == instance, "Objective target is not an original native trial hostile")
            payment = by_objective["authority_paid_fatigue/" + ability]
            cast = outcome["native_cast"]
            require(payment["event"] == derived("authority_payment:" + cast) and payment["native_cast"] == cast and payment["target"] == body
                    and header["tick"] < payment["tick"] <= outcome["tick"], "Payment is not the original same-body native cast")
            observed = payments.get(cast)
            require(observed and observed["holder"] == holder and observed["body"] == body and observed["world"] == REALM
                    and observed["ability"] == ability and observed["paid"] > 0 and observed["tick"] == payment["tick"], "Saved payment lacks the actual native debit observation")
            sessions.add(observed["session"]);paid.add(cast);used.update((payment["event"], outcome["event"]));outcomes.append(outcome);last = outcome["tick"]
        if stage == "PARTIAL":
            require(outcomes[0]["target"] == outcomes[1]["target"] and len(paid) == 2, "Partial Brood did not hit the original carrier")
        else:
            require(outcomes[0]["target"] != outcomes[1]["target"] and outcomes[0]["native_cast"] == outcomes[1]["native_cast"]
                    and outcomes[2]["target"] == outcomes[0]["target"] and outcomes[3]["target"] == outcomes[1]["target"]
                    and len(paid) == 3, "Complete does not preserve actual same-source spread and both required targets")
        require(len(sessions) == 1, "A replacement cast session supplied this continuous stage")
        terminal = by_objective[prefix + "exceptional_defeat_v1"]
        boss = spawns.get(terminal["target"])
        require(boss and boss["instance"] == instance and boss["role"] == "BOSS" and boss["encounter"] == "sovereign"
                and boss["marker"] == "sovereign_0" and boss["type"] == "minecraft:ravager", "Terminal is not the original native trial guardian")
        require(terminal["event"] == derived("authority_terminal:" + holder + ":" + instance) and terminal["native_cast"] is None
                and 0 <= terminal["tick"] - last <= 2400 and terminal["tick"] - header["tick"] <= 18000
                and terminal["tick"] == field(attempt, "ended_at", 4), "Terminal chronology or owner changed")
        used.add(terminal["event"])
        require(used == {item["event"] for item in facts} == {uid(item, "event") for item in rows(attempt, "qualifying")}, "Frozen proof includes missing, reused or unrelated facts")
        stages.append(dict(stage=stage, attempt=attempt_id, instance=instance, body=body, cast_session=next(iter(sessions)),
                           original_boss=terminal["target"], native_paid_casts=len(paid), elapsed=terminal["tick"] - header["tick"]))
    require(stages[0]["instance"] != stages[1]["instance"] and stages[0]["body"] == stages[1]["body"]
            and stages[0]["cast_session"] != stages[1]["cast_session"], "Two distinct actual solo trials did not preserve one original character")
    require(len(attempts) == 3 and len(visits) == 2, "This exact first-success campaign contains additional attempts requiring a separate audit")
    return dict(status="pass", scope="actual_saved_solo_plague_stages_and_observed_native_payments", source_commit=launch["source"],
                holder=holder, original_fragment=fragment_id, original_attunement=attune_id, stages=stages,
                supplied_earlier_prerequisites=["native S-rank", "earned/effective mastery", "native identity qualification", "original fragment discovery"],
                full_game_progression_claim=False, process_restart_claim=False)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run", type=Path)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    result = audit(args.run.resolve())
    text = json.dumps(result, indent=2) + "\n"
    if args.output:
        args.output.write_text(text, encoding="utf-8")
    print(text, end="")


if __name__ == "__main__":
    main()
